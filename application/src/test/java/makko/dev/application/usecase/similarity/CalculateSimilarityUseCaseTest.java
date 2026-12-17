package makko.dev.application.usecase.similarity;

import makko.dev.application.dto.response.SimilarityCalculationResponse;
import makko.dev.application.service.similarity.SimilarityCalculationService;
import makko.dev.application.service.similarity.SimilarityCalculationService.SimilarityResult;
import makko.dev.domain.entity.CodeFeatureMetrics;
import makko.dev.domain.entity.CodeSnippet;
import makko.dev.domain.enums.MethodType;
import makko.dev.domain.repository.CodeFeatureMetricsRepository;
import makko.dev.domain.repository.CodeSnippetRepository;
import makko.dev.domain.repository.SimilarityResultRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * Unit tests for CalculateSimilarityUseCase
 */
@ExtendWith(MockitoExtension.class)
class CalculateSimilarityUseCaseTest {

    @Mock
    private CodeSnippetRepository snippetRepository;

    @Mock
    private CodeFeatureMetricsRepository metricsRepository;

    @Mock
    private SimilarityCalculationService similarityService;

    @Mock
    private SimilarityResultRepository similarityResultRepository;

    @InjectMocks
    private CalculateSimilarityUseCase calculateSimilarityUseCase;

    private static final String ASSIGNMENT_ID = "AS_20261019_1430";

    @Test
    @DisplayName("Should return error when no snippets found")
    void execute_NoSnippets_ReturnsErrorResponse() {
        // Given
        when(snippetRepository.findByAssignmentId(ASSIGNMENT_ID)).thenReturn(Collections.emptyList());

        // When
        SimilarityCalculationResponse response = calculateSimilarityUseCase.execute(ASSIGNMENT_ID);

        // Then
        assertThat(response.success()).isFalse();
        assertThat(response.message()).contains("No snippets found");
        assertThat(response.totalComparisons()).isEqualTo(0);
        assertThat(response.pairs()).isEmpty();
    }

    @Test
    @DisplayName("Should calculate similarities for all snippet pairs")
    void execute_MultipleSnippets_CalculatesAllPairs() {
        // Given - 3 snippets = 3 pairs (N*(N-1)/2)
        CodeSnippet snippet1 = createSnippet(1, "Student A");
        CodeSnippet snippet2 = createSnippet(2, "Student B");
        CodeSnippet snippet3 = createSnippet(3, "Student C");

        CodeFeatureMetrics metrics1 = createMetrics(1);
        CodeFeatureMetrics metrics2 = createMetrics(2);
        CodeFeatureMetrics metrics3 = createMetrics(3);

        when(snippetRepository.findByAssignmentId(ASSIGNMENT_ID))
                .thenReturn(List.of(snippet1, snippet2, snippet3));
        when(metricsRepository.findByCodeSnippetId(1)).thenReturn(Optional.of(metrics1));
        when(metricsRepository.findByCodeSnippetId(2)).thenReturn(Optional.of(metrics2));
        when(metricsRepository.findByCodeSnippetId(3)).thenReturn(Optional.of(metrics3));

        SimilarityResult mockResult = createSimilarityResult(1, 2, new BigDecimal("0.75"));
        when(similarityService.calculateSimilarity(any(), any(), any(), any()))
                .thenReturn(mockResult);

        // When
        SimilarityCalculationResponse response = calculateSimilarityUseCase.execute(ASSIGNMENT_ID);

        // Then
        assertThat(response.success()).isTrue();
        assertThat(response.totalComparisons()).isEqualTo(3); // 3 pairs
        assertThat(response.pairs()).hasSize(3);
        verify(similarityService, times(3)).calculateSimilarity(any(), any(), any(), any());
    }

    @Test
    @DisplayName("Should detect plagiarism when similarity >= 60%")
    void execute_HighSimilarity_CountsAsPlagiarism() {
        // Given
        CodeSnippet snippet1 = createSnippet(1, "Student A");
        CodeSnippet snippet2 = createSnippet(2, "Student B");

        CodeFeatureMetrics metrics1 = createMetrics(1);
        CodeFeatureMetrics metrics2 = createMetrics(2);

        when(snippetRepository.findByAssignmentId(ASSIGNMENT_ID))
                .thenReturn(List.of(snippet1, snippet2));
        when(metricsRepository.findByCodeSnippetId(anyInt())).thenReturn(Optional.of(metrics1));

        SimilarityResult highSimilarity = createSimilarityResult(1, 2, new BigDecimal("0.85"));
        when(similarityService.calculateSimilarity(any(), any(), any(), any()))
                .thenReturn(highSimilarity);

        // When
        SimilarityCalculationResponse response = calculateSimilarityUseCase.execute(ASSIGNMENT_ID);

        // Then
        assertThat(response.plagiarismDetected()).isEqualTo(1);
        assertThat(response.pairs().get(0).severity()).isEqualTo("HIGH");
    }

    @Test
    @DisplayName("Should not count low similarity as plagiarism")
    void execute_LowSimilarity_NotCountedAsPlagiarism() {
        // Given
        CodeSnippet snippet1 = createSnippet(1, "Student A");
        CodeSnippet snippet2 = createSnippet(2, "Student B");

        CodeFeatureMetrics metrics1 = createMetrics(1);
        CodeFeatureMetrics metrics2 = createMetrics(2);

        when(snippetRepository.findByAssignmentId(ASSIGNMENT_ID))
                .thenReturn(List.of(snippet1, snippet2));
        when(metricsRepository.findByCodeSnippetId(anyInt())).thenReturn(Optional.of(metrics1));

        SimilarityResult lowSimilarity = createSimilarityResult(1, 2, new BigDecimal("0.30"));
        when(similarityService.calculateSimilarity(any(), any(), any(), any()))
                .thenReturn(lowSimilarity);

        // When
        SimilarityCalculationResponse response = calculateSimilarityUseCase.execute(ASSIGNMENT_ID);

        // Then
        assertThat(response.plagiarismDetected()).isEqualTo(0);
        assertThat(response.pairs().get(0).severity()).isEqualTo("NONE");
    }

    @Test
    @DisplayName("Should handle missing metrics gracefully")
    void execute_MissingMetrics_SkipsPair() {
        // Given
        CodeSnippet snippet1 = createSnippet(1, "Student A");
        CodeSnippet snippet2 = createSnippet(2, "Student B");

        when(snippetRepository.findByAssignmentId(ASSIGNMENT_ID))
                .thenReturn(List.of(snippet1, snippet2));
        when(metricsRepository.findByCodeSnippetId(1)).thenReturn(Optional.empty());
        when(metricsRepository.findByCodeSnippetId(2)).thenReturn(Optional.empty());

        // When
        SimilarityCalculationResponse response = calculateSimilarityUseCase.execute(ASSIGNMENT_ID);

        // Then
        assertThat(response.success()).isTrue();
        assertThat(response.totalComparisons()).isEqualTo(0); // Skipped due to missing metrics
        verify(similarityService, never()).calculateSimilarity(any(), any(), any(), any());
    }

    @Test
    @DisplayName("Should handle exception during comparison gracefully")
    void execute_ExceptionDuringComparison_ContinuesWithOtherPairs() {
        // Given
        CodeSnippet snippet1 = createSnippet(1, "Student A");
        CodeSnippet snippet2 = createSnippet(2, "Student B");
        CodeSnippet snippet3 = createSnippet(3, "Student C");

        CodeFeatureMetrics metrics = createMetrics(1);

        when(snippetRepository.findByAssignmentId(ASSIGNMENT_ID))
                .thenReturn(List.of(snippet1, snippet2, snippet3));
        when(metricsRepository.findByCodeSnippetId(anyInt())).thenReturn(Optional.of(metrics));

        // First pair throws exception, others succeed
        when(similarityService.calculateSimilarity(any(), any(), any(), any()))
                .thenThrow(new RuntimeException("Test exception"))
                .thenReturn(createSimilarityResult(2, 3, new BigDecimal("0.50")));

        // When
        SimilarityCalculationResponse response = calculateSimilarityUseCase.execute(ASSIGNMENT_ID);

        // Then - Should continue despite exception
        assertThat(response.success()).isTrue();
        assertThat(response.totalComparisons()).isGreaterThanOrEqualTo(1);
    }

    @Test
    @DisplayName("Should include student names in response")
    void execute_WithStudentNames_IncludesInResponse() {
        // Given
        CodeSnippet snippet1 = createSnippet(1, "Nguyen Van A");
        CodeSnippet snippet2 = createSnippet(2, "Tran Thi B");

        CodeFeatureMetrics metrics1 = createMetrics(1);
        CodeFeatureMetrics metrics2 = createMetrics(2);

        when(snippetRepository.findByAssignmentId(ASSIGNMENT_ID))
                .thenReturn(List.of(snippet1, snippet2));
        when(metricsRepository.findByCodeSnippetId(anyInt())).thenReturn(Optional.of(metrics1));
        when(similarityService.calculateSimilarity(any(), any(), any(), any()))
                .thenReturn(createSimilarityResult(1, 2, new BigDecimal("0.70")));

        // When
        SimilarityCalculationResponse response = calculateSimilarityUseCase.execute(ASSIGNMENT_ID);

        // Then
        assertThat(response.pairs()).hasSize(1);
        assertThat(response.pairs().get(0).studentName1()).isEqualTo("Nguyen Van A");
        assertThat(response.pairs().get(0).studentName2()).isEqualTo("Tran Thi B");
    }

    @Test
    @DisplayName("Should expose AST-CC similarity stored in a separate AST row")
    void execute_WithAstRow_ReturnsAstSimilarity() {
        // Given
        CodeSnippet snippet1 = createSnippet(1, "Student A");
        CodeSnippet snippet2 = createSnippet(2, "Student B");
        CodeFeatureMetrics metrics1 = createMetrics(1);

        when(snippetRepository.findByAssignmentId(ASSIGNMENT_ID))
                .thenReturn(List.of(snippet1, snippet2));
        when(metricsRepository.findByCodeSnippetId(anyInt())).thenReturn(Optional.of(metrics1));
        when(similarityService.calculateSimilarity(any(), any(), any(), any()))
                .thenReturn(createSimilarityResult(1, 2, new BigDecimal("0.70")));

        makko.dev.domain.entity.SimilarityResult astRow = new makko.dev.domain.entity.SimilarityResult();
        astRow.setSimScore(new BigDecimal("0.42"));
        when(similarityResultRepository.findBySnippetPairAndMethod(1, 2, MethodType.AST))
                .thenReturn(Optional.of(astRow));

        // When
        SimilarityCalculationResponse response = calculateSimilarityUseCase.execute(ASSIGNMENT_ID);

        // Then
        assertThat(response.pairs()).hasSize(1);
        assertThat(response.pairs().get(0).astSimilarity()).isEqualByComparingTo("0.42");
        // Diem tong hop khong bi thay doi boi AST-CC.
        assertThat(response.pairs().get(0).overallSimilarity()).isEqualByComparingTo("0.70");
    }

    // Helper methods
    private CodeSnippet createSnippet(Integer id, String studentName) {
        CodeSnippet snippet = new CodeSnippet();
        snippet.setCodeId(id);
        snippet.setStudentName(studentName);
        snippet.setNormalizedContent("int x = 10;");
        return snippet;
    }

    private CodeFeatureMetrics createMetrics(Integer snippetId) {
        CodeFeatureMetrics metrics = new CodeFeatureMetrics();
        metrics.setLineCount(10);
        metrics.setFunctionCountFeat(2);
        metrics.setLoopCountFeat(1);
        metrics.setConditionalCount(1);
        metrics.setCyclomaticComplexityFeat(3);
        metrics.setUniqueIdentifierCount(5);
        return metrics;
    }

    private SimilarityResult createSimilarityResult(Integer id1, Integer id2, BigDecimal similarity) {
        return new SimilarityResult(
                id1,
                id2,
                similarity,
                similarity,
                similarity,
                similarity,
                similarity.doubleValue() >= 0.90 ? "CRITICAL" :
                        similarity.doubleValue() >= 0.75 ? "HIGH" :
                                similarity.doubleValue() >= 0.60 ? "MEDIUM" :
                                        similarity.doubleValue() >= 0.40 ? "LOW" : "NONE",
                5,
                10,
                10
        );
    }
}
