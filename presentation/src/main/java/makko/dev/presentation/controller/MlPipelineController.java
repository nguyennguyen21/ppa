package makko.dev.presentation.controller;

import makko.dev.application.service.classification.AiLineDetectionService;
import makko.dev.application.service.classification.LineLevelClassifierService;
import makko.dev.application.service.classification.AiOriginClassificationService;
import makko.dev.application.service.ml.feature.MlFeatureImportanceService;
import makko.dev.application.service.ml.scheduler.MlRetrainScheduler;
import makko.dev.application.service.ml.model.WekaClassificationService;
import makko.dev.application.usecase.ml.RunMlPipelineUseCase;
import makko.dev.application.usecase.ml.RunSemiSupervisedExperimentUseCase;
import makko.dev.application.service.snippet.analysis.SnippetMetricsService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

@RestController
@RequestMapping("/api/v1/ml")
public class MlPipelineController {

    private static final Logger log = LoggerFactory.getLogger(MlPipelineController.class);

    private final RunMlPipelineUseCase runMlPipelineUseCase;
    private final RunSemiSupervisedExperimentUseCase runSemiSupervisedExperimentUseCase;
    private final WekaClassificationService classificationService;
    private final LineLevelClassifierService lineLevelClassifierService;
    private final AiLineDetectionService aiLineDetectionService;
    private final MlRetrainScheduler retrainScheduler;
    private final SnippetMetricsService snippetMetricsService;
    private final AiOriginClassificationService aiOriginClassificationService;

    public MlPipelineController(RunMlPipelineUseCase runMlPipelineUseCase,
                                RunSemiSupervisedExperimentUseCase runSemiSupervisedExperimentUseCase,
                                WekaClassificationService classificationService,
                                LineLevelClassifierService lineLevelClassifierService,
                                AiLineDetectionService aiLineDetectionService,
                                MlRetrainScheduler retrainScheduler,
                                SnippetMetricsService snippetMetricsService,
                                AiOriginClassificationService aiOriginClassificationService) {
        this.runMlPipelineUseCase = runMlPipelineUseCase;
        this.runSemiSupervisedExperimentUseCase = runSemiSupervisedExperimentUseCase;
        this.classificationService = classificationService;
        this.lineLevelClassifierService = lineLevelClassifierService;
        this.aiLineDetectionService = aiLineDetectionService;
        this.retrainScheduler = retrainScheduler;
        this.snippetMetricsService = snippetMetricsService;
        this.aiOriginClassificationService = aiOriginClassificationService;
    }

    @PostMapping("/run")
    public CompletableFuture<ResponseEntity<Map<String, Object>>> run(
            @RequestParam(defaultValue = "0.2") double testRatio) {
        log.info("Received request to run ML pipeline (testRatio={})", testRatio);
        return runMlPipelineUseCase.run(testRatio).thenApply(r -> {
            Map<String, Object> body = new LinkedHashMap<>();
            body.put("dataDir", r.dataDir);
            body.put("datasetHash", r.datasetHash);
            body.put("modelVersion", r.modelVersion);
            body.put("aiThreshold", r.aiThreshold);
            body.put("selectedFeatures", r.selectedFeatures);
            body.put("trainSize", r.trainSize);
            body.put("testSize", r.testSize);
            body.put("fullSize", r.fullSize);
            body.put("trainedSamples", r.trainedSamples);
            body.put("testAccuracy", r.testAccuracy);
            body.put("testAuc", r.testAuc);
            body.put("testPrecisionMacro", r.testPrecisionMacro);
            body.put("testRecallMacro", r.testRecallMacro);
            body.put("testF1Macro", r.testF1Macro);
            body.put("testConfusionMatrix", r.testConfusionMatrix);
            body.put("testSupportAi", r.testSupportAi);
            body.put("testSupportHuman", r.testSupportHuman);
            body.put("testUncertainCount", r.testUncertainCount);
            body.put("testClassifiedCount", r.testClassifiedCount);
            body.put("testCoverage", r.testCoverage);
            body.put("testMetrics", r.testMetrics);
            body.put("cvMetrics", r.cvMetrics);
            body.put("lineModelVersion", r.lineModelVersion);
            body.put("lineMetrics", r.lineMetrics);
            body.put("classificationRowsUpserted", r.classificationRowsUpserted);
            body.put("topFeatures", describeImportances(r));
            body.put("featureStability", r.featureStability);
            body.put("featureSelectionFrequency", r.featureSelectionFrequency);
            body.put("modelComparison", r.modelComparison);
            body.put("modelComparisonResults", r.modelComparisonResults);
            body.put("algorithmComparison", r.algorithmComparison);
            body.put("kmeansClusters", r.kmeansClusters);
            body.put("dbscanClusters", r.dbscanClusters);
            body.put("dbscanNoise", r.dbscanNoise);
            body.put("modelPath", r.modelPath);
            return ResponseEntity.ok(body);
        }).exceptionally(e -> {
            Map<String, Object> err = new LinkedHashMap<>();
            Throwable cause = e.getCause() == null ? e : e.getCause();
            err.put("error", cause.getMessage());
            return ResponseEntity.internalServerError().body(err);
        });
    }

    /** Trang thai model hien tai (khong chay pipeline). */
    @GetMapping("/status")
    public ResponseEntity<Map<String, Object>> status() {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("classificationModel", classificationService.describe());
        body.put("classificationModelVersion", classificationService.getModelVersion());
        body.put("classificationReady", classificationService.isTrained());
        body.put("featureCount", classificationService.getFeatureNames().length);
        body.put("aiThreshold", classificationService.getAiThreshold());
        body.put("uncertainLow", classificationService.getUncertainLow());
        body.put("uncertainHigh", classificationService.getUncertainHigh());

        body.put("lineModel", lineLevelClassifierService.describe());
        body.put("lineModelVersion", lineLevelClassifierService.getModelVersion());
        // Phan biet model da load (loaded) va model thuc su duoc su dung (enabled).
        // Line detection hien tai chi dung heuristic, nen enabled = false du model cu
        // van con ton tai tren dia.
        body.put("lineModelLoaded", lineLevelClassifierService.isTrained());
        body.put("lineModelReady", aiLineDetectionService.isModelBased());

        body.put("retrainEnabled", retrainScheduler.isEnabled());
        body.put("retrainRunning", retrainScheduler.isRunning());
        body.put("retrainMinLabeled", retrainScheduler.getMinLabeled());
        return ResponseEntity.ok(body);
    }

    /**
     * Cong khai nguong phan loai dang dung de UI/bao cao hien thi dung mot
     * nguon (ClassificationPolicy), khong tu doan nguong o client.
     */
    @GetMapping("/classification-policy")
    public ResponseEntity<Map<String, Object>> classificationPolicy() {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("source", "ppa.classification.*");
        body.put("aiThreshold", classificationService.getAiThreshold());
        body.put("uncertainLow", classificationService.getUncertainLow());
        body.put("uncertainHigh", classificationService.getUncertainHigh());
        body.put("lineThreshold", aiLineDetectionService.getThreshold());
        body.put("modelVersion", classificationService.getModelVersion());
        return ResponseEntity.ok(body);
    }

    /** Trigger retrain thu cong, co cung guard voi scheduler. */
    @PostMapping("/retrain")
    public ResponseEntity<Map<String, Object>> retrain() {
        boolean started = retrainScheduler.triggerNow();
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("started", started);
        body.put("running", retrainScheduler.isRunning());
        body.put("minLabeled", retrainScheduler.getMinLabeled());
        if (!started) {
            body.put("message", "Retrain not started: already running or not enough labeled data.");
            return ResponseEntity.status(409).body(body);
        }
        return ResponseEntity.accepted().body(body);
    }

    /**
     * Tinh lai feature metrics theo cong thuc moi nhat. Can goi mot lan sau khi
     * nang cap bo feature (P2) de cac cot moi khong con NULL/0.
     *
     * @param assignmentId neu bo trong se tinh lai tat ca snippet da xu ly
     */
    @PostMapping("/rebuild-features")
    public ResponseEntity<Map<String, Object>> rebuildFeatures(
            @RequestParam(value = "assignmentId", required = false) String assignmentId) {
        long start = System.currentTimeMillis();
        int updated = snippetMetricsService.recomputeFeatureMetrics(assignmentId);
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("assignmentId", assignmentId == null || assignmentId.isBlank() ? "*" : assignmentId);
        body.put("updatedSnippets", updated);
        body.put("elapsedMs", System.currentTimeMillis() - start);
        return ResponseEntity.ok(body);
    }

    /**
     * Chay backfill phan loai AI-origin ngay lap tuc (khong doi scheduler).
     * Dung sau khi retrain hoac rebuild-features.
     */
    @PostMapping("/backfill")
    public ResponseEntity<Map<String, Object>> backfill() {
        long start = System.currentTimeMillis();
        int classified = aiOriginClassificationService.runBackfillOnce();
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("classified", classified);
        body.put("modelVersion", classificationService.getModelVersion());
        body.put("elapsedMs", System.currentTimeMillis() - start);
        return ResponseEntity.ok(body);
    }

    /**
     * Phan loai lai toan bo snippet cua mot assignment bang model hien tai,
     * ke ca snippet da co ket qua cu. Dung sau khi doi nhan actor.
     */
    @PostMapping("/reclassify")
    public ResponseEntity<Map<String, Object>> reclassify(
            @RequestParam("assignmentId") String assignmentId) {
        long start = System.currentTimeMillis();
        int updated = aiOriginClassificationService.reclassifyAssignment(assignmentId);
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("assignmentId", assignmentId);
        body.put("reclassified", updated);
        body.put("modelVersion", classificationService.getModelVersion());
        body.put("elapsedMs", System.currentTimeMillis() - start);
        return ResponseEntity.ok(body);
    }

    /**
     * Chay thuc nghiem semi-supervised (Pipeline 1 vs Pipeline 2) tren dataset
     * hien co (train.json/test.json). Khong thay doi DB, khong ghi de model.
     */
    @PostMapping("/semisupervised/run")
    public ResponseEntity<Map<String, Object>> runSemiSupervised(
            @RequestParam(value = "dataDir", required = false) String dataDir,
            @RequestParam(value = "confidenceThreshold", defaultValue = "0.9") double confidenceThreshold) {
        try {
            long start = System.currentTimeMillis();
            makko.dev.application.service.ml.semisupervised.SemiSupervisedConfig cfg =
                    new makko.dev.application.service.ml.semisupervised.SemiSupervisedConfig(
                            confidenceThreshold, 0.5, 300, 42, 100);
            RunSemiSupervisedExperimentUseCase.Result r =
                    runSemiSupervisedExperimentUseCase.run(dataDir, cfg, null);
            Map<String, Object> body = new LinkedHashMap<>();
            body.put("dataDir", r.dataDir);
            body.put("trainSize", r.trainSize);
            body.put("testSize", r.testSize);
            body.put("scenarios", r.summary.get("scenarios"));
            body.put("elapsedMs", System.currentTimeMillis() - start);
            return ResponseEntity.ok(body);
        } catch (Exception e) {
            Map<String, Object> err = new LinkedHashMap<>();
            err.put("error", e.getMessage());
            return ResponseEntity.internalServerError().body(err);
        }
    }

    private List<Map<String, Object>> describeImportances(RunMlPipelineUseCase.Result r) {
        List<Map<String, Object>> out = new ArrayList<>();
        if (r.topFeatures == null) {
            return out;
        }
        for (MlFeatureImportanceService.Importance imp : r.topFeatures) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("feature", imp.feature);
            item.put("score", imp.score);
            out.add(item);
        }
        return out;
    }
}
