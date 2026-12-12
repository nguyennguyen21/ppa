package makko.dev.application.service.similarity;

import makko.dev.domain.entity.CodeFeatureMetrics;
import makko.dev.domain.entity.CodeSnippet;
import makko.dev.domain.entity.KgramIndex;
import makko.dev.domain.enums.MethodType;
import makko.dev.domain.repository.KgramIndexRepository;
import makko.dev.domain.repository.SimilarityResultRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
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
 * Unit tests for SimilarityCalculationService
 */
@ExtendWith(MockitoExtension.class)
class SimilarityCalculationServiceTest {

    @Mock
    private WinnowingService winnowingService;

    @Mock
    private KgramIndexRepository kgramIndexRepository;

    @Mock
    private SimilarityResultRepository similarityResultRepository;

    @InjectMocks
    private SimilarityCalculationService similarityCalculationService;

    private CodeSnippet snippet1;
    private CodeSnippet snippet2;
    private CodeFeatureMetrics metrics1;
    private CodeFeatureMetrics metrics2;

    @BeforeEach
    void setUp() {
        snippet1 = createSnippet(1, "public void method1() { int x = 10; }");
        snippet2 = createSnippet(2, "public void method2() { int y = 20; }");

        metrics1 = createMetrics(10, 5, 2, 1, 3, 8);
        metrics2 = createMetrics(12, 6, 3, 2, 4, 10);
    }

    @Test
    @DisplayName("Should calculate similarity with all components")
    void calculateSimilarity_ValidInput_ReturnsResult() {
        // Given
        List<KgramIndex> kgramIndices1 = List.of(createKgramIndex("abc123", "1,2,3"));
        List<KgramIndex> kgramIndices2 = List.of(createKgramIndex("def456", "4,5,6"));

        when(kgramIndexRepository.findByCodeSnippetId(1)).thenReturn(kgramIndices1);
        when(kgramIndexRepository.findByCodeSnippetId(2)).thenReturn(kgramIndices2);
        when(winnowingService.calculateSimilarity(anyList(), anyList()))
                .thenReturn(new BigDecimal("0.80"));
        when(winnowingService.findMatchingSegments(anyList(), anyList()))
                .thenReturn(Collections.emptyList());

        // When
        SimilarityCalculationService.SimilarityResult result =
                similarityCalculationService.calculateSimilarity(snippet1, metrics1, snippet2, metrics2);

        // Then
        assertThat(result).isNotNull();
        assertThat(result.snippetId1()).isEqualTo(1);
        assertThat(result.snippetId2()).isEqualTo(2);
        assertThat(result.overallSimilarity()).isNotNull();
        assertThat(result.winnowingSimilarity()).isEqualByComparingTo(new BigDecimal("0.80"));
        assertThat(result.severity()).isNotNull();
    }

    @Test
    @DisplayName("Should handle null metrics gracefully")
    void calculateSimilarity_NullMetrics_HandlesGracefully() {
        // Given
        when(kgramIndexRepository.findByCodeSnippetId(anyInt())).thenReturn(Collections.emptyList());
        when(winnowingService.calculateSimilarity(anyList(), anyList()))
                .thenReturn(BigDecimal.ZERO);
        when(winnowingService.findMatchingSegments(anyList(), anyList()))
                .thenReturn(Collections.emptyList());

        // When
        SimilarityCalculationService.SimilarityResult result =
                similarityCalculationService.calculateSimilarity(snippet1, null, snippet2, null);

        // Then
        assertThat(result).isNotNull();
        assertThat(result.structuralSimilarity()).isEqualByComparingTo(BigDecimal.ZERO);
    }

    @Test
    @DisplayName("Should calculate TF-IDF similarity correctly")
    void calculateSimilarity_WithTfIdf_CalculatesCorrectly() {
        // Given - Similar code
        snippet1.setNormalizedContent("int x = 10; int y = 20; int z = x + y;");
        snippet2.setNormalizedContent("int a = 10; int b = 20; int c = a + b;");

        when(kgramIndexRepository.findByCodeSnippetId(anyInt())).thenReturn(Collections.emptyList());
        when(winnowingService.calculateSimilarity(anyList(), anyList()))
                .thenReturn(BigDecimal.ZERO);
        when(winnowingService.findMatchingSegments(anyList(), anyList()))
                .thenReturn(Collections.emptyList());

        // When
        SimilarityCalculationService.SimilarityResult result =
                similarityCalculationService.calculateSimilarity(snippet1, metrics1, snippet2, metrics2);

        // Then
        assertThat(result.tfidfSimilarity()).isNotNull();
        assertThat(result.tfidfSimilarity()).isGreaterThanOrEqualTo(BigDecimal.ZERO);
        assertThat(result.tfidfSimilarity()).isLessThanOrEqualTo(BigDecimal.ONE);
    }

    @Test
    @DisplayName("Should treat null normalized content as empty TF-IDF input")
    void calculateSimilarity_NullNormalizedContent_DoesNotThrow() {
        snippet1.setNormalizedContent(null);
        snippet2.setNormalizedContent("int value = 10;");

        when(kgramIndexRepository.findByCodeSnippetId(anyInt())).thenReturn(Collections.emptyList());
        when(winnowingService.calculateSimilarity(anyList(), anyList()))
                .thenReturn(BigDecimal.ZERO);
        when(winnowingService.findMatchingSegments(anyList(), anyList()))
                .thenReturn(Collections.emptyList());

        SimilarityCalculationService.SimilarityResult result =
                similarityCalculationService.calculateSimilarity(snippet1, metrics1, snippet2, metrics2);

        assertThat(result.tfidfSimilarity()).isEqualByComparingTo(BigDecimal.ZERO);
    }

    @Test
    @DisplayName("Should calculate structural similarity correctly")
    void calculateSimilarity_WithStructural_CalculatesCorrectly() {
        // Given - Similar metrics
        when(kgramIndexRepository.findByCodeSnippetId(anyInt())).thenReturn(Collections.emptyList());
        when(winnowingService.calculateSimilarity(anyList(), anyList()))
                .thenReturn(BigDecimal.ZERO);
        when(winnowingService.findMatchingSegments(anyList(), anyList()))
                .thenReturn(Collections.emptyList());

        // When
        SimilarityCalculationService.SimilarityResult result =
                similarityCalculationService.calculateSimilarity(snippet1, metrics1, snippet2, metrics2);

        // Then
        assertThat(result.structuralSimilarity()).isNotNull();
        assertThat(result.structuralSimilarity()).isGreaterThanOrEqualTo(BigDecimal.ZERO);
        assertThat(result.structuralSimilarity()).isLessThanOrEqualTo(BigDecimal.ONE);
    }

    @Test
    @DisplayName("Should determine severity correctly for high similarity")
    void calculateSimilarity_HighSimilarity_ReturnsCriticalSeverity() {
        // Given - Identical code and identical metrics
        String identicalCode = """
            public void calculate(int x) {
                int firstValue = 10;
                int secondValue = 20;
                int thirdValue = firstValue + secondValue;
                int fourthValue = thirdValue * 2;
                return;
            }
            """;

        snippet1.setNormalizedContent(identicalCode);
        snippet2.setNormalizedContent(identicalCode);

        metrics1 = createMetrics(10, 5, 2, 1, 3, 8);
        metrics2 = createMetrics(10, 5, 2, 1, 3, 8);

        when(kgramIndexRepository.findByCodeSnippetId(anyInt()))
                .thenReturn(Collections.emptyList());

        when(winnowingService.calculateSimilarity(anyList(), anyList()))
                .thenReturn(new BigDecimal("0.95"));

        when(winnowingService.findMatchingSegments(anyList(), anyList()))
                .thenReturn(Collections.emptyList());

        // When
        SimilarityCalculationService.SimilarityResult result =
                similarityCalculationService.calculateSimilarity(
                        snippet1, metrics1, snippet2, metrics2
                );

        // Then
        assertThat(result).isNotNull();
        assertThat(result.winnowingSimilarity())
                .isEqualByComparingTo(new BigDecimal("0.95"));

        assertThat(result.tfidfSimilarity())
                .isEqualByComparingTo(BigDecimal.ONE);

        assertThat(result.structuralSimilarity())
                .isEqualByComparingTo(BigDecimal.ONE);

        assertThat(result.severity()).isEqualTo("CRITICAL");
    }

    @Test
    @DisplayName("Should determine severity correctly for low similarity")
    void calculateSimilarity_LowSimilarity_ReturnsNoneSeverity() {
        // Given
        when(kgramIndexRepository.findByCodeSnippetId(anyInt())).thenReturn(Collections.emptyList());
        when(winnowingService.calculateSimilarity(anyList(), anyList()))
                .thenReturn(new BigDecimal("0.20"));
        when(winnowingService.findMatchingSegments(anyList(), anyList()))
                .thenReturn(Collections.emptyList());

        // When
        SimilarityCalculationService.SimilarityResult result =
                similarityCalculationService.calculateSimilarity(snippet1, metrics1, snippet2, metrics2);

        // Then
        assertThat(result.severity()).isEqualTo("NONE");
    }

    @Test
    @DisplayName("Should convert KgramIndex to Fingerprints correctly")
    void calculateSimilarity_WithKgramIndices_ConvertsCorrectly() {
        // Given
        KgramIndex kgram1 = createKgramIndex("abc123", "1,2,3");
        KgramIndex kgram2 = createKgramIndex("def456", "4,5");

        when(kgramIndexRepository.findByCodeSnippetId(1)).thenReturn(List.of(kgram1));
        when(kgramIndexRepository.findByCodeSnippetId(2)).thenReturn(List.of(kgram2));
        when(winnowingService.calculateSimilarity(anyList(), anyList()))
                .thenReturn(BigDecimal.ZERO);
        when(winnowingService.findMatchingSegments(anyList(), anyList()))
                .thenReturn(Collections.emptyList());

        // When
        SimilarityCalculationService.SimilarityResult result =
                similarityCalculationService.calculateSimilarity(snippet1, metrics1, snippet2, metrics2);

        // Then
        assertThat(result.fingerprintCount1()).isEqualTo(3); // "1,2,3" -> 3 fingerprints
        assertThat(result.fingerprintCount2()).isEqualTo(2); // "4,5" -> 2 fingerprints
    }

    @Test
    @DisplayName("Should handle invalid kgram hash gracefully")
    void calculateSimilarity_InvalidKgramHash_SkipsInvalid() {
        // Given
        KgramIndex kgram1 = createKgramIndex("invalid_hex", "1,2"); // Invalid hex
        KgramIndex kgram2 = createKgramIndex("abc123", "3,4");

        when(kgramIndexRepository.findByCodeSnippetId(1)).thenReturn(List.of(kgram1));
        when(kgramIndexRepository.findByCodeSnippetId(2)).thenReturn(List.of(kgram2));
        when(winnowingService.calculateSimilarity(anyList(), anyList()))
                .thenReturn(BigDecimal.ZERO);
        when(winnowingService.findMatchingSegments(anyList(), anyList()))
                .thenReturn(Collections.emptyList());

        // When
        SimilarityCalculationService.SimilarityResult result =
                similarityCalculationService.calculateSimilarity(snippet1, metrics1, snippet2, metrics2);

        // Then - Should not throw exception
        assertThat(result).isNotNull();
    }

    @Test
    @DisplayName("calculateAndSave chuan hoa thu tu cap de reprocess khong tao ban ghi nguoc")
    void calculateAndSave_CanonicalisesPairOrder() {
        when(kgramIndexRepository.findByCodeSnippetId(anyInt())).thenReturn(Collections.emptyList());
        when(winnowingService.calculateSimilarity(anyList(), anyList())).thenReturn(BigDecimal.ZERO);
        when(winnowingService.findMatchingSegments(anyList(), anyList())).thenReturn(Collections.emptyList());
        when(similarityResultRepository.findBySnippetPairAndMethod(1, 2, MethodType.COMPOSITE))
                .thenReturn(Optional.empty());
        when(similarityResultRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        // Truyen cap theo thu tu nguoc (2, 1) giong khi reprocess snippet 2.
        similarityCalculationService.calculateAndSave(
                snippet2, metrics2, snippet1, metrics1,
                MethodType.COMPOSITE, new BigDecimal("0.60"));

        // Phai tra cuu/dung dung cap (1, 2) da chuan hoa, khong phai (2, 1).
        verify(similarityResultRepository)
                .findBySnippetPairAndMethod(1, 2, MethodType.COMPOSITE);
        ArgumentCaptor<makko.dev.domain.entity.SimilarityResult> captor =
                ArgumentCaptor.forClass(makko.dev.domain.entity.SimilarityResult.class);
        verify(similarityResultRepository).save(captor.capture());
        assertThat(captor.getValue().getFirstSnippet().getCodeId()).isEqualTo(1);
        assertThat(captor.getValue().getSecondSnippet().getCodeId()).isEqualTo(2);
    }

    // Helper methods
    private CodeSnippet createSnippet(Integer id, String content) {
        CodeSnippet snippet = new CodeSnippet();
        snippet.setCodeId(id);
        snippet.setNormalizedContent(content);
        return snippet;
    }
    @Test
    @DisplayName("Should determine severity correctly for critical similarity")
    void calculateSimilarity_CriticalSimilarity_ReturnsCriticalSeverity() {
        // Given - Sử dụng nội dung giống hệt nhau để đảm bảo tất cả các chỉ số (TF-IDF, Structural) đều cao
        String content = "public void method1() { int x = 10; int y = 20; int z = x + y; System.out.println(z); }";
        snippet1.setNormalizedContent(content);
        snippet2.setNormalizedContent(content);

        when(kgramIndexRepository.findByCodeSnippetId(anyInt())).thenReturn(Collections.emptyList());
        when(winnowingService.calculateSimilarity(anyList(), anyList()))
                .thenReturn(new BigDecimal("1.0")); // Mock điểm tối đa
        when(winnowingService.findMatchingSegments(anyList(), anyList()))
                .thenReturn(Collections.emptyList());

        // When
        SimilarityCalculationService.SimilarityResult result =
                similarityCalculationService.calculateSimilarity(snippet1, metrics1, snippet2, metrics2);

        // Then
        assertThat(result.severity()).isEqualTo("CRITICAL");
    }
    private CodeFeatureMetrics createMetrics(int lineCount, int functionCount, int loopCount,
                                             int conditionalCount, int complexity, int uniqueIds) {
        CodeFeatureMetrics metrics = new CodeFeatureMetrics();
        metrics.setLineCount(lineCount);
        metrics.setFunctionCountFeat(functionCount);
        metrics.setLoopCountFeat(loopCount);
        metrics.setConditionalCount(conditionalCount);
        metrics.setCyclomaticComplexityFeat(complexity);
        metrics.setUniqueIdentifierCount(uniqueIds);
        return metrics;
    }

    private KgramIndex createKgramIndex(String hash, String positions) {
        KgramIndex kgram = new KgramIndex();
        kgram.setKgramHash(hash);
        kgram.setPositions(positions);
        return kgram;
    }
}
