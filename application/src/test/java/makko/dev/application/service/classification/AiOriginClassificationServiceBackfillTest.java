package makko.dev.application.service.classification;

import makko.dev.application.service.ml.model.WekaClassificationService;
import makko.dev.application.service.snippet.analysis.FeatureEngineeringService;
import makko.dev.domain.enums.SnippetStatus;
import makko.dev.domain.repository.CodeFeatureMetricsRepository;
import makko.dev.domain.repository.CodeOriginClassificationRepository;
import makko.dev.domain.repository.CodeSnippetRepository;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.PlatformTransactionManager;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Backfill phai dem ca lan thu (ke ca snippet thieu metrics) vao gioi han batch,
 * neu khong no quet toan bang moi 5 phut va khong bao gio dung.
 */
class AiOriginClassificationServiceBackfillTest {

    @Test
    void batchLimitCountsAttemptsNotOnlySuccesses() {
        WekaClassificationService ml = mock(WekaClassificationService.class);
        FeatureEngineeringService featureEngineering = mock(FeatureEngineeringService.class);
        CodeOriginClassificationRepository originRepo = mock(CodeOriginClassificationRepository.class);
        CodeFeatureMetricsRepository metricsRepo = mock(CodeFeatureMetricsRepository.class);
        CodeSnippetRepository snippetRepo = mock(CodeSnippetRepository.class);
        PlatformTransactionManager tx = mock(PlatformTransactionManager.class);

        when(ml.isTrained()).thenReturn(true);
        when(ml.getModelVersion()).thenReturn("2026-01-01T00:00:00");
        when(snippetRepo.findIdsWithoutOriginClassification(SnippetStatus.processed))
                .thenReturn(List.of(1, 2, 3));
        when(metricsRepo.findByCodeSnippetId(any())).thenReturn(java.util.Optional.empty());

        AiOriginClassificationService service = new AiOriginClassificationService(
                ml, featureEngineering, originRepo, metricsRepo, snippetRepo, tx, true, 1);

        service.runBackfillOnce();

        // Chi mot lan thu duoc thuc hien du ca ba snippet deu thieu metrics.
        verify(metricsRepo, times(1)).findByCodeSnippetId(any());
        verify(originRepo, never()).save(any());
    }
}
