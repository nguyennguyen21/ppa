package makko.dev.application.service.ml;

import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import weka.classifiers.trees.RandomForest;
import weka.core.Attribute;
import weka.core.DenseInstance;
import weka.core.Instances;
import weka.core.SerializationHelper;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.Collections;
import java.util.Map;
import java.util.HashMap;
import java.util.Set;
import java.util.TreeSet;
import java.util.Objects;

/**
 * RandomForest phan loai nguon goc code (human / ai).
 *
 * <p>Cac thay doi quan trong so voi ban cu:</p>
 * <ul>
 *   <li>Tu dong load model khi ung dung khoi dong ({@link PostConstruct}).</li>
 *   <li>{@link #predict(double[])} tra ve {@code unknown} thay vi nem exception
 *       khi model chua san sang.</li>
 *   <li>Map vector day du (78 feature) sang dung cac feature ma model da train
 *       theo TEN, nen model cu van dung duoc sau khi bo sung feature.</li>
 *   <li>Luu them modelVersion, threshold AI va nguong "khong chac chan".</li>
 *   <li>Backup model cu truoc khi ghi de.</li>
 *   <li>Danh gia per-class precision/recall/F1 + confusion matrix + AUC.</li>
 * </ul>
 */
@Service
public class WekaClassificationService {

    private static final Logger log = LoggerFactory.getLogger(WekaClassificationService.class);
    public static final String[] CLASS_VALUES = new String[] {"human", "ai"};

    /** Nhan "khong chac chan" khi P(AI) nam trong khoang [low, high]. */
    public static final double DEFAULT_UNCERTAIN_LOW = 0.40;
    public static final double DEFAULT_UNCERTAIN_HIGH = 0.50;

    /** Gia tri cu de tuong thich voi code/test cu. */
    public static final double THRESHOLD_INTERMEDIATE = DEFAULT_UNCERTAIN_LOW;

    private RandomForest baselineModel;   // RF (baseline)
    private RandomForest finalModel;      // RF (final, 300 trees)
    private RandomForest ensembleModel;   // RF (ensemble partner, 150 trees)
    private String[] featureNames;
    private Instances header;
    private String modelVersion = "untrained";
    private double aiThreshold = 0.50;
    private double uncertainLow = DEFAULT_UNCERTAIN_LOW;
    private double uncertainHigh = DEFAULT_UNCERTAIN_HIGH;

    private final String configuredModelPath;
    private final int staleModelDays;

    public WekaClassificationService(
            @Value("${ppa.ml.model-path:ml/model_bundle.weka}") String configuredModelPath,
            @Value("${ppa.ml.stale-model-days:30}") int staleModelDays) {
        this.configuredModelPath = configuredModelPath;
        this.staleModelDays = staleModelDays <= 0 ? 30 : staleModelDays;
    }

    // =====================================================================
    // KHOI DONG / LOAD MODEL
    // =====================================================================

    @PostConstruct
    public void init() {
        File modelFile = resolveModelFile();
        if (modelFile == null || !modelFile.isFile()) {
            log.warn("ML model chua ton tai ({}). Cac API AI-origin se tra 'unknown' "
                    + "cho den khi chay POST /api/v1/ml/run.", configuredModelPath);
            return;
        }
        try {
            load(modelFile);
            warnIfStale(modelFile);
        } catch (Exception e) {
            log.error("Khong the load ML model {}: {}. Model se o trang thai chua train.",
                    modelFile.getAbsolutePath(), e.getMessage(), e);
        }
    }

    /**
     * Canh bao khi model da cu (mac dinh > 30 ngay). Model cu khong lam app
     * dung, nhung ket qua du doan co the lech so voi du lieu moi.
     */
    private void warnIfStale(File modelFile) {
        long ageMs = System.currentTimeMillis() - modelFile.lastModified();
        long ageDays = ageMs / (1000L * 60L * 60L * 24L);
        if (ageDays >= staleModelDays) {
            log.warn("ML model {} da cu ({} ngay, nguong {} ngay). Hay chay "
                            + "POST /api/v1/ml/run de retrain tren du lieu moi nhat.",
                    modelFile.getPath(), ageDays, staleModelDays);
        }
    }

    /**
     * Tim file model theo thu tu: duong dan cau hinh -> thu muc hien tai ->
     * thu muc cha (truong hop chay tu module presentation).
     */
    public File resolveModelFile() {
        List<File> candidates = new ArrayList<>();
        if (configuredModelPath != null && !configuredModelPath.isBlank()) {
            candidates.add(new File(configuredModelPath));
            candidates.add(new File("..", configuredModelPath));
        }
        candidates.add(new File("ml/model_bundle.weka"));
        candidates.add(new File("../ml/model_bundle.weka"));
        candidates.add(new File("../../ml/model_bundle.weka"));
        for (File f : candidates) {
            if (f.isFile()) {
                return f;
            }
        }
        return candidates.isEmpty() ? null : candidates.get(0);
    }

    // =====================================================================
    // TRAIN
    // =====================================================================

    public static class TrainingSample {
        public final int label; // 0=human,1=ai
        public final double[] features;
        public TrainingSample(int label, double[] features) {
            this.label = label; this.features = features;
        }
    }

    public static class Prediction {
        public final String label; // human / ai / trung gian / unknown
        public final double probHuman;
        public final double probAi;
        public Prediction(String label, double probHuman, double probAi) {
            this.label = label; this.probHuman = probHuman; this.probAi = probAi;
        }
        public static Prediction unknown() {
            return new Prediction("unknown", 0.0, 0.0);
        }
        public boolean isUnknown() { return "unknown".equals(label); }
        public boolean isUncertain() { return "trung gian".equals(label); }
        public double confidence() { return Math.max(probHuman, probAi); }
    }

    /** Train baseline + final models. */
    public void train(List<TrainingSample> samples, String[] featureNames) throws Exception {
        if (samples == null || samples.isEmpty()) {
            throw new IllegalArgumentException("Khong co mau training");
        }
        if (featureNames == null || featureNames.length == 0) {
            throw new IllegalArgumentException("Danh sach feature rong");
        }
        this.featureNames = featureNames;
        this.header = buildHeader(featureNames);
        this.modelVersion = generateModelVersion();
        this.aiThreshold = 0.50;

        Instances data = buildInstances(samples, featureNames);

        baselineModel = new RandomForest();
        baselineModel.setNumIterations(100);
        baselineModel.setSeed(42);
        baselineModel.buildClassifier(data);
        log.info("Baseline RF trained: {} iterations, featureCount={}",
                baselineModel.getNumIterations(), featureNames.length);

        finalModel = new RandomForest();
        finalModel.setNumIterations(300);
        finalModel.setSeed(42);
        finalModel.buildClassifier(data);
        log.info("Final RF trained: {} iterations, featureCount={}",
                finalModel.getNumIterations(), featureNames.length);

        ensembleModel = new RandomForest();
        ensembleModel.setNumIterations(150);
        ensembleModel.setSeed(7);
        ensembleModel.buildClassifier(data);
        log.info("Ensemble partner RF trained: {} iterations", ensembleModel.getNumIterations());
    }

    // =====================================================================
    // PREDICT
    // =====================================================================

    /**
     * Du doan tren vector dung danh sach feature cua model (model-space).
     * Tra ve {@code unknown} neu model chua train thay vi nem exception.
     */
    public Prediction predict(double[] features) {
        if (!isTrained()) {
            return Prediction.unknown();
        }
        try {
            Instances insts = new Instances(header, 0);
            DenseInstance inst = new DenseInstance(featureNames.length + 1);
            inst.setDataset(insts);
            for (int i = 0; i < featureNames.length; i++) {
                double v = (features != null && i < features.length) ? features[i] : 0.0;
                if (Double.isNaN(v) || Double.isInfinite(v)) v = 0.0;
                inst.setValue(i, v);
            }
            inst.setMissing(featureNames.length); // class unknown
            insts.add(inst);

            double[] distFinal = finalModel.distributionForInstance(insts.firstInstance());
            double[] distEns = (ensembleModel != null)
                    ? ensembleModel.distributionForInstance(insts.firstInstance())
                    : distFinal;
            double[] dist = new double[distFinal.length];
            for (int i = 0; i < dist.length; i++) {
                dist[i] = (distFinal[i] + distEns[i]) / 2.0;
            }
            double probHuman = dist.length > 0 ? dist[0] : 0.0;
            double probAi = dist.length > 1 ? dist[1] : 0.0;
            String label;
            if (probAi >= uncertainHigh) {
                label = "ai";
            } else if (probAi <= uncertainLow) {
                label = "human";
            } else {
                label = "trung gian";
            }
            return new Prediction(label, probHuman, probAi);
        } catch (Exception e) {
            log.warn("Predict failed: {}", e.getMessage());
            return Prediction.unknown();
        }
    }

    /**
     * Du doan truc tiep tu vector day du (FEATURE_NAMES), tu dong chon dung
     * cac chieu ma model da train. Dung cho online prediction va backfill.
     */
    public Prediction predictFull(double[] fullFeatures) {
        if (!isTrained()) {
            return Prediction.unknown();
        }
        double[] modelVec = MlFeatureVectorBuilder.toModelVector(fullFeatures, featureNames);
        return predict(modelVec);
    }

    /** Chuyen vector day du sang model-space theo ten feature. */
    public double[] toModelSpace(double[] fullFeatures) {
        return MlFeatureVectorBuilder.toModelVector(fullFeatures, featureNames);
    }

    // =====================================================================
    // DANH GIA
    // =====================================================================

    public static class EvaluationReport {
        public double accuracy;
        public double precisionMacro;
        public double precisionMicro;
        public double recallMacro;
        public double recallMicro;
        public double f1Macro;
        public double f1Micro;
        public double auc;
        public double fpr;
        public double tprAtLowFpr;
        public int truePositive;
        public int falsePositive;
        public int trueNegative;
        public int falseNegative;
        public int supportAi;
        public int supportHuman;
        public double threshold;

        public String confusionMatrix() {
            return String.format(
                    "[[TN=%d, FP=%d], [FN=%d, TP=%d]] (positive=ai, threshold=%.2f)",
                    trueNegative, falsePositive, falseNegative, truePositive, threshold);
        }

        @Override
        public String toString() {
            return String.format(
                    "accuracy=%.4f, precisionMacro=%.4f, recallMacro=%.4f, f1Macro=%.4f, "
                            + "precisionMicro=%.4f, recallMicro=%.4f, f1Micro=%.4f, AUC=%.4f, %s",
                    accuracy, precisionMacro, recallMacro, f1Macro,
                    precisionMicro, recallMicro, f1Micro, auc, confusionMatrix());
        }
    }

    /**
     * Danh gia model tren tap sample. Vector trong {@code samples} phai dang
     * model-space (dung featureNames cua model).
     */
    public EvaluationReport evaluate(List<TrainingSample> samples) {
        EvaluationReport r = new EvaluationReport();
        r.threshold = aiThreshold;
        if (samples == null || samples.isEmpty()) {
            return r;
        }
        int tp = 0, fp = 0, tn = 0, fn = 0;
        List<Double> posScores = new ArrayList<>();
        List<Double> negScores = new ArrayList<>();
        for (TrainingSample s : samples) {
            Prediction p = predict(s.features);
            double pAi = p.probAi;
            boolean actualAi = s.label == 1;
            boolean predAi = pAi >= aiThreshold;
            if (actualAi) {
                r.supportAi++;
                if (predAi) tp++; else fn++;
                posScores.add(pAi);
            } else {
                r.supportHuman++;
                if (predAi) fp++; else tn++;
                negScores.add(pAi);
            }
        }
        int n = samples.size();
        double precisionAi = safeDiv(tp, tp + fp);
        double recallAi = safeDiv(tp, tp + fn);
        double f1Ai = safeF1(precisionAi, recallAi);
        double precisionHuman = safeDiv(tn, tn + fn);
        double recallHuman = safeDiv(tn, tn + fp);
        double f1Human = safeF1(precisionHuman, recallHuman);

        r.truePositive = tp;
        r.falsePositive = fp;
        r.trueNegative = tn;
        r.falseNegative = fn;
        r.accuracy = safeDiv(tp + tn, n);
        r.precisionMacro = (precisionAi + precisionHuman) / 2.0;
        r.recallMacro = (recallAi + recallHuman) / 2.0;
        r.f1Macro = (f1Ai + f1Human) / 2.0;
        r.precisionMicro = safeDiv(tp + tn, n);
        r.recallMicro = r.precisionMicro;
        r.f1Micro = r.precisionMicro;
        r.auc = auc(posScores, negScores);
        r.fpr = safeDiv(fp, fp + tn);
        r.tprAtLowFpr = tprAtLowFpr(posScores, negScores, 0.05);
        return r;
    }

    /**
     * Chon threshold AI tren tap validation (chi du lieu train) de toi da F1
     * cua lop AI. Khong dung test set.
     */
    public double calibrateThreshold(List<TrainingSample> validationSamples) {
        if (validationSamples == null || validationSamples.isEmpty()) {
            return aiThreshold;
        }
        double bestThreshold = aiThreshold;
        double bestF1 = -1.0;
        for (double t = 0.30; t <= 0.7001; t += 0.01) {
            int tp = 0, fp = 0, fn = 0;
            for (TrainingSample s : validationSamples) {
                double pAi = predict(s.features).probAi;
                boolean predAi = pAi >= t;
                if (s.label == 1) {
                    if (predAi) tp++; else fn++;
                } else if (predAi) {
                    fp++;
                }
            }
            double precision = safeDiv(tp, tp + fp);
            double recall = safeDiv(tp, tp + fn);
            double f1 = safeF1(precision, recall);
            if (f1 > bestF1) {
                bestF1 = f1;
                bestThreshold = t;
            }
        }
        this.aiThreshold = bestThreshold;
        log.info("Calibrated AI threshold={} (validation F1={})", bestThreshold, bestF1);
        return bestThreshold;
    }

    // =====================================================================
    // SAVE / LOAD
    // =====================================================================

    public void save(File f) throws Exception {
        if (f == null) throw new IllegalArgumentException("Model file null");
        f.getParentFile().mkdirs();
        backupExisting(f);
        SerializationHelper.write(f.getAbsolutePath(), new Object[] {
                baselineModel, finalModel, ensembleModel, featureNames, header,
                modelVersion, aiThreshold, uncertainLow, uncertainHigh
        });
        log.info("Saved classification model: {} (version={}, threshold={})",
                f, modelVersion, aiThreshold);
    }

    @SuppressWarnings("unchecked")
    public void load(File f) throws Exception {
        Object[] arr = (Object[]) SerializationHelper.read(f.getAbsolutePath());
        if (arr == null || arr.length < 5) {
            throw new IllegalStateException("Model bundle khong hop le: " + f);
        }
        this.baselineModel = (RandomForest) arr[0];
        this.finalModel = (RandomForest) arr[1];
        this.ensembleModel = (RandomForest) arr[2];
        this.featureNames = (String[]) arr[3];
        this.header = (Instances) arr[4];
        if (arr.length >= 6 && arr[5] instanceof String s) {
            this.modelVersion = s;
        } else {
            this.modelVersion = "legacy-" + f.lastModified();
        }
        if (arr.length >= 7 && arr[6] instanceof Number n) {
            this.aiThreshold = n.doubleValue();
        }
        if (arr.length >= 8 && arr[7] instanceof Number n) {
            this.uncertainLow = n.doubleValue();
        }
        if (arr.length >= 9 && arr[8] instanceof Number n) {
            this.uncertainHigh = n.doubleValue();
        }
        validateLoadedModel(f);
        log.info("Loaded classification model: {} (version={}, features={}, threshold={})",
                f, modelVersion, featureNames.length, aiThreshold);
    }

    private void validateLoadedModel(File f) {
        if (finalModel == null) {
            throw new IllegalStateException("Model bundle thieu finalModel: " + f);
        }
        if (featureNames == null || featureNames.length == 0) {
            throw new IllegalStateException("Model bundle thieu featureNames: " + f);
        }
        if (header == null || header.numAttributes() != featureNames.length + 1) {
            throw new IllegalStateException("Header khong khop so feature cua model: " + f);
        }
        if (header.classIndex() != featureNames.length) {
            throw new IllegalStateException("Class index khong khop header: " + f);
        }
        for (int i = 0; i < featureNames.length; i++) {
            Attribute attr = header.attribute(i);
            if (attr == null || !featureNames[i].equals(attr.name())) {
                throw new IllegalStateException("Thu tu feature trong header khong khop ten: " + f);
            }
            if (MlFeatureVectorBuilder.indexOf(featureNames[i]) < 0) {
                throw new IllegalStateException(
                        "Model dung feature khong con trong FEATURE_NAMES: " + featureNames[i]);
            }
        }
        Attribute classAttr = header.classAttribute();
        if (classAttr == null || classAttr.numValues() != CLASS_VALUES.length) {
            throw new IllegalStateException("Class attribute khong hop le: " + f);
        }
    }

    private void backupExisting(File f) {
        if (!f.isFile()) {
            return;
        }
        try {
            String stamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss"));
            Path backup = f.toPath().resolveSibling(f.getName() + ".bak." + stamp);
            Files.copy(f.toPath(), backup, StandardCopyOption.REPLACE_EXISTING);
            pruneBackups(f);
        } catch (IOException e) {
            log.warn("Khong the backup model cu {}: {}", f, e.getMessage());
        }
    }

    private void pruneBackups(File f) {
        File parent = f.getParentFile();
        if (parent == null) return;
        File[] backups = parent.listFiles((dir, name) -> name.startsWith(f.getName() + ".bak."));
        if (backups == null || backups.length <= 5) return;
        Arrays.sort(backups, Comparator.comparingLong(File::lastModified));
        for (int i = 0; i < backups.length - 5; i++) {
            if (!backups[i].delete()) {
                log.debug("Khong xoa duoc backup {}", backups[i]);
            }
        }
    }

    // =====================================================================
    // GETTERS
    // =====================================================================

    public boolean isTrained() { return finalModel != null; }
    public boolean isModelLoaded() { return isTrained(); }
    public String getModelVersion() { return modelVersion; }
    public double getAiThreshold() { return aiThreshold; }
    public double getUncertainLow() { return uncertainLow; }
    public double getUncertainHigh() { return uncertainHigh; }
    public String[] getFeatureNames() { return featureNames == null ? new String[0] : featureNames.clone(); }

    public void setModelVersion(String modelVersion) {
        if (modelVersion != null && !modelVersion.isBlank()) {
            this.modelVersion = modelVersion;
        }
    }

    public void setThresholds(double aiThreshold, double uncertainLow, double uncertainHigh) {
        this.aiThreshold = clamp01(aiThreshold);
        this.uncertainLow = clamp01(uncertainLow);
        this.uncertainHigh = clamp01(uncertainHigh);
        if (this.uncertainLow > this.uncertainHigh) {
            double tmp = this.uncertainLow;
            this.uncertainLow = this.uncertainHigh;
            this.uncertainHigh = tmp;
        }
    }

    // =====================================================================
    // CROSS-VALIDATION / EVALUATE TEST (giu API cu)
    // =====================================================================

    /** Stratified cross-validation (Weka Evaluation). */
    public String crossValidate(List<TrainingSample> samples, String[] featureNames, int folds) throws Exception {
        if (samples == null || samples.size() < 2) {
            return "CV skipped: not enough samples";
        }
        Instances data = buildInstances(samples, featureNames);
        data.setClassIndex(data.numAttributes() - 1);
        weka.classifiers.Evaluation eval = new weka.classifiers.Evaluation(data);
        RandomForest rf = new RandomForest();
        rf.setNumIterations(100);
        rf.setSeed(42);
        int safeFolds = Math.max(2, Math.min(folds, samples.size()));
        eval.crossValidateModel(rf, data, safeFolds, new java.util.Random(42));
        return String.format("CV accuracy=%.4f, F1=%.4f, AUC=%.4f",
                eval.pctCorrect() / 100.0, eval.weightedFMeasure(), eval.weightedAreaUnderROC());
    }

    /**
     * Cross-validation theo nhom (GroupKFold): moi assignment chi nam trong mot fold.
     * {@code groups} phai cung do dai voi {@code samples}.
     */
    public String crossValidateGrouped(List<TrainingSample> samples, int[] groups,
                                       String[] featureNames, int folds) {
        if (samples == null || samples.isEmpty() || groups == null
                || groups.length != samples.size() || featureNames == null
                || featureNames.length == 0) {
            return "GroupCV skipped: invalid input";
        }
        Set<Integer> uniqueGroups = new TreeSet<>();
        for (int g : groups) uniqueGroups.add(g);
        if (uniqueGroups.size() < 2) {
            return "GroupCV skipped: not enough groups";
        }
        int safeFolds = Math.max(2, Math.min(folds, uniqueGroups.size()));
        List<Integer> groupList = new ArrayList<>(uniqueGroups);
        Collections.shuffle(groupList, new Random(42));
        Map<Integer, Integer> groupToFold = new HashMap<>();
        for (int i = 0; i < groupList.size(); i++) {
            groupToFold.put(groupList.get(i), i % safeFolds);
        }

        double sumAcc = 0, sumF1 = 0, sumAuc = 0;
        int usedFolds = 0;
        for (int fold = 0; fold < safeFolds; fold++) {
            List<TrainingSample> train = new ArrayList<>();
            List<TrainingSample> test = new ArrayList<>();
            for (int i = 0; i < samples.size(); i++) {
                if (groupToFold.get(groups[i]) == fold) test.add(samples.get(i));
                else train.add(samples.get(i));
            }
            if (train.isEmpty() || test.isEmpty()) continue;
            // Kiem tra du hai lop trong train va test.
            if (!hasBothClasses(train) || !hasBothClasses(test)) continue;
            try {
                Instances trainData = buildInstances(train, featureNames);
                trainData.setClassIndex(trainData.numAttributes() - 1);
                RandomForest rf = new RandomForest();
                rf.setNumIterations(100);
                rf.setSeed(42);
                rf.buildClassifier(trainData);

                // Predict on test.
                int tp = 0, fp = 0, tn = 0, fn = 0;
                List<Double> pos = new ArrayList<>();
                List<Double> neg = new ArrayList<>();
                for (TrainingSample s : test) {
                    Instances insts = new Instances(buildHeader(featureNames), 0);
                    DenseInstance inst = new DenseInstance(featureNames.length + 1);
                    inst.setDataset(insts);
                    for (int i = 0; i < featureNames.length; i++) {
                        double v = (i < s.features.length) ? s.features[i] : 0.0;
                        if (Double.isNaN(v) || Double.isInfinite(v)) v = 0.0;
                        inst.setValue(i, v);
                    }
                    inst.setMissing(featureNames.length);
                    insts.add(inst);
                    double[] dist = rf.distributionForInstance(insts.firstInstance());
                    double pAi = dist.length > 1 ? dist[1] : 0.0;
                    boolean actualAi = s.label == 1;
                    boolean predAi = pAi >= 0.5;
                    if (actualAi) {
                        if (predAi) tp++; else fn++;
                        pos.add(pAi);
                    } else {
                        if (predAi) fp++; else tn++;
                        neg.add(pAi);
                    }
                }
                int n = test.size();
                double acc = (double) (tp + tn) / n;
                double precAi = (tp + fp) == 0 ? 0.0 : (double) tp / (tp + fp);
                double recAi = (tp + fn) == 0 ? 0.0 : (double) tp / (tp + fn);
                double f1Ai = (precAi + recAi) == 0 ? 0.0 : 2 * precAi * recAi / (precAi + recAi);
                double precH = (tn + fn) == 0 ? 0.0 : (double) tn / (tn + fn);
                double recH = (tn + fp) == 0 ? 0.0 : (double) tn / (tn + fp);
                double f1H = (precH + recH) == 0 ? 0.0 : 2 * precH * recH / (precH + recH);
                double f1 = (f1Ai + f1H) / 2.0;
                double aucVal = auc(pos, neg);
                sumAcc += acc;
                sumF1 += f1;
                sumAuc += aucVal;
                usedFolds++;
            } catch (Exception e) {
                log.warn("GroupCV fold {} failed: {}", fold, e.getMessage());
            }
        }
        if (usedFolds == 0) return "GroupCV skipped: no valid fold";
        return String.format("GroupCV accuracy=%.4f, F1=%.4f, AUC=%.4f (folds=%d, groups=%d)",
                sumAcc / usedFolds, sumF1 / usedFolds, sumAuc / usedFolds, usedFolds, uniqueGroups.size());
    }

    private static boolean hasBothClasses(List<TrainingSample> samples) {
        boolean has0 = false, has1 = false;
        for (TrainingSample s : samples) {
            if (s.label == 0) has0 = true;
            if (s.label == 1) has1 = true;
        }
        return has0 && has1;
    }

    /** Danh gia tren test set (accuracy, F1, AUC-ROC). */
    public String evaluateTest(List<TrainingSample> samples, String[] featureNames) {
        EvaluationReport r = evaluate(samples);
        return String.format("Test accuracy=%.4f, F1=%.4f, AUC=%.4f",
                r.accuracy, r.f1Macro, r.auc);
    }

    // =====================================================================
    // HELPERS
    // =====================================================================

    private Instances buildHeader(String[] featureNames) {
        ArrayList<Attribute> attrs = new ArrayList<>();
        for (String n : featureNames) attrs.add(new Attribute(n));
        ArrayList<String> cls = new ArrayList<>(Arrays.asList(CLASS_VALUES));
        attrs.add(new Attribute("class", cls));
        Instances h = new Instances("ppa", attrs, 0);
        h.setClassIndex(h.numAttributes() - 1);
        return h;
    }

    private Instances buildInstances(List<TrainingSample> samples, String[] featureNames) {
        Instances data = buildHeader(featureNames);
        for (TrainingSample s : samples) {
            DenseInstance inst = new DenseInstance(featureNames.length + 1);
            inst.setDataset(data);
            for (int i = 0; i < featureNames.length; i++) {
                double val = (i < s.features.length) ? s.features[i] : 0.0;
                if (Double.isNaN(val) || Double.isInfinite(val)) val = 0.0;
                inst.setValue(i, val);
            }
            inst.setValue(featureNames.length, CLASS_VALUES[s.label]);
            data.add(inst);
        }
        return data;
    }

    private static double safeDiv(int numerator, int denominator) {
        return denominator == 0 ? 0.0 : (double) numerator / denominator;
    }

    private static double safeF1(double precision, double recall) {
        return (precision + recall) == 0 ? 0.0 : 2 * precision * recall / (precision + recall);
    }

    private static double clamp01(double v) {
        if (Double.isNaN(v)) return 0.0;
        return Math.max(0.0, Math.min(1.0, v));
    }

    /** AUC-ROC voi xu ly gia bang nhau (ties). */
    private static double auc(List<Double> positive, List<Double> negative) {
        if (positive.isEmpty() || negative.isEmpty()) return 0.0;
        double wins = 0.0;
        for (double p : positive) {
            for (double n : negative) {
                if (p > n) wins += 1.0;
                else if (Objects.equals(p, n)) wins += 0.5;
            }
        }
        return wins / ((double) positive.size() * negative.size());
    }

    /** TPR cao nhat khi FPR <= maxFpr (quet tat ca nguong candidate). */
    private static double tprAtLowFpr(List<Double> positive, List<Double> negative, double maxFpr) {
        if (positive.isEmpty() || negative.isEmpty()) return 0.0;
        int nPos = positive.size();
        int nNeg = negative.size();
        double bestTpr = 0.0;
        // candidate thresholds: moi gia tri score (ca pos va neg)
        List<Double> thresholds = new ArrayList<>(positive);
        thresholds.addAll(negative);
        for (double t : thresholds) {
            int tp = 0, fp = 0;
            for (double p : positive) if (p >= t) tp++;
            for (double n : negative) if (n >= t) fp++;
            double fpr = (double) fp / nNeg;
            double tpr = (double) tp / nPos;
            if (fpr <= maxFpr && tpr > bestTpr) bestTpr = tpr;
        }
        // threshold rat cao -> FPR 0, TPR co the 0; da cover boi thresholds.
        return bestTpr;
    }

    private static String generateModelVersion() {
        return LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMddHHmmss"));
    }

    /** Thong tin model de log/health-check. */
    public String describe() {
        return String.format(Locale.ROOT,
                "trained=%s, version=%s, features=%d, threshold=%.2f, uncertain=[%.2f,%.2f]",
                isTrained(), modelVersion, featureNames == null ? 0 : featureNames.length,
                aiThreshold, uncertainLow, uncertainHigh);
    }
}
