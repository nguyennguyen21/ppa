package makko.dev.presentation.controller;

import jakarta.validation.constraints.NotBlank;
import makko.dev.application.dto.response.SimilarityCalculationResponse;
import makko.dev.application.usecase.plagiarism.CalculateSimilarityUseCase;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/**
 * REST Controller for similarity calculation endpoints
 */
@RestController
@RequestMapping("/api/v1/similarity")
public class SimilarityCalculationController {

    private static final Logger log = LoggerFactory.getLogger(SimilarityCalculationController.class);

    private final CalculateSimilarityUseCase calculateSimilarityUseCase;

    public SimilarityCalculationController(CalculateSimilarityUseCase calculateSimilarityUseCase) {
        this.calculateSimilarityUseCase = calculateSimilarityUseCase;
    }

    /**
     * Calculate similarity for all snippet pairs in an assignment
     *
     * @param assignmentId The assignment ID to analyze
     * @return Similarity calculation results
     */
    @PostMapping("/calculate/{assignmentId}")
    public ResponseEntity<SimilarityCalculationResponse> calculateSimilarity(
            @PathVariable @NotBlank(message = "Assignment ID must not be blank") String assignmentId) {

        log.info("Received request to calculate similarity for assignment: {}", assignmentId);

        try {
            SimilarityCalculationResponse response = calculateSimilarityUseCase.execute(assignmentId);

            if (response.success()) {
                log.info("Similarity calculation successful for assignment {}: {} comparisons, {} plagiarism cases",
                        assignmentId, response.totalComparisons(), response.plagiarismDetected());
                return ResponseEntity.ok(response);
            } else {
                log.warn("Similarity calculation failed for assignment {}: {}",
                        assignmentId, response.message());
                return ResponseEntity.badRequest().body(response);
            }

        } catch (IllegalArgumentException e) {
            log.warn("Invalid request for assignment {}: {}", assignmentId, e.getMessage());
            return ResponseEntity.badRequest().body(new SimilarityCalculationResponse(
                    false,
                    "Invalid request: " + e.getMessage(),
                    assignmentId,
                    0,
                    0,
                    java.util.List.of(),
                    java.time.LocalDateTime.now()
            ));

        } catch (Exception e) {
            log.error("Unexpected error calculating similarity for assignment {}", assignmentId, e);
            return ResponseEntity.internalServerError().body(new SimilarityCalculationResponse(
                    false,
                    "System error: " + e.getMessage(),
                    assignmentId,
                    0,
                    0,
                    java.util.List.of(),
                    java.time.LocalDateTime.now()
            ));
        }
    }

    /**
     * Get similarity results for a specific assignment (if already calculated)
     * This is a placeholder for future implementation with persistent storage
     *
     * @param assignmentId The assignment ID to query
     * @return Previously calculated similarity results
     */
    @GetMapping("/results/{assignmentId}")
    public ResponseEntity<SimilarityCalculationResponse> getSimilarityResults(
            @PathVariable @NotBlank(message = "Assignment ID must not be blank") String assignmentId) {

        log.info("Received request to get similarity results for assignment: {}", assignmentId);

        // For now, just recalculate (future: load from persistent storage)
        try {
            SimilarityCalculationResponse response = calculateSimilarityUseCase.execute(assignmentId);
            return ResponseEntity.ok(response);

        } catch (Exception e) {
            log.error("Error getting similarity results for assignment {}", assignmentId, e);
            return ResponseEntity.internalServerError().body(new SimilarityCalculationResponse(
                    false,
                    "System error: " + e.getMessage(),
                    assignmentId,
                    0,
                    0,
                    java.util.List.of(),
                    java.time.LocalDateTime.now()
            ));
        }
    }
}