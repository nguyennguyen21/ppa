package makko.dev.presentation.controller;

import makko.dev.application.service.ml.model.ModelComparisonStudyService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.Map;

/** API rieng cho so sanh cac thuat toan phan loai; khong goi pipeline retrain production. */
@RestController
@RequestMapping({"/api/v1/ml/model-comparison", "/api/v1/ml/compare", "/api/v1/ml/model-compare"})
public class ModelComparisonController {

    private static final Logger log = LoggerFactory.getLogger(ModelComparisonController.class);
    private final ModelComparisonStudyService modelComparisonStudyService;

    public ModelComparisonController(ModelComparisonStudyService modelComparisonStudyService) {
        this.modelComparisonStudyService = modelComparisonStudyService;
    }

    @PostMapping("/run")
    public ResponseEntity<Map<String, Object>> run() {
        try {
            return ResponseEntity.ok(modelComparisonStudyService.run());
        } catch (Exception exception) {
            log.error("Model comparison failed", exception);
            Map<String, Object> error = new LinkedHashMap<>();
            error.put("status", "failed");
            error.put("error", exception.getMessage());
            return ResponseEntity.internalServerError().body(error);
        }
    }
}
