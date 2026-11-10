package makko.dev.presentation.controller;

import makko.dev.application.usecase.ml.RunMlPipelineUseCase;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.concurrent.CompletableFuture;

@RestController
@RequestMapping("/api/v1/ml")
public class MlPipelineController {

    private static final Logger log = LoggerFactory.getLogger(MlPipelineController.class);
    private final RunMlPipelineUseCase runMlPipelineUseCase;

    public MlPipelineController(RunMlPipelineUseCase runMlPipelineUseCase) {
        this.runMlPipelineUseCase = runMlPipelineUseCase;
    }

    @PostMapping("/run")
    public CompletableFuture<ResponseEntity<Map<String, Object>>> run(@RequestParam(defaultValue = "0.2") double testRatio) {
        log.info("Received request to run ML pipeline (testRatio={})", testRatio);
        return runMlPipelineUseCase.run(testRatio).thenApply(r -> {
            Map<String, Object> body = new java.util.HashMap<>();
            body.put("dataDir", r.dataDir);
            body.put("trainSize", r.trainSize);
            body.put("testSize", r.testSize);
            body.put("fullSize", r.fullSize);
            body.put("trainedSamples", r.trainedSamples);
            body.put("testAccuracy", r.testAccuracy);
            body.put("testAuc", r.testAuc);
            body.put("testMetrics", r.testMetrics);
            body.put("kmeansClusters", r.kmeansClusters);
            body.put("dbscanClusters", r.dbscanClusters);
            body.put("dbscanNoise", r.dbscanNoise);
            body.put("modelPath", r.modelPath);
            return ResponseEntity.ok(body);
        }).exceptionally(e -> {
            Map<String, Object> err = new java.util.HashMap<>();
            err.put("error", e.getMessage());
            return ResponseEntity.internalServerError().body(err);
        });
    }
}
