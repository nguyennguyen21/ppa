package makko.dev.application.service.snippet;

import makko.dev.application.service.similarity.SimilarityCalculationService;
import makko.dev.domain.entity.CodeFeatureMetrics;
import makko.dev.domain.entity.CodeSnippet;
import makko.dev.domain.enums.MethodType;
import makko.dev.domain.enums.SnippetStatus;
import makko.dev.domain.repository.CodeFeatureMetricsRepository;
import makko.dev.domain.repository.CodeSnippetRepository;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Bao dam nguong luu {@code thresholdPassed} dung chung key cau hinh
 * {@code similarity.plagiarism-threshold} (mac dinh 0.60), khong con hard-code
 * 0.70 nhu ban cu.
 */
class SnippetSimilarityAnalysisServiceTest {

    private final CodeSnippetRepository snippetRepo = mock(CodeSnippetRepository.class);
    private final CodeFeatureMetricsRepository metricsRepo = mock(CodeFeatureMetricsRepository.class);
    private final SimilarityCalculationService similarityService = mock(SimilarityCalculationService.class);

    private final SnippetSimilarityAnalysisService service =
            new SnippetSimilarityAnalysisService(snippetRepo, metricsRepo, similarityService);

    @Test
    void usesConfiguredPlagiarismThresholdWhenSavingPair() {
        CodeSnippet current = snippet(1, "assignment-1");
        CodeSnippet other = snippet(2, "assignment-1");
        CodeFeatureMetrics currentMetrics = metrics(1);
        CodeFeatureMetrics otherMetrics = metrics(2);

        when(metricsRepo.findAllByCodeSnippetIdIn(List.of(2)))
                .thenReturn(List.of(otherMetrics));

        service.compareWithOtherSnippetsInAssignment(
                current, currentMetrics, List.of(current, other));

        verify(similarityService).calculateAndSave(
                eq(current), eq(currentMetrics), eq(other), eq(otherMetrics),
                eq(MethodType.COMPOSITE), eq(new BigDecimal("0.60")));
    }

    private static CodeSnippet snippet(int codeId, String assignmentId) {
        CodeSnippet snippet = new CodeSnippet();
        snippet.setCodeId(codeId);
        snippet.setAssignmentId(assignmentId);
        snippet.setStatus(SnippetStatus.processed);
        return snippet;
    }

    private static CodeFeatureMetrics metrics(int codeId) {
        CodeFeatureMetrics metrics = new CodeFeatureMetrics();
        metrics.setCodeSnippet(snippet(codeId, "assignment-1"));
        return metrics;
    }
}
