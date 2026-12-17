package makko.dev.application.usecase.similarity;

import makko.dev.application.dto.response.SimilarityCalculationResponse;
import makko.dev.application.dto.response.SimilarityCalculationResponse.SimilarityPair;
import makko.dev.application.service.similarity.SimilarityCalculationService;
import makko.dev.application.service.similarity.SimilarityCalculationService.SimilarityResult;
import makko.dev.domain.entity.CodeFeatureMetrics;
import makko.dev.domain.entity.CodeSnippet;
import makko.dev.domain.enums.MethodType;
import makko.dev.domain.repository.CodeFeatureMetricsRepository;
import makko.dev.domain.repository.CodeSnippetRepository;
import makko.dev.domain.repository.SimilarityResultRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Use case to orchestrate similarity calculation between code snippets.
 * Compares all pairs of snippets within the same assignment.
 */
@Service
public class CalculateSimilarityUseCase {

    private static final Logger log = LoggerFactory.getLogger(CalculateSimilarityUseCase.class);

    private final CodeSnippetRepository snippetRepository;
    private final CodeFeatureMetricsRepository metricsRepository;
    private final SimilarityCalculationService similarityService;
    private final SimilarityResultRepository similarityResultRepository;

    /** Nguong coi la "co dau hieu sao chep" (mac dinh 0.60), lay tu cau hinh. */
    @org.springframework.beans.factory.annotation.Value("${similarity.plagiarism-threshold:0.60}")
    private double plagiarismThreshold = 0.60;

    public CalculateSimilarityUseCase(CodeSnippetRepository snippetRepository,
                                      CodeFeatureMetricsRepository metricsRepository,
                                      SimilarityCalculationService similarityService,
                                      SimilarityResultRepository similarityResultRepository) {
        this.snippetRepository = snippetRepository;
        this.metricsRepository = metricsRepository;
        this.similarityService = similarityService;
        this.similarityResultRepository = similarityResultRepository;
    }

    /**
     * Calculate similarity for all snippet pairs in an assignment
     *
     * @param assignmentId The assignment ID to process
     * @return Calculation results with all pairwise comparisons
     */
    @Transactional(readOnly = true)
    public SimilarityCalculationResponse execute(String assignmentId) {
        log.info("Starting similarity calculation for assignment: {}", assignmentId);

        long startTime = System.currentTimeMillis();

        // 1. Load all processed snippets for this assignment
        List<CodeSnippet> snippets = snippetRepository.findByAssignmentId(assignmentId);

        if (snippets.isEmpty()) {
            log.warn("No snippets found for assignment: {}", assignmentId);
            return new SimilarityCalculationResponse(
                    false,
                    "No snippets found for this assignment",
                    assignmentId,
                    0,
                    0,
                    List.of(),
                    LocalDateTime.now()
            );
        }

        log.info("Found {} snippets for assignment {}", snippets.size(), assignmentId);

        // 2. Compare all pairs (N*(N-1)/2 comparisons)
        List<SimilarityPair> allPairs = new ArrayList<>();
        int plagiarismCount = 0;
        int totalComparisons = 0;

        for (int i = 0; i < snippets.size(); i++) {
            for (int j = i + 1; j < snippets.size(); j++) {
                CodeSnippet snippet1 = snippets.get(i);
                CodeSnippet snippet2 = snippets.get(j);

                try {
                    SimilarityPair pair = compareSnippets(snippet1, snippet2);
                    if (pair != null) {
                        allPairs.add(pair);
                        totalComparisons++;

                        // Count as plagiarism only when overall score >= configured
                        // threshold AND the winnowing/matching-segment gate passed
                        // (severity == NONE means the gate failed).
                        boolean gatePassed = pair.severity() == null
                                || !"NONE".equalsIgnoreCase(pair.severity());
                        if (pair.overallSimilarity().doubleValue() >= plagiarismThreshold
                                && gatePassed) {
                            plagiarismCount++;
                        }
                    }
                } catch (Exception e) {
                    log.error("Error comparing snippet {} and {}: {}",
                            snippet1.getCodeId(), snippet2.getCodeId(), e.getMessage(), e);
                }
            }
        }

        long endTime = System.currentTimeMillis();
        log.info("Similarity calculation completed. Total: {}, Plagiarism: {}, Time: {} ms",
                totalComparisons, plagiarismCount, (endTime - startTime));

        return new SimilarityCalculationResponse(
                true,
                String.format("Calculated %d comparisons, detected %d potential plagiarism cases",
                        totalComparisons, plagiarismCount),
                assignmentId,
                totalComparisons,
                plagiarismCount,
                allPairs,
                LocalDateTime.now()
        );
    }

    /**
     * Compare two individual snippets
     */
    private SimilarityPair compareSnippets(CodeSnippet snippet1, CodeSnippet snippet2) {
        // Load metrics for both snippets
        CodeFeatureMetrics metrics1 = metricsRepository.findByCodeSnippetId(snippet1.getCodeId())
                .orElse(null);
        CodeFeatureMetrics metrics2 = metricsRepository.findByCodeSnippetId(snippet2.getCodeId())
                .orElse(null);

        if (metrics1 == null || metrics2 == null) {
            log.warn("Metrics not found for snippet {} or {}", snippet1.getCodeId(), snippet2.getCodeId());
            return null;
        }

        // Calculate similarity using the service
        SimilarityResult result = similarityService.calculateSimilarity(
                snippet1, metrics1, snippet2, metrics2);

        // AST-CC duoc job AST luu rieng theo MethodType.AST; doc de tra kem trong
        // cung DTO (khong thay doi diem tong hop).
        Integer id1 = snippet1.getCodeId();
        Integer id2 = snippet2.getCodeId();
        java.math.BigDecimal astSimilarity = null;
        if (similarityResultRepository != null && id1 != null && id2 != null) {
            int minId = Math.min(id1, id2);
            int maxId = Math.max(id1, id2);
            astSimilarity = similarityResultRepository
                    .findBySnippetPairAndMethod(minId, maxId, MethodType.AST)
                    .map(makko.dev.domain.entity.SimilarityResult::getSimScore)
                    .orElse(null);
        }

        return new SimilarityPair(
                result.snippetId1(),
                result.snippetId2(),
                snippet1.getStudentName(),
                snippet2.getStudentName(),
                result.overallSimilarity(),
                result.winnowingSimilarity(),
                result.tfidfSimilarity(),
                result.structuralSimilarity(),
                result.severity(),
                result.matchingSegmentsCount(),
                astSimilarity
        );
    }
}
