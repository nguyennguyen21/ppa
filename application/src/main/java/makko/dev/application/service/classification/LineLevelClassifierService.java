package makko.dev.application.service.classification;

import jakarta.annotation.PostConstruct;
import makko.dev.application.service.ml.model.ModelPathResolver;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import weka.classifiers.functions.Logistic;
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

/**
 * Bo phan loai AI cho tung dong code.
 *
 * <p>Dung logistic regression (Weka {@link Logistic}) tren cac dac trung
 * token/format cua {@link LineFeatureExtractor}. Nhan huan luyen duoc lay tu
 * nhan file: moi dong cua file AI = 1, moi dong cua file human = 0, file
 * unknown bi loai. Day la muc "attribution" don gian, khong can tree-sitter.</p>
 *
 * <p>Model duoc luu rieng o {@code ml/line_model.weka}; neu chua co, service
 * bao chua train va {@code AiLineDetectionService} tu dong fallback heuristic.</p>
 */
@Service
public class LineLevelClassifierService {

    private static final Logger log = LoggerFactory.getLogger(LineLevelClassifierService.class);

    public static final String[] CLASS_VALUES = new String[] {"human", "ai"};

    public static class LineSample {
        public final int label; // 0=human, 1=ai
        public final double[] features;
        public LineSample(int label, double[] features) {
            this.label = label;
            this.features = features;
        }
    }

    private Logistic classifier;
    private String[] featureNames;
    private Instances header;
    private String modelVersion = "untrained";
    private LocalDateTime trainedAt;

    private final String configuredModelPath;

    public LineLevelClassifierService(
            @Value("${ppa.ml.line-model-path:ml/line_model.weka}") String configuredModelPath) {
        this.configuredModelPath = configuredModelPath;
    }

    @PostConstruct
    public void init() {
        File modelFile = resolveModelFile();
        if (modelFile == null || !modelFile.isFile()) {
            log.info("Line-level model chua ton tai ({}). Se dung heuristic cho line detection "
                    + "cho den khi retrain.", configuredModelPath);
            return;
        }
        try {
            load(modelFile);
        } catch (Exception e) {
            log.warn("Khong the load line-level model {}: {}", modelFile.getAbsolutePath(), e.getMessage());
        }
    }

    /**
     * Cung mot vi tri voi file-level model: duong dan cau hinh duoc neo vao
     * project root. Khong fallback sang {@code presentation/ml} (model cu).
     */
    public File resolveModelFile() {
        return ModelPathResolver.resolve(configuredModelPath, "ml/line_model.weka");
    }

    // =====================================================================
    // TRAIN
    // =====================================================================

    public void train(List<LineSample> samples, String[] featureNames) throws Exception {
        if (samples == null || samples.isEmpty()) {
            throw new IllegalArgumentException("Khong co mau line-level de train");
        }
        if (featureNames == null || featureNames.length == 0) {
            featureNames = LineFeatureExtractor.FEATURE_NAMES;
        }
        long positives = samples.stream().filter(s -> s.label == 1).count();
        long negatives = samples.size() - positives;
        if (positives < 10 || negatives < 10) {
            throw new IllegalArgumentException(
                    "Can it nhat 10 mau moi lop cho line-level model (ai=" + positives
                            + ", human=" + negatives + ")");
        }

        // Build vao bien cuc bo, chi commit khi build thanh cong. Neu loi giua
        // chung ma da gan field, classifier cu se bi thay bang header moi ->
        // isTrained()==true nhung moi predict deu lech attribute.
        String[] nextFeatureNames = featureNames.clone();
        Instances nextHeader = buildHeader(nextFeatureNames);
        String nextVersion = generateVersion();

        Instances data = buildInstances(samples, nextFeatureNames);
        Logistic nextClassifier = new Logistic();
        nextClassifier.setMaxIts(200);
        nextClassifier.setRidge(1.0e-6);
        nextClassifier.buildClassifier(data);

        this.featureNames = nextFeatureNames;
        this.header = nextHeader;
        this.modelVersion = nextVersion;
        this.classifier = nextClassifier;
        this.trainedAt = LocalDateTime.now();
        log.info("Line-level Logistic trained: samples={}, ai={}, human={}, features={}, version={}",
                samples.size(), positives, negatives, nextFeatureNames.length, nextVersion);
    }

    // =====================================================================
    // PREDICT
    // =====================================================================

    /** Xac suat dong la AI trong [0,1]; tra -1 neu model chua train/loi. */
    public double predictAiProbability(double[] features) {
        if (!isTrained()) {
            return -1.0;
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
            inst.setMissing(featureNames.length);
            insts.add(inst);
            double[] dist = classifier.distributionForInstance(insts.firstInstance());
            return (dist.length > 1) ? Math.max(0.0, Math.min(1.0, dist[1])) : 0.0;
        } catch (Exception e) {
            log.debug("Line-level prediction failed: {}", e.getMessage());
            return -1.0;
        }
    }

    /** Danh gia nhanh tren tap test (accuracy + per-class). */
    public String evaluate(List<LineSample> samples) {
        if (!isTrained() || samples == null || samples.isEmpty()) {
            return "line-eval skipped";
        }
        int tp = 0, fp = 0, tn = 0, fn = 0;
        for (LineSample sample : samples) {
            double p = predictAiProbability(sample.features);
            boolean predictedAi = p >= 0.5;
            if (sample.label == 1) {
                if (predictedAi) tp++; else fn++;
            } else {
                if (predictedAi) fp++; else tn++;
            }
        }
        double accuracy = safeDiv(tp + tn, samples.size());
        double precision = safeDiv(tp, tp + fp);
        double recall = safeDiv(tp, tp + fn);
        double f1 = (precision + recall == 0) ? 0 : 2 * precision * recall / (precision + recall);
        double fpr = safeDiv(fp, fp + tn);
        return String.format("line accuracy=%.4f precision=%.4f recall=%.4f f1=%.4f fpr=%.4f "
                        + "confusion=[[TN=%d,FP=%d],[FN=%d,TP=%d]]",
                accuracy, precision, recall, f1, fpr, tn, fp, fn, tp);
    }

    // =====================================================================
    // SAVE / LOAD
    // =====================================================================

    public void save(File f) throws Exception {
        if (!isTrained()) {
            throw new IllegalStateException("Line-level model chua duoc train");
        }
        File parent = f.getParentFile();
        if (parent != null) parent.mkdirs();
        backupExisting(f);
        SerializationHelper.write(f.getAbsolutePath(), new Object[] {
                classifier, featureNames, header, modelVersion,
                trainedAt == null ? LocalDateTime.now().toString() : trainedAt.toString()
        });
        log.info("Saved line-level model: {} (version={})", f, modelVersion);
    }

    public void load(File f) throws Exception {
        Object[] arr = (Object[]) SerializationHelper.read(f.getAbsolutePath());
        if (arr == null || arr.length < 3) {
            throw new IllegalStateException("Line model bundle khong hop le: " + f);
        }
        // Doc vao bien cuc bo, chi commit sau khi validate de khong de lai
        // trang thai "nua vo" (classifier != null nhung header lech) khi bundle loi.
        Logistic loadedClassifier = (Logistic) arr[0];
        String[] loadedFeatureNames = (String[]) arr[1];
        Instances loadedHeader = (Instances) arr[2];
        String loadedVersion = (arr.length >= 4 && arr[3] instanceof String s) ? s : "legacy";
        LocalDateTime loadedTrainedAt = null;
        if (arr.length >= 5 && arr[4] instanceof String s) {
            try {
                loadedTrainedAt = LocalDateTime.parse(s);
            } catch (Exception ignored) {
                loadedTrainedAt = null;
            }
        }
        validate(f, loadedClassifier, loadedFeatureNames, loadedHeader);
        this.classifier = loadedClassifier;
        this.featureNames = loadedFeatureNames;
        this.header = loadedHeader;
        this.modelVersion = loadedVersion;
        this.trainedAt = loadedTrainedAt;
        log.info("Loaded line-level model: {} (version={}, features={})",
                f, modelVersion, featureNames.length);
    }

    private void validate(File f, Logistic classifier, String[] featureNames, Instances header) {
        if (classifier == null) {
            throw new IllegalStateException("Line model thieu classifier: " + f);
        }
        if (featureNames == null || featureNames.length == 0) {
            throw new IllegalStateException("Line model thieu featureNames: " + f);
        }
        if (header == null || header.numAttributes() != featureNames.length + 1) {
            throw new IllegalStateException("Line model header khong khop so feature: " + f);
        }
    }

    private void backupExisting(File f) {
        if (!f.isFile()) return;
        try {
            String stamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss"));
            Path backup = f.toPath().resolveSibling(f.getName() + ".bak." + stamp);
            Files.copy(f.toPath(), backup, StandardCopyOption.REPLACE_EXISTING);
            pruneBackups(f);
        } catch (IOException e) {
            log.warn("Khong the backup line model cu {}: {}", f, e.getMessage());
        }
    }

    private void pruneBackups(File f) {
        File parent = f.getParentFile();
        if (parent == null) return;
        File[] backups = parent.listFiles((dir, name) -> name.startsWith(f.getName() + ".bak."));
        if (backups == null || backups.length <= 3) return;
        Arrays.sort(backups, Comparator.comparingLong(File::lastModified));
        for (int i = 0; i < backups.length - 3; i++) {
            if (!backups[i].delete()) log.debug("Khong xoa duoc backup {}", backups[i]);
        }
    }

    // =====================================================================
    // HELPERS
    // =====================================================================

    private Instances buildHeader(String[] names) {
        ArrayList<Attribute> attrs = new ArrayList<>();
        for (String name : names) attrs.add(new Attribute(name));
        attrs.add(new Attribute("class", new ArrayList<>(Arrays.asList(CLASS_VALUES))));
        Instances h = new Instances("ppa-line", attrs, 0);
        h.setClassIndex(h.numAttributes() - 1);
        return h;
    }

    private Instances buildInstances(List<LineSample> samples, String[] names) {
        Instances data = buildHeader(names);
        for (LineSample sample : samples) {
            DenseInstance inst = new DenseInstance(names.length + 1);
            inst.setDataset(data);
            for (int i = 0; i < names.length; i++) {
                double v = (i < sample.features.length) ? sample.features[i] : 0.0;
                if (Double.isNaN(v) || Double.isInfinite(v)) v = 0.0;
                inst.setValue(i, v);
            }
            inst.setValue(names.length, CLASS_VALUES[sample.label]);
            data.add(inst);
        }
        return data;
    }

    private static double safeDiv(int numerator, int denominator) {
        return denominator == 0 ? 0.0 : (double) numerator / denominator;
    }

    private static String generateVersion() {
        return "line-" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMddHHmmss"));
    }

    public boolean isTrained() {
        return classifier != null;
    }

    public String getModelVersion() {
        return modelVersion;
    }

    public String[] getFeatureNames() {
        return featureNames == null ? new String[0] : featureNames.clone();
    }

    public void setModelVersion(String version) {
        if (version != null && !version.isBlank()) {
            this.modelVersion = version;
        }
    }

    public LocalDateTime getTrainedAt() {
        return trainedAt;
    }

    public String describe() {
        return String.format("lineModel trained=%s, version=%s, features=%d",
                isTrained(), modelVersion, featureNames == null ? 0 : featureNames.length);
    }
}
