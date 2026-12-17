package makko.dev.application.dto.response;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Response DTO for similarity calculation results
 */
public record SimilarityCalculationResponse(
        boolean success,
        String message,
        String assignmentId,
        int totalComparisons,
        int plagiarismDetected,
        List<SimilarityPair> pairs,
        LocalDateTime executedAt
) {
    public record SimilarityPair(
            Integer snippetId1,
            Integer snippetId2,
            String studentName1,
            String studentName2,
            BigDecimal overallSimilarity,
            BigDecimal winnowingSimilarity,
            BigDecimal tfidfSimilarity,
            BigDecimal structuralSimilarity,
            String severity,
            int matchingSegmentsCount,
            BigDecimal astSimilarity
    ) {}
}