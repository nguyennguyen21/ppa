package makko.dev.application.usecase.ml;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import makko.dev.application.service.classification.LineFeatureExtractor;
import makko.dev.application.service.classification.LineLevelClassifierService;
import makko.dev.application.service.ml.dataset.MlExportService;
import makko.dev.application.service.ml.feature.MlFeatureImportanceService;
import makko.dev.application.service.ml.feature.MlFeatureVectorBuilder;
import makko.dev.application.service.ml.dataset.NestedValidationSplitter;
import makko.dev.application.service.ml.model.WekaClassificationService;
import makko.dev.application.service.ml.model.WekaClusteringService;
import makko.dev.domain.entity.CodeOriginClassification;
import makko.dev.domain.entity.CodeSnippet;
import makko.dev.domain.entity.Cluster;
import makko.dev.domain.entity.ClusterMember;
import makko.dev.domain.enums.ClusterAlgorithm;
import makko.dev.domain.enums.ClusterRole;
import makko.dev.domain.repository.CodeOriginClassificationRepository;
import makko.dev.domain.repository.CodeSnippetRepository;
import makko.dev.domain.repository.ClusterMemberRepository;
import makko.dev.domain.repository.ClusterRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.File;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.CompletableFuture;

/**
 * Pipeline huan luyen model human/AI.
 *
 * <p>Cac nguyen tac duoc thuc thi:</p>
 * <ul>
 *   <li>Chi dung nhan human/ai (unknown da bi loai o buoc export).</li>
 *   <li>Chia train/test theo nhom assignment+actor (xem {@link MlExportService}).</li>
 *   <li><b>Feature selection chi tren train</b>: train duoc tach tiep thanh
 *       fit/validation; khong dung test cho bat ky buoc chon feature hay
 *       calibration nao.</li>
 *   <li>Chi xem xet {@link MlFeatureVectorBuilder#MODEL_CANDIDATE_NAMES}
 *       (loai cac feature chi la proxy kich thuoc file).</li>
 *   <li>Threshold AI duoc chon tren validation, sau do moi train final tren
 *       toan bo train.</li>
 *   <li>Bao cao per-class precision/recall/F1, confusion matrix, AUC tren test
 *       set chua tung dung.</li>
 *   <li>Train them line-level model ({@link LineLevelClassifierService}).</li>
 *   <li>Luu model_version, dataset hash, ngay train, metrics vao
 *       {@code ml/model_metadata.json} va log.</li>
 *   <li>Upsert {@code code_origin_classification}: xoa ban ghi cu cua snippet
 *       truoc khi ghi, luu P(AI) vao {@code confidence_score}.</li>
 * </ul>
 */
@Service
public class RunMlPipelineUseCase {

    private static final Logger log = LoggerFactory.getLogger(RunMlPipelineUseCase.class);

    @org.springframework.beans.factory.annotation.Value("${ppa.ml.model-path:ml/model_bundle.weka}")
    private String classificationModelPath = "ml/model_bundle.weka";

    @org.springframework.beans.factory.annotation.Value("${ppa.ml.line-model-path:ml/line_model.weka}")
    private String lineModelPath = "ml/line_model.weka";
    @org.springframework.beans.factory.annotation.Value("${ppa.ml.model-metadata-path:ml/model_metadata.json}")
    private String modelMetadataPath = "ml/model_metadata.json";

    private static final int MAX_LINES_PER_FILE = 60;
    private static final int MAX_LINE_SAMPLES_PER_CLASS = 6_000;

    private final MlExportService exportService;
    private final WekaClassificationService clsService;
    private final WekaClusteringService clusterService;
    private final MlFeatureImportanceService importanceService;
    private final LineLevelClassifierService lineModelService;
    private final CodeSnippetRepository snippetRepo;
    private final CodeOriginClassificationRepository originRepo;
    private final ClusterRepository clusterRepo;
    private final ClusterMemberRepository clusterMemberRepo;
    private final ObjectMapper mapper = new ObjectMapper().enable(SerializationFeature.INDENT_OUTPUT);

    public RunMlPipelineUseCase(MlExportService exportService,
                                WekaClassificationService clsService,
                                WekaClusteringService clusterService,
                                MlFeatureImportanceService importanceService,
                                LineLevelClassifierService lineModelService,
                                CodeSnippetRepository snippetRepo,
                                CodeOriginClassificationRepository originRepo,
                                ClusterRepository clusterRepo,
                                ClusterMemberRepository clusterMemberRepo) {
        this.exportService = exportService;
        this.clsService = clsService;
        this.clusterService = clusterService;
        this.importanceService = importanceService;
        this.lineModelService = lineModelService;
        this.snippetRepo = snippetRepo;
        this.originRepo = originRepo;
        this.clusterRepo = clusterRepo;
        this.clusterMemberRepo = clusterMemberRepo;
    }

    @Async("mlTaskExecutor")
    @Transactional
    public CompletableFuture<Result> run(double testRatio) {
        try {
            Result result = runInternal(testRatio);
            return CompletableFuture.completedFuture(result);
        } catch (Exception e) {
            log.error("ML pipeline failed: {}", e.getMessage(), e);
            CompletableFuture<Result> f = new CompletableFuture<>();
            f.completeExceptionally(e);
            return f;
        }
    }

    private Result runInternal(double testRatio) throws Exception {
        Result result = new Result();

        // 1. Export dataset (unknown excluded, dedupe, group split).
        String dataDir = exportService.exportAll(testRatio);
        result.dataDir = dataDir;

        Map<String, Object> datasetMeta = readMeta(MlExportService.datasetMetaFile(dataDir));
        result.datasetHash = asString(datasetMeta.get("datasetHash"));

        List<Map<String, Object>> train = readJsonList(dataDir + "/train.json");
        List<Map<String, Object>> test = readJsonList(dataDir + "/test.json");
        List<Map<String, Object>> full = readJsonList(dataDir + "/data.json");
        result.trainSize = train.size();
        result.testSize = test.size();
        result.fullSize = full.size();

        if (MlExportService.hasAssignmentLeakage(train, test)) {
            throw new IllegalStateException("Assignment leakage detected between train and test: "
                    + "cung mot assignmentId xuat hien o ca hai tap.");
        }

        log.info("Dataset: hash={} train={} (ai={}, human={}) test={} (ai={}, human={})",
                abbreviateHash(result.datasetHash),
                train.size(), countLabel(train, 1), countLabel(train, 0),
                test.size(), countLabel(test, 1), countLabel(test, 0));

        if (train.isEmpty()) {
            throw new IllegalStateException("Khong co mau training co nhan human/ai. "
                    + "Hay relabel actor/snippet truoc khi chay pipeline.");
        }

        // 2. Tach train -> fit/validation (stratified, deterministic).
        TrainSplit split = stratifiedSplit(train, 0.2);
        List<Map<String, Object>> fitRecords = split.fit();
        List<Map<String, Object>> validationRecords = split.validation();
        log.info("Feature selection/calibration set: fit={}, validation={}",
                fitRecords.size(), validationRecords.size());

        // Luu manifest chia tap de kiem tra ro ri / tai lap.
        try {
            Map<String, Object> manifest = new LinkedHashMap<>();
            manifest.put("generatedAt", LocalDateTime.now().toString());
            manifest.put("trainCodeIds", train.stream().map(r -> r.get("codeId")).toList());
            manifest.put("fitCodeIds", fitRecords.stream().map(r -> r.get("codeId")).toList());
            manifest.put("validationCodeIds", validationRecords.stream().map(r -> r.get("codeId")).toList());
            manifest.put("testCodeIds", test.stream().map(r -> r.get("codeId")).toList());
            mapper.writeValue(new File(dataDir, "split_manifest.json"), manifest);
        } catch (Exception e) {
            log.warn("Khong ghi duoc split manifest: {}", e.getMessage());
        }

        // Tach validation thanh hai tap rieng: mot cho chon dac trung, mot cho hieu chinh nguong.
        List<Map<String, Object>> validationForSelection = validationRecords;
        List<Map<String, Object>> validationForThreshold = validationRecords;
        if (validationRecords.size() >= 4) {
            List<String> valGroups = new ArrayList<>();
            for (Map<String, Object> r : validationRecords) {
                valGroups.add(String.valueOf(r.getOrDefault("assignmentId", "")));
            }
            NestedValidationSplitter.Split valSplit =
                    NestedValidationSplitter.splitByGroup(valGroups, 0.5, 42L);
            validationForSelection = new ArrayList<>();
            validationForThreshold = new ArrayList<>();
            for (int idx : valSplit.fitIndices) validationForSelection.add(validationRecords.get(idx));
            for (int idx : valSplit.validationIndices) validationForThreshold.add(validationRecords.get(idx));
            log.info("Validation split for feature selection={} / threshold={}",
                    validationForSelection.size(), validationForThreshold.size());
        }

        // 3. Chon feature chi tren fit/validation, tu danh sach candidate
        //    (da loai size proxies).
        FeatureSelection selection = selectFeatures(fitRecords, validationForSelection);
        result.selectedFeatures = selection.names();
        log.info("Selected {} features: {}", selection.names().length, Arrays.toString(selection.names()));

        // 4. Train tam tren fit voi feature da chon de calibrate threshold tren validation.
        double calibratedThreshold = 0.5;
        if (!validationForThreshold.isEmpty() && selection.names().length > 0) {
            boolean has0 = false, has1 = false;
            for (Map<String, Object> r : validationForThreshold) {
                Object lv = r.get("label");
                int lbl = 0;
                if (lv instanceof Number n) lbl = n.intValue();
                else if (lv != null) { try { lbl = Integer.parseInt(String.valueOf(lv)); } catch (Exception ignored) {} }
                if (lbl == 0) has0 = true;
                if (lbl == 1) has1 = true;
            }
            if (!has0 || !has1) {
                calibratedThreshold = 0.5;
                result.calibrationStatus = "skipped: validation lacks a class";
                log.warn("Threshold calibration skipped: validation lacks a class.");
            } else {
                try {
                    List<WekaClassificationService.TrainingSample> fitSamples =
                            toSamples(fitRecords, selection.names());
                    clsService.train(fitSamples, selection.names());
                    List<WekaClassificationService.TrainingSample> validationSamples =
                            toSamples(validationForThreshold, selection.names());
                    calibratedThreshold = clsService.calibrateThresholdByFpr(validationSamples, 0.05);
                    log.info("Threshold calibrated on validation: {}", calibratedThreshold);
                    result.calibrationStatus = "calibrated on separate validation (FPR<=0.05)";
                } catch (Exception e) {
                    log.warn("Threshold calibration skipped: {}", e.getMessage());
                    calibratedThreshold = 0.5;
                    result.calibrationStatus = "skipped: " + e.getMessage();
                }
            }
        } else {
            result.calibrationStatus = "skipped: insufficient validation data";
        }

        // 5. Train final tren toan bo train voi feature da chon.
        List<WekaClassificationService.TrainingSample> trainSamples =
                toSamples(train, selection.names());
        clsService.train(trainSamples, selection.names());
        result.trainedSamples = trainSamples.size();
        clsService.setThresholds(
                calibratedThreshold,
                Math.max(0.05, calibratedThreshold - 0.1),
                calibratedThreshold);
        result.aiThreshold = clsService.getAiThreshold();
        result.modelVersion = clsService.getModelVersion();
        result.selectedFeatures = clsService.getFeatureNames();

        // 6. Group-aware cross-validation tren train (khong dung test).
        try {
            List<WekaClassificationService.TrainingSample> cvSamples =
                    toSamples(train, selection.names());
            int[] cvGroups = new int[train.size()];
            // map assignmentId -> stable group index
            Map<String, Integer> groupIndex = new HashMap<>();
            int nextGroup = 0;
            for (int i = 0; i < train.size(); i++) {
                String assignment = String.valueOf(train.get(i).getOrDefault("assignmentId", ""));
                Integer g = groupIndex.get(assignment);
                if (g == null) {
                    g = nextGroup++;
                    groupIndex.put(assignment, g);
                }
                cvGroups[i] = g;
            }
            result.cvMetrics = clsService.crossValidateGroupedBalanced(
                    cvSamples, cvGroups, selection.names(), 5);
            if (result.cvMetrics.contains("skipped") || result.cvMetrics.contains("not enough")) {
                log.warn("GroupCV skipped, fallback to standard CV: {}", result.cvMetrics);
                result.cvMetrics = clsService.crossValidate(cvSamples, selection.names(), 5);
            }
            log.info("Group CV: {}", result.cvMetrics);
        } catch (Exception e) {
            log.warn("Group CV skipped: {}", e.getMessage());
        }

        // 7. Danh gia tren test set chua tung dung.
        List<WekaClassificationService.TrainingSample> testSamples =
                toSamples(test, selection.names());
        WekaClassificationService.EvaluationReport report = clsService.evaluate(testSamples);
        result.testMetrics = report.toString();
        result.testAccuracy = report.accuracy;
        result.testAuc = report.auc;
        result.testPrecisionMacro = report.precisionMacro;
        result.testRecallMacro = report.recallMacro;
        result.testF1Macro = report.f1Macro;
        result.testConfusionMatrix = report.confusionMatrix();
        result.testSupportAi = report.supportAi;
        result.testSupportHuman = report.supportHuman;
        log.info("Test metrics: {} | {}", report, report.confusionMatrix());

        // 8. Permutation importance tren test (chi de bao cao, khong chon feature).
        if (!testSamples.isEmpty()) {
            try {
                double[][] Xtest = testSamples.stream().map(s -> s.features).toArray(double[][]::new);
                int[] ytest = testSamples.stream().mapToInt(s -> s.label).toArray();
                List<MlFeatureImportanceService.Importance> imps =
                        importanceService.permutationImportance(
                                selection.names(), Xtest, ytest,
                                X -> predictLabels(X), 3);
                result.topFeatures = imps.subList(0, Math.min(10, imps.size()));
            } catch (Exception e) {
                log.warn("Permutation importance skipped: {}", e.getMessage());
            }
        }

        // 9. Train line-level model tren nhan file (AI=1, human=0).
        result.lineMetrics = trainLineModel(train, test);
        result.lineModelVersion = lineModelService.getModelVersion();

        // 10. Luu model file + metadata.
        // Resolve model path robustly (support both working dirs).
        File modelFile = resolveModelFile(classificationModelPath);
        modelFile.getParentFile().mkdirs();
        clsService.save(modelFile);
        result.modelPath = modelFile.getAbsolutePath();
        saveModelMetadata(result, datasetMeta);

        // 11. Upsert classification cho tung snippet co nhan.
        int upserted = upsertClassifications(full, report);
        result.classificationRowsUpserted = upserted;

        // 12. Clustering tren toan bo du lieu da co nhan.
        runClustering(full, result);

        log.info("ML pipeline completed. modelVersion={}, datasetHash={}, train={}, test={}, "
                        + "upserted={}, lineModel={}, threshold={}",
                result.modelVersion, abbreviateHash(result.datasetHash),
                train.size(), test.size(), upserted,
                lineModelService.describe(), result.aiThreshold);
        return result;
    }

    // =====================================================================
    // FEATURE SELECTION (TRAIN-ONLY)
    // =====================================================================

    private record TrainSplit(List<Map<String, Object>> fit,
                              List<Map<String, Object>> validation) {}

    private record FeatureSelection(String[] names) {}

    /**
     * Tach train thanh fit/validation theo NHOM assignment, tranh ro ri cung bai
     * tap sang ca hai tap. Khong bao gio cham vao test.
     */
    private TrainSplit stratifiedSplit(List<Map<String, Object>> records, double validationRatio) {
        // Gom theo assignment de khong tron tung mau cua cung bai tap.
        Map<String, List<Map<String, Object>>> groups = new LinkedHashMap<>();
        for (Map<String, Object> rec : records) {
            String key = String.valueOf(rec.getOrDefault("assignmentId", ""));
            if (key.isBlank()) key = "codeId-" + rec.get("codeId");
            groups.computeIfAbsent(key, k -> new ArrayList<>()).add(rec);
        }

        long aiCount = records.stream().filter(r -> asInt(r.get("label"), -1) == 1).count();
        long humanCount = records.stream().filter(r -> asInt(r.get("label"), -1) == 0).count();
        if (aiCount < 2 || humanCount < 2 || groups.size() < 2) {
            log.warn("stratifiedSplit: khong du du lieu/group de tach validation (ai={}, human={}, groups={}); "
                    + "su dung toan bo records cho fit.", aiCount, humanCount, groups.size());
            return new TrainSplit(new ArrayList<>(records), List.of());
        }

        // Khong fallback chia theo mau de tranh ro ri assignment.
        // Neu it group, giu validation rong va ghi ro trang thai.
        if (groups.size() < 4) {
            log.warn("stratifiedSplit: chi co {} group (<4); khong tao validation de tranh ro ri assignment. "
                    + "Feature selection va threshold calibration se bi bo qua.", groups.size());
            return new TrainSplit(new ArrayList<>(records), List.of());
        }

        List<String> groupKeys = new ArrayList<>(groups.keySet());
        Collections.shuffle(groupKeys, new Random(11));

        int targetVal = Math.max(1, (int) Math.round(records.size() * validationRatio));

        List<Map<String, Object>> fit = new ArrayList<>();
        List<Map<String, Object>> validation = new ArrayList<>();
        Set<String> valGroups = new LinkedHashSet<>();
        Set<String> fitGroups = new LinkedHashSet<>();
        int valCount = 0;

        for (String key : groupKeys) {
            if (valCount >= targetVal) break;
            validation.addAll(groups.get(key));
            valGroups.add(key);
            valCount += groups.get(key).size();
        }
        for (String key : groupKeys) {
            if (valGroups.contains(key)) continue;
            fit.addAll(groups.get(key));
            fitGroups.add(key);
        }

        // Bao dam validation co ca hai lop: di chuyen nguyen nhom tu fit.
        for (int missing : new int[] {1, 0}) {
            boolean has = validation.stream().anyMatch(r -> asInt(r.get("label"), -1) == missing);
            if (has) continue;
            String moveKey = null;
            for (String k : fitGroups) {
                if (groups.get(k).stream().anyMatch(r -> asInt(r.get("label"), -1) == missing)) {
                    moveKey = k;
                    break;
                }
            }
            if (moveKey == null) continue;
            List<Map<String, Object>> moved = groups.get(moveKey);
            validation.addAll(moved);
            fit.removeAll(moved);
            valGroups.add(moveKey);
            fitGroups.remove(moveKey);
        }

        if (fit.isEmpty() || validation.isEmpty()) {
            return new TrainSplit(new ArrayList<>(records), List.of());
        }

        Collections.shuffle(fit, new Random(23));
        Collections.shuffle(validation, new Random(29));
        return new TrainSplit(fit, validation);
    }

    private FeatureSelection selectFeatures(List<Map<String, Object>> fitRecords,
                                            List<Map<String, Object>> validationRecords) {
        // Loai feature phuong sai bang 0 tren tap fit (khong co thong tin phan biet).
        List<String> nonzero = new ArrayList<>();
        for (String name : MlFeatureVectorBuilder.MODEL_CANDIDATE_NAMES) {
            if (featureVariance(fitRecords, name) > 0.0) nonzero.add(name);
        }
        String[] candidates = nonzero.isEmpty()
                ? MlFeatureVectorBuilder.MODEL_CANDIDATE_NAMES
                : nonzero.toArray(new String[0]);
        if (fitRecords.size() < 12 || validationRecords.size() < 6) {
            log.info("Not enough samples for feature selection (fit={}, validation={}); "
                            + "using all {} candidates.",
                    fitRecords.size(), validationRecords.size(), candidates.length);
            return new FeatureSelection(candidates);
        }
        try {
            List<WekaClassificationService.TrainingSample> fitSamples = toSamples(fitRecords, candidates);
            List<WekaClassificationService.TrainingSample> valSamples = toSamples(validationRecords, candidates);

            // Train tam tren fit (khong phai test).
            clsService.train(fitSamples, candidates);

            double[][] Xval = valSamples.stream().map(s -> s.features).toArray(double[][]::new);
            int[] yval = valSamples.stream().mapToInt(s -> s.label).toArray();

            List<MlFeatureImportanceService.Importance> importances =
                    importanceService.permutationImportance(
                            candidates, Xval, yval, X -> predictLabels(X), 3);

            int k = Math.min(20, candidates.length);
            k = Math.max(4, k);
            List<String> selected = new ArrayList<>(k);
            for (int i = 0; i < k && i < importances.size(); i++) {
                selected.add(importances.get(i).feature);
            }
            // Bao dam thu tu on dinh theo FEATURE_NAMES de de doc/log.
            selected.sort(Comparator.comparingInt(MlFeatureVectorBuilder::indexOf));
            return new FeatureSelection(selected.toArray(new String[0]));
        } catch (Exception e) {
            log.warn("Feature selection failed, using all candidates: {}", e.getMessage());
            return new FeatureSelection(candidates);
        }
    }

    private double featureVariance(List<Map<String, Object>> records, String featureName) {
        if (records == null || records.isEmpty()) return 0.0;
        double sum = 0.0, sumsq = 0.0;
        int n = 0;
        for (Map<String, Object> rec : records) {
            Map<?, ?> fmap = (Map<?, ?>) rec.get("features");
            double v = 0.0;
            if (fmap != null) {
                Object o = fmap.get(featureName);
                if (o instanceof Number num) v = num.doubleValue();
                else if (o != null) try { v = Double.parseDouble(String.valueOf(o)); } catch (Exception ignored) {}
            }
            sum += v;
            sumsq += v * v;
            n++;
        }
        if (n == 0) return 0.0;
        double mean = sum / n;
        return (sumsq / n) - (mean * mean);
    }

    /** Predict label (0/1) cho X dang theo featureNames hien tai cua model. */
    private double[] predictLabels(double[][] X) {
        double[] out = new double[X.length];
        for (int i = 0; i < X.length; i++) {
            WekaClassificationService.Prediction p = clsService.predict(X[i]);
            out[i] = "ai".equals(p.label) ? 1.0 : 0.0;
        }
        return out;
    }

    // =====================================================================
    // LINE MODEL
    // =====================================================================

    private String trainLineModel(List<Map<String, Object>> trainRecords,
                                  List<Map<String, Object>> testRecords) {
        // Line-level model truoc day duoc train bang nhan yeu (nhan file), khong
        // con duoc phep tuyen bo la model kiem chung. Tam dung cho den khi co
        // du lieu nhan tung dong.
        log.info("Line-level model bi vo hieu hoa: can du lieu nhan tung dong. "
                + "He thong se dung heuristic cho line detection.");
        return "line model disabled: requires line-level labeled data";
    }

    @SuppressWarnings("unused")

    private String evaluateLineModel(List<Map<String, Object>> testRecords) {
        try {
            List<LineLevelClassifierService.LineSample> eval = new ArrayList<>();
            for (Map<String, Object> rec : testRecords) {
                Integer codeId = asInt(rec.get("codeId"));
                int label = asInt(rec.get("label"), -1);
                if (codeId == null || (label != 0 && label != 1)) continue;
                CodeSnippet snippet = snippetRepo.findById(codeId).orElse(null);
                if (snippet == null) continue;
                String code = snippet.getNormalizedContent() != null
                        ? snippet.getNormalizedContent() : snippet.getRawContent();
                if (code == null || code.isBlank()) continue;
                int used = 0;
                for (LineFeatureExtractor.LabelledLine line
                        : LineFeatureExtractor.extractFileWithNumbers(code)) {
                    if (line.blank()) continue;
                    if (used++ >= 40) break;
                    eval.add(new LineLevelClassifierService.LineSample(label, line.features()));
                }
                if (eval.size() >= 3_000) break;
            }
            return eval.isEmpty() ? "no test lines" : lineModelService.evaluate(eval);
        } catch (Exception e) {
            return "line eval failed: " + e.getMessage();
        }
    }

    // =====================================================================
    // UPSERT CLASSIFICATION
    // =====================================================================

    private int upsertClassifications(List<Map<String, Object>> full,
                                      WekaClassificationService.EvaluationReport report) {
        int upserted = 0;
        for (Map<String, Object> rec : full) {
            Integer codeId = asInt(rec.get("codeId"));
            if (codeId == null) continue;
            CodeSnippet snippet = snippetRepo.findById(codeId).orElse(null);
            if (snippet == null) continue;

            long start = System.nanoTime();
            try {
                double[] fullVec = recordToVector(rec);
                WekaClassificationService.Prediction prediction = clsService.predictFull(fullVec);
                double elapsedMs = (System.nanoTime() - start) / 1_000_000.0;

                // Upsert: cap nhat ban ghi moi nhat neu da co (tranh delete+insert
                // sinh ban ghi trung khi Hibernate doi thu tu flush).
                CodeOriginClassification entity = originRepo
                        .findLatestByCodeSnippetId(codeId)
                        .orElseGet(CodeOriginClassification::new);
                entity.setCodeSnippet(snippet);
                entity.setPredictedOrigin(prediction.label);
                // P(AI) - khong phai max(prob).
                entity.setConfidenceScore(scale(prediction.probAi, 4));
                entity.setModelUsed("Weka-RandomForest");
                entity.setModelVersion(truncate(clsService.getModelVersion(), 20));
                entity.setInferenceTimeMs(scale(elapsedMs, 2));
                entity.setAccuracy(scale(report.accuracy, 4));
                entity.setPrecisionMacro(scale(report.precisionMacro, 4));
                entity.setPrecisionMicro(scale(report.precisionMicro, 4));
                entity.setRecall(scale(report.recallMacro, 4));
                entity.setF1Score(scale(report.f1Macro, 4));
                entity.setCreatedAt(LocalDateTime.now());
                originRepo.save(entity);
                upserted++;
            } catch (Exception e) {
                log.warn("Could not upsert classification for snippet {}: {}", codeId, e.getMessage());
            }
        }
        log.info("Upserted classification rows for {} / {} snippets.", upserted, full.size());
        return upserted;
    }

    // =====================================================================
    // CLUSTERING
    // =====================================================================

    private void runClustering(List<Map<String, Object>> full, Result result) {
        if (full.isEmpty()) return;
        double[][] allVecs = new double[full.size()][];
        List<Integer> allCodeIds = new ArrayList<>();
        for (int i = 0; i < full.size(); i++) {
            allVecs[i] = recordToVector(full.get(i));
            allCodeIds.add(asInt(full.get(i).get("codeId")));
        }
        try {
            WekaClusteringService.ClusterResult km = clusterService.kmeans(allVecs, 8);
            WekaClusteringService.ClusterResult db = clusterService.dbscan(allVecs, 0.5, 5);
            result.kmeansClusters = km.numClusters;
            result.dbscanClusters = db.numClusters;
            result.dbscanNoise = db.numNoise;

            Map<Integer, List<Integer>> groups = new HashMap<>();
            for (int i = 0; i < km.labels.length; i++) {
                groups.computeIfAbsent(km.labels[i], k -> new ArrayList<>()).add(i);
            }
            for (Map.Entry<Integer, List<Integer>> e : groups.entrySet()) {
                Cluster c = new Cluster();
                c.setClusterName("KMeans-" + e.getKey());
                c.setClusterAlgorithm(ClusterAlgorithm.kmeans);
                c.setMemberCount(e.getValue().size());
                c.setIsSuspicious(false);
                c.setCreatedAt(LocalDateTime.now());
                Cluster saved = clusterRepo.save(c);
                for (int idx : e.getValue()) {
                    Integer codeId = allCodeIds.get(idx);
                    if (codeId == null) continue;
                    CodeSnippet sn = snippetRepo.findById(codeId).orElse(null);
                    if (sn == null) continue;
                    ClusterMember cm = new ClusterMember();
                    cm.setCluster(saved);
                    cm.setSnippet(sn);
                    cm.setRoleInCluster(ClusterRole.member);
                    cm.setJoinedAt(LocalDateTime.now());
                    clusterMemberRepo.save(cm);
                }
            }
        } catch (Exception e) {
            log.warn("Clustering skipped: {}", e.getMessage());
        }
    }

    // =====================================================================
    // METADATA
    // =====================================================================

    private static File resolveModelFile(String path) {
        if (path == null || path.isBlank()) path = "ml/model_bundle.weka";
        File f = new File(path);
        if (f.exists()) return f;
        File alt = new File("presentation", path);
        if (alt.exists()) return alt;
        // default to presentation/ if that dir exists
        if (new File("presentation").isDirectory()) return new File("presentation", path);
        return f;
    }

    private void saveModelMetadata(Result result, Map<String, Object> datasetMeta) {
        try {
            Map<String, Object> meta = new LinkedHashMap<>();
            meta.put("modelVersion", result.modelVersion);
            meta.put("datasetHash", result.datasetHash);
            meta.put("trainedAt", LocalDateTime.now().toString());
            meta.put("trainSize", result.trainSize);
            meta.put("testSize", result.testSize);
            meta.put("trainedSamples", result.trainedSamples);
            meta.put("selectedFeatures", result.selectedFeatures);
            meta.put("featureCount", result.selectedFeatures == null ? 0 : result.selectedFeatures.length);
            meta.put("aiThreshold", result.aiThreshold);
            meta.put("uncertainLow", clsService.getUncertainLow());
            meta.put("uncertainHigh", clsService.getUncertainHigh());
            meta.put("testAccuracy", result.testAccuracy);
            meta.put("testAuc", result.testAuc);
            meta.put("testPrecisionMacro", result.testPrecisionMacro);
            meta.put("testRecallMacro", result.testRecallMacro);
            meta.put("testF1Macro", result.testF1Macro);
            meta.put("testConfusionMatrix", result.testConfusionMatrix);
            meta.put("testSupportAi", result.testSupportAi);
            meta.put("testSupportHuman", result.testSupportHuman);
            meta.put("testMetrics", result.testMetrics);
            meta.put("cvMetrics", result.cvMetrics);
            meta.put("lineModelVersion", result.lineModelVersion);
            meta.put("lineMetrics", result.lineMetrics);
            meta.put("dataset", datasetMeta);

            File metaFile = new File(modelMetadataPath);
            metaFile.getParentFile().mkdirs();
            mapper.writeValue(metaFile, meta);
            log.info("Saved model metadata: {}", metaFile.getAbsolutePath());
        } catch (Exception e) {
            log.warn("Could not save model metadata: {}", e.getMessage());
        }
    }

    // =====================================================================
    // VECTOR / JSON HELPERS
    // =====================================================================

    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> readJsonList(String path) throws Exception {
        return mapper.readValue(new File(path), new TypeReference<List<Map<String, Object>>>() {});
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> readMeta(File file) {
        if (file == null || !file.isFile()) return Map.of();
        try {
            return mapper.readValue(file, new TypeReference<Map<String, Object>>() {});
        } catch (Exception e) {
            log.warn("Could not read dataset metadata {}: {}", file, e.getMessage());
            return Map.of();
        }
    }

    private List<WekaClassificationService.TrainingSample> toSamples(
            List<Map<String, Object>> records, String[] featureNames) {
        List<WekaClassificationService.TrainingSample> samples = new ArrayList<>(records.size());
        for (Map<String, Object> rec : records) {
            Integer label = asInt(rec.get("label"));
            if (label == null) continue;
            double[] vector = MlFeatureVectorBuilder.toModelVector(
                    recordToVector(rec), featureNames);
            samples.add(new WekaClassificationService.TrainingSample(label, vector));
        }
        return samples;
    }

    private double[] recordToVector(Map<String, Object> rec) {
        Object f = rec.get("features");
        Map<String, Object> fmap = (f instanceof Map) ? (Map<String, Object>) f : new HashMap<>();
        double[] vec = new double[MlFeatureVectorBuilder.FEATURE_NAMES.length];
        for (int i = 0; i < MlFeatureVectorBuilder.FEATURE_NAMES.length; i++) {
            Object v = fmap.get(MlFeatureVectorBuilder.FEATURE_NAMES[i]);
            double d = 0.0;
            if (v instanceof Number) d = ((Number) v).doubleValue();
            else if (v != null) {
                try { d = Double.parseDouble(String.valueOf(v)); } catch (Exception ignored) {}
            }
            if (Double.isNaN(d) || Double.isInfinite(d)) d = 0.0;
            vec[i] = d;
        }
        return vec;
    }

    private Integer asInt(Object o) {
        if (o instanceof Number) return ((Number) o).intValue();
        if (o != null) {
            try { return Integer.parseInt(String.valueOf(o)); } catch (Exception ignored) {}
        }
        return null;
    }

    private int asInt(Object o, int fallback) {
        Integer value = asInt(o);
        return value == null ? fallback : value;
    }

    private long countLabel(List<Map<String, Object>> records, int label) {
        return records.stream().filter(r -> asInt(r.get("label"), -1) == label).count();
    }

    private String asString(Object o) {
        return o == null ? null : String.valueOf(o);
    }

    private BigDecimal scale(double value, int scale) {
        if (!Double.isFinite(value)) return BigDecimal.ZERO;
        return BigDecimal.valueOf(value).setScale(scale, java.math.RoundingMode.HALF_UP);
    }

    private String truncate(String value, int max) {
        if (value == null) return null;
        return value.length() <= max ? value : value.substring(0, max);
    }

    private String abbreviateHash(String hash) {
        if (hash == null) return "null";
        return hash.length() <= 12 ? hash : hash.substring(0, 12);
    }

    // =====================================================================
    // RESULT
    // =====================================================================

    public static class Result {
        public String dataDir;
        public int trainSize, testSize, fullSize, trainedSamples;
        public double testAccuracy;
        public double testAuc;
        public double testPrecisionMacro;
        public double testRecallMacro;
        public double testF1Macro;
        public String testConfusionMatrix;
        public int testSupportAi, testSupportHuman;
        public String testMetrics;
        public String cvMetrics;
        public String calibrationStatus;
        public String datasetHash;
        public String modelVersion;
        public double aiThreshold;
        public String[] selectedFeatures;
        public int kmeansClusters, dbscanClusters, dbscanNoise;
        public String modelPath;
        public String lineModelVersion;
        public String lineMetrics;
        public int classificationRowsUpserted;
        public List<MlFeatureImportanceService.Importance> topFeatures;
    }
}
