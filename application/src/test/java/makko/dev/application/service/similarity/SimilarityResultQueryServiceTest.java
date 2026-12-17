package makko.dev.application.service.similarity;

import makko.dev.application.dto.response.SimilarityCalculationResponse;
import makko.dev.application.dto.response.SnippetProgressResponse;
import makko.dev.application.service.cache.TtlCache;
import makko.dev.application.service.snippet.SnippetProgressService;
import makko.dev.application.usecase.similarity.CalculateSimilarityUseCase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Kiem tra endpoint GET ket qua tuong dong doc tu du lieu da luu thay vi tinh
 * lai O(n^2), va chi tinh lai khi du lieu cu chua co cap nao.
 */
class SimilarityResultQueryServiceTest {

    private static final String ASSIGNMENT = "ASSIGNMENT_TEST";

    private CalculateSimilarityUseCase calculateSimilarityUseCase;
    private SnippetProgressService snippetProgressService;
    private SimilarityResultQueryService service;

    @BeforeEach
    void setUp() {
        calculateSimilarityUseCase = mock(CalculateSimilarityUseCase.class);
        snippetProgressService = mock(SnippetProgressService.class);
        service = new SimilarityResultQueryService(
                calculateSimilarityUseCase, snippetProgressService, new TtlCache(), 15);
    }

    @Test
    void returnsStoredPairsWithoutRecomputing() {
        SnippetProgressResponse progress = progress(2, 0, 1);
        SimilarityCalculationResponse expected = response(1);

        when(snippetProgressService.snapshot(ASSIGNMENT, true)).thenReturn(progress);
        when(snippetProgressService.toComparisonResponse(progress)).thenReturn(expected);

        SimilarityCalculationResponse actual = service.getResults(ASSIGNMENT);

        assertThat(actual).isSameAs(expected);
        verify(calculateSimilarityUseCase, never()).execute(anyString());
    }

    @Test
    void recomputesLegacyAssignmentWithoutStoredPairs() {
        SnippetProgressResponse progress = progress(2, 0, 0);
        SimilarityCalculationResponse legacy = response(3);

        when(snippetProgressService.snapshot(ASSIGNMENT, true)).thenReturn(progress);
        when(calculateSimilarityUseCase.execute(ASSIGNMENT)).thenReturn(legacy);

        SimilarityCalculationResponse actual = service.getResults(ASSIGNMENT);

        assertThat(actual).isSameAs(legacy);
        verify(calculateSimilarityUseCase).execute(ASSIGNMENT);
    }

    @Test
    void doesNotRecomputeWhileSnippetsAreStillPending() {
        SnippetProgressResponse progress = progress(2, 1, 0);
        SimilarityCalculationResponse expected = response(0);

        when(snippetProgressService.snapshot(ASSIGNMENT, true)).thenReturn(progress);
        when(snippetProgressService.toComparisonResponse(progress)).thenReturn(expected);

        SimilarityCalculationResponse actual = service.getResults(ASSIGNMENT);

        assertThat(actual).isSameAs(expected);
        verify(calculateSimilarityUseCase, never()).execute(anyString());
    }

    private static SnippetProgressResponse progress(int total, int pending, int pairCount) {
        List<SimilarityCalculationResponse.SimilarityPair> pairs = pairCount == 0
                ? List.of()
                : List.of(pair());
        return new SnippetProgressResponse(
                ASSIGNMENT, total, total - pending, 0, pending, pending == 0,
                List.of(), pairs, LocalDateTime.now());
    }

    private static SimilarityCalculationResponse response(int pairCount) {
        return new SimilarityCalculationResponse(
                true, "ok", ASSIGNMENT, pairCount, 0,
                pairCount == 0 ? List.of() : List.of(pair()), LocalDateTime.now());
    }

    private static SimilarityCalculationResponse.SimilarityPair pair() {
        return new SimilarityCalculationResponse.SimilarityPair(
                1, 2, "An", "Binh",
                new BigDecimal("0.7500"), new BigDecimal("0.70"),
                new BigDecimal("0.60"), new BigDecimal("0.80"),
                "HIGH", 4,
                new BigDecimal("0.55"));
    }
}
