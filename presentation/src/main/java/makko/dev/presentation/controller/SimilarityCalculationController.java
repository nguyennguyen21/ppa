package makko.dev.presentation.controller;

import jakarta.validation.constraints.NotBlank;
import makko.dev.application.dto.response.AiReferenceMatchResponse;
import makko.dev.application.dto.response.SimilarityCalculationResponse;
import makko.dev.application.service.similarity.SimilarityResultQueryService;
import makko.dev.application.usecase.similarity.CalculateSimilarityUseCase;
import makko.dev.application.usecase.similarity.FindAiReferenceMatchUseCase;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;


/**
 * REST Controller for similarity calculation endpoints
 */
@RestController
@RequestMapping("/api/v1/similarity")
public class SimilarityCalculationController {

    private static final Logger log = LoggerFactory.getLogger(SimilarityCalculationController.class);

    /** Nguong tra ve khi khong tim duoc cap AI tham chieu (cung key voi use case). */
    @org.springframework.beans.factory.annotation.Value("${ppa.ai-reference.threshold:0.60}")
    private double aiReferenceThreshold = 0.60;

    /** Ket qua tuong dong gan voi bai lam va danh tinh sinh vien. */
    private static final CacheControl READ_CACHE = CacheControl.noStore();

    private final CalculateSimilarityUseCase calculateSimilarityUseCase;
    private final SimilarityResultQueryService similarityResultQueryService;
    private final FindAiReferenceMatchUseCase findAiReferenceMatchUseCase;

    public SimilarityCalculationController(CalculateSimilarityUseCase calculateSimilarityUseCase,
                                           SimilarityResultQueryService similarityResultQueryService,
                                           FindAiReferenceMatchUseCase findAiReferenceMatchUseCase) {
        this.calculateSimilarityUseCase = calculateSimilarityUseCase;
        this.similarityResultQueryService = similarityResultQueryService;
        this.findAiReferenceMatchUseCase = findAiReferenceMatchUseCase;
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
                // Cap nhat cache de GET ngay sau do khong phai tinh lai.
                similarityResultQueryService.put(assignmentId, response);
                return ResponseEntity.ok(response);
            } else {
                log.warn("Similarity calculation failed for assignment {}: {}",
                        assignmentId, response.message());
                similarityResultQueryService.invalidate(assignmentId);
                return ResponseEntity.badRequest().body(response);
            }

        } catch (IllegalArgumentException e) {
            log.warn("Invalid request for assignment {}: {}", assignmentId, e.getMessage());
            similarityResultQueryService.invalidate(assignmentId);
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
            similarityResultQueryService.invalidate(assignmentId);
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
     * Tim code AI giong nhat voi mot snippet (thu vien {@code AI_*.cpp}).
     *
     * <p>Endpoint doc, khong ghi ket qua vao {@code similarity_results}: chi de
     * UI hien them mot khung code AI cho nguoi dung doi chieu.</p>
     *
     * @param codeId snippet can kiem tra
     * @return cap giong nhat va cac diem thanh phan
     */
    @GetMapping("/ai-match/{codeId}")
    public ResponseEntity<AiReferenceMatchResponse> getAiReferenceMatch(
            @PathVariable Integer codeId) {
        try {
            return ResponseEntity.ok(findAiReferenceMatchUseCase.findBestMatch(codeId));
        } catch (Exception e) {
            log.error("Error finding AI reference match for snippet {}", codeId, e);
            return ResponseEntity.ok(AiReferenceMatchResponse.notFound(codeId, aiReferenceThreshold));
        }
    }

    /**
     * Get similarity results for a specific assignment (if already calculated)
     *
     * <p>Ket qua duoc cache trong {@link SimilarityResultQueryService} theo TTL
     * cau hinh ({@code ppa.cache.similarity-ttl-seconds}); khi cache miss thi
     * tinh toan lai nhu hanh vi cu.</p>
     *
     * @param assignmentId The assignment ID to query
     * @return Previously calculated similarity results
     */
    @GetMapping("/results/{assignmentId}")
    public ResponseEntity<SimilarityCalculationResponse> getSimilarityResults(
            @PathVariable @NotBlank(message = "Assignment ID must not be blank") String assignmentId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "0") int size) {

        log.info("Received request to get similarity results for assignment: {}", assignmentId);

        // Cache-first; miss thi tinh toan nhu cu (khong thay doi logic nghiep vu).
        try {
            SimilarityCalculationResponse response = similarityResultQueryService.getResults(assignmentId, page, size);
            return ResponseEntity.ok().cacheControl(READ_CACHE).body(response);

        } catch (Exception e) {
            log.error("Error getting similarity results for assignment {}", assignmentId, e);
            similarityResultQueryService.invalidate(assignmentId);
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
