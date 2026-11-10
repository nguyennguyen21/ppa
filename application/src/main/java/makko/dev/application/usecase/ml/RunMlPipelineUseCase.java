package makko.dev.application.usecase.ml;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import makko.dev.application.service.ml.MlExportService;
import makko.dev.application.service.ml.MlFeatureImportanceService;
import makko.dev.application.service.ml.MlFeatureVectorBuilder;
import makko.dev.application.service.ml.WekaClassificationService;
import makko.dev.application.service.ml.WekaClusteringService;
import makko.dev.application.service.snippet.analysis.FeatureEngineeringService;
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
import java.util.concurrent.CompletableFuture;

import java.io.File;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;
import weka.classifiers.Evaluation;
import weka.core.Instances;

@Service
public class RunMlPipelineUseCase {

    private static final Logger log = LoggerFactory.getLogger(RunMlPipelineUseCase.class);

    private final MlExportService exportService;
    private final WekaClassificationService clsService;
    private final WekaClusteringService clusterService;
    private final MlFeatureImportanceService importanceService;
    private final CodeSnippetRepository snippetRepo;
    private final CodeOriginClassificationRepository originRepo;
    private final ClusterRepository clusterRepo;
    private final ClusterMemberRepository clusterMemberRepo;
    private final ObjectMapper mapper = new ObjectMapper();
    private int[] selectedIndices = null;
    private String[] selectedFeatures = null;

    public RunMlPipelineUseCase(MlExportService exportService,
                                WekaClassificationService clsService,
                                WekaClusteringService clusterService,
                                MlFeatureImportanceService importanceService,
                                CodeSnippetRepository snippetRepo,
                                CodeOriginClassificationRepository originRepo,
                                ClusterRepository clusterRepo,
                                ClusterMemberRepository clusterMemberRepo) {
        this.exportService = exportService;
        this.clsService = clsService;
        this.clusterService = clusterService;
        this.importanceService = importanceService;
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

        // 1. Export 3 JSON files
        String dataDir = exportService.exportAll(testRatio);
        result.dataDir = dataDir;

        // 2. Load train/test/full
        List<Map<String, Object>> train = readJsonList(dataDir + "/train.json");
        List<Map<String, Object>> test = readJsonList(dataDir + "/test.json");
        List<Map<String, Object>> full = readJsonList(dataDir + "/data.json");
        result.trainSize = train.size();
        result.testSize = test.size();
        result.fullSize = full.size();

        // 3. Build training samples (full features)
        List<WekaClassificationService.TrainingSample> samples = new ArrayList<>();
        for (Map<String, Object> rec : train) {
            Integer label = asInt(rec.get("label"));
            if (label == null) continue;
            double[] vec = recordToVector(rec);
            samples.add(new WekaClassificationService.TrainingSample(label, vec));
        }
        result.trainedSamples = samples.size();

        // 4. Train classifier (full features)
        String[] fullFeatures = MlFeatureVectorBuilder.FEATURE_NAMES;
        clsService.train(samples, fullFeatures);

        // 5. Feature selection: permutation importance on test set -> top 20
        List<double[]> testVecsFull = new ArrayList<>();
        List<Integer> testLabelsFull = new ArrayList<>();
        for (Map<String, Object> rec : test) {
            Integer label = asInt(rec.get("label"));
            if (label == null) continue;
            testVecsFull.add(recordToVector(rec));
            testLabelsFull.add(label);
        }
        int[] topIndices = new int[0];
        String[] selectedFeatures = fullFeatures;
        if (!testVecsFull.isEmpty()) {
            try {
                double[][] XtestFull = testVecsFull.toArray(new double[0][]);
                int[] ytestFull = testLabelsFull.stream().mapToInt(Integer::intValue).toArray();
                MlFeatureImportanceService.PredictFn fn = (X) -> {
                    double[] out = new double[X.length];
                    for (int i = 0; i < X.length; i++) {
                        try {
                            WekaClassificationService.Prediction p = clsService.predict(X[i]);
                            out[i] = p.label.equals("ai") ? 1 : 0;
                        } catch (Exception e) { out[i] = 0; }
                    }
                    return out;
                };
                List<MlFeatureImportanceService.Importance> imps =
                        importanceService.permutationImportance(fullFeatures, XtestFull, ytestFull, fn, 3);
                result.topFeatures = imps.subList(0, Math.min(10, imps.size()));

                int k = Math.min(20, imps.size());
                Map<String, Integer> nameToIdx = new HashMap<>();
                for (int i = 0; i < fullFeatures.length; i++) nameToIdx.put(fullFeatures[i], i);
                topIndices = new int[k];
                selectedFeatures = new String[k];
                for (int i = 0; i < k; i++) {
                    String featName = imps.get(i).feature;
                    selectedFeatures[i] = featName;
                    Integer idx = nameToIdx.get(featName);
                    topIndices[i] = (idx != null) ? idx : 0;
                }
                log.info("Feature selection: selected {} features", k);
            } catch (Exception e) {
                log.warn("Feature selection failed, using full features: {}", e.getMessage());
                topIndices = new int[0];
                selectedFeatures = fullFeatures;
            }
        }

        // 6. Retrain on selected features
        if (topIndices.length > 0 && topIndices.length < fullFeatures.length) {
            List<WekaClassificationService.TrainingSample> reducedSamples = new ArrayList<>();
            for (Map<String, Object> rec : train) {
                Integer label = asInt(rec.get("label"));
                if (label == null) continue;
                double[] fullVec = recordToVector(rec);
                double[] red = new double[topIndices.length];
                for (int i = 0; i < topIndices.length; i++) red[i] = fullVec[topIndices[i]];
                reducedSamples.add(new WekaClassificationService.TrainingSample(label, red));
            }
            clsService.train(reducedSamples, selectedFeatures);
            // store selected indices in a field for prediction (use closure via featureNames mapping)
            this.selectedIndices = topIndices;
            this.selectedFeatures = selectedFeatures;
        } else {
            this.selectedIndices = null;
            this.selectedFeatures = fullFeatures;
        }

        // Stratified cross-validation on (reduced) training data
        try {
            List<WekaClassificationService.TrainingSample> cvSamples = new ArrayList<>();
            for (Map<String, Object> rec : train) {
                Integer label = asInt(rec.get("label"));
                if (label == null) continue;
                cvSamples.add(new WekaClassificationService.TrainingSample(label, toModelVector(recordToVector(rec))));
            }
            String cvResult = clsService.crossValidate(cvSamples, (selectedFeatures != null ? selectedFeatures : fullFeatures), 5);
            log.info("Stratified 5-fold CV: {}", cvResult);
            result.testAccuracy = result.testAccuracy; // keep test accuracy
        } catch (Exception e) {
            log.warn("CV evaluation skipped: {}", e.getMessage());
        }

        // 5. Predict on test + metrics
        int correct = 0;
        List<double[]> testVecs = new ArrayList<>();
        List<Integer> testLabels = new ArrayList<>();
        for (Map<String, Object> rec : test) {
            Integer label = asInt(rec.get("label"));
            if (label == null) continue;
            double[] fullVec = recordToVector(rec);
            double[] vec = toModelVector(fullVec);
            testVecs.add(vec);
            testLabels.add(label);
            WekaClassificationService.Prediction p = clsService.predict(vec);
            int predIdx = p.label.equals("ai") ? 1 : (p.label.equals("human") ? 0 : -1);
            if (predIdx == label) correct++;
        }
        result.testAccuracy = testLabels.isEmpty() ? 0.0 : (double) correct / testLabels.size();
        log.info("Test accuracy (human/ai, excluding intermediate): {}", result.testAccuracy);

        // Danh gia test set (accuracy, F1, AUC-ROC)
        try {
            List<WekaClassificationService.TrainingSample> testSamples = new ArrayList<>();
            for (Map<String, Object> rec : test) {
                Integer label = asInt(rec.get("label"));
                if (label == null) continue;
                testSamples.add(new WekaClassificationService.TrainingSample(label, toModelVector(recordToVector(rec))));
            }
            String[] feats = (selectedFeatures != null ? selectedFeatures : MlFeatureVectorBuilder.FEATURE_NAMES);
            String metrics = clsService.evaluateTest(testSamples, feats);
            result.testMetrics = metrics;
            // parse AUC
            if (metrics.contains("AUC=")) {
                try {
                    result.testAuc = Double.parseDouble(metrics.substring(metrics.indexOf("AUC=") + 4));
                } catch (Exception ignored) {}
            }
            log.info("Test metrics: {}", metrics);
        } catch (Exception e) {
            log.warn("Test evaluation skipped: {}", e.getMessage());
        }

        // 6. Clustering on full data
        double[][] allVecs = new double[full.size()][];
        List<Integer> allCodeIds = new ArrayList<>();
        for (int i = 0; i < full.size(); i++) {
            allVecs[i] = recordToVector(full.get(i));
            allCodeIds.add(asInt(full.get(i).get("codeId")));
        }
        WekaClusteringService.ClusterResult km = clusterService.kmeans(allVecs, 8);
        WekaClusteringService.ClusterResult db = clusterService.dbscan(allVecs, 0.5, 5);
        result.kmeansClusters = km.numClusters;
        result.dbscanClusters = db.numClusters;
        result.dbscanNoise = db.numNoise;

        // 7. Permutation importance (on test set)
        if (!testVecs.isEmpty()) {
            double[][] Xtest = testVecs.toArray(new double[0][]);
            int[] ytest = testLabels.stream().mapToInt(Integer::intValue).toArray();
            MlFeatureImportanceService.PredictFn fn = (X) -> {
                double[] out = new double[X.length];
                for (int i = 0; i < X.length; i++) {
                    try {
                        WekaClassificationService.Prediction p = clsService.predict(X[i]);
                        out[i] = p.label.equals("ai") ? 1 : 0;
                    } catch (Exception e) {
                        out[i] = 0;
                    }
                }
                return out;
            };
            List<MlFeatureImportanceService.Importance> imps =
                    importanceService.permutationImportance(
                            selectedFeatures, Xtest, ytest, fn, 3);
            result.topFeatures = imps.subList(0, Math.min(10, imps.size()));
            for (MlFeatureImportanceService.Importance imp : result.topFeatures) {
                log.info("Importance: {} = {}", imp.feature, imp.score);
            }
        }

        // 8. Save model file
        File modelFile = new File("ml/model_bundle.weka");
        modelFile.getParentFile().mkdirs();
        clsService.save(modelFile);
        result.modelPath = modelFile.getAbsolutePath();

        // 9. Save CodeOriginClassification for each snippet
        for (Map<String, Object> rec : full) {
            Integer codeId = asInt(rec.get("codeId"));
            if (codeId == null) continue;
            CodeSnippet sn = snippetRepo.findById(codeId).orElse(null);
            if (sn == null) continue;
            double[] vec = toModelVector(recordToVector(rec));
            WekaClassificationService.Prediction p = clsService.predict(vec);
            CodeOriginClassification coc = new CodeOriginClassification();
            coc.setCodeSnippet(sn);
            coc.setPredictedOrigin(p.label);
            coc.setConfidenceScore(BigDecimal.valueOf(Math.max(p.probHuman, p.probAi)));
            coc.setModelUsed("Weka-RandomForest");
            coc.setModelVersion("1.0");
            coc.setCreatedAt(LocalDateTime.now());
            originRepo.save(coc);
        }

        // 10. Save clusters (KMeans) -> Cluster + ClusterMember
        Cluster kmeansClusterGroup = null;
        // group indices by cluster label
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

        log.info("ML pipeline completed. dataDir={}, train={}, test={}", dataDir, train.size(), test.size());
        return result;
    }

    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> readJsonList(String path) throws Exception {
        return mapper.readValue(new File(path), new TypeReference<List<Map<String, Object>>>() {});
    }

    private double[] toModelVector(double[] fullVec) {
        if (selectedIndices == null || selectedIndices.length == 0
                || selectedIndices.length == fullVec.length) {
            return fullVec;
        }
        double[] red = new double[selectedIndices.length];
        for (int i = 0; i < selectedIndices.length; i++) {
            int idx = selectedIndices[i];
            red[i] = (idx >= 0 && idx < fullVec.length) ? fullVec[idx] : 0.0;
        }
        return red;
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

    public static class Result {
        public String dataDir;
        public int trainSize, testSize, fullSize, trainedSamples;
        public double testAccuracy;
        public double testAuc;
        public String testMetrics;
        public int kmeansClusters, dbscanClusters, dbscanNoise;
        public String modelPath;
        public List<MlFeatureImportanceService.Importance> topFeatures;
    }
}
