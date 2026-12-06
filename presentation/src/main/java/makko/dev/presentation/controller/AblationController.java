package makko.dev.presentation.controller;

import makko.dev.application.service.ml.evaluation.AblationStudyService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.Map;

/** API rieng cho ablation study; khong goi pipeline retrain production. */
@RestController
@RequestMapping("/api/v1/ml/ablation")
public class AblationController {

    private static final Logger log = LoggerFactory.getLogger(AblationController.class);
    private final AblationStudyService ablationStudyService;

    public AblationController(AblationStudyService ablationStudyService) {
        this.ablationStudyService = ablationStudyService;
    }

    @PostMapping("/run")
    public ResponseEntity<Map<String, Object>> run() {
        try {
            return ResponseEntity.ok(ablationStudyService.run());
        } catch (Exception exception) {
            log.error("Ablation study failed", exception);
            Map<String, Object> error = new LinkedHashMap<>();
            error.put("status", "failed");
            error.put("error", exception.getMessage());
            return ResponseEntity.internalServerError().body(error);
        }
    }
}
