package makko.dev.application.service.snippet;

import makko.dev.application.service.snippet.analysis.SnippetMetricsQueryService;
import makko.dev.domain.entity.CodeSnippet;
import makko.dev.domain.enums.SnippetStatus;
import makko.dev.domain.repository.CodeSnippetRepository;
import makko.dev.domain.repository.ProcessingQueueRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Kiem tra lease cua snippet duoc quyet dinh boi DB ({@code processing_queue})
 * thay vi bo nho: bo qua snippet dang bi giu, chi nhan snippet thang claim.
 */
class SnippetPendingQueryServiceTest {

    private CodeSnippetRepository snippetRepo;
    private TransactionTemplate transactionTemplate;
    private SnippetMetricsQueryService metricsQueryService;
    private ProcessingQueueRepository queueRepository;
    private SnippetPendingQueryService service;

    @BeforeEach
    void setUp() {
        snippetRepo = mock(CodeSnippetRepository.class);
        transactionTemplate = mock(TransactionTemplate.class);
        metricsQueryService = mock(SnippetMetricsQueryService.class);
        queueRepository = mock(ProcessingQueueRepository.class);
        service = new SnippetPendingQueryService(
                snippetRepo, transactionTemplate, metricsQueryService, queueRepository);
    }

    @Test
    @DisplayName("bo qua snippet dang giu lease va snippet thua claim")
    void nextPendingBatch_skipsLeasedAndLosingClaims() {
        CodeSnippet leased = snippet(1, "A");
        CodeSnippet losing = snippet(2, "A");
        CodeSnippet winning = snippet(3, "B");
        when(metricsQueryService.findByStatusInTransaction(SnippetStatus.pending))
                .thenReturn(List.of(leased, losing, winning));
        when(queueRepository.findProcessingCodeIds(any(LocalDateTime.class)))
                .thenReturn(List.of(1));
        when(queueRepository.claimForProcessing(eq(2), anyString(), any(), any()))
                .thenReturn(false);
        when(queueRepository.claimForProcessing(eq(3), anyString(), any(), any()))
                .thenReturn(true);

        List<CodeSnippet> batch = service.nextPendingBatch();

        assertThat(batch).extracting(CodeSnippet::getCodeId).containsExactly(3);
    }

    @Test
    @DisplayName("ton trong pendingBatchSize mac dinh 20")
    void nextPendingBatch_respectsBatchSize() {
        List<CodeSnippet> all = new ArrayList<>();
        for (int id = 1; id <= 25; id++) {
            all.add(snippet(id, "A"));
        }
        when(metricsQueryService.findByStatusInTransaction(SnippetStatus.pending))
                .thenReturn(all);
        when(queueRepository.findProcessingCodeIds(any(LocalDateTime.class)))
                .thenReturn(List.of());
        when(queueRepository.claimForProcessing(any(), anyString(), any(), any()))
                .thenReturn(true);

        List<CodeSnippet> batch = service.nextPendingBatch();

        assertThat(batch).hasSize(20);
    }

    @Test
    @DisplayName("khong con snippet nao khi tat ca dang bi giu lease")
    void nextPendingBatch_allLeased_returnsEmpty() {
        CodeSnippet first = snippet(1, "A");
        CodeSnippet second = snippet(2, "B");
        when(metricsQueryService.findByStatusInTransaction(SnippetStatus.pending))
                .thenReturn(List.of(first, second));
        when(queueRepository.findProcessingCodeIds(any(LocalDateTime.class)))
                .thenReturn(List.of(1, 2));

        assertThat(service.nextPendingBatch()).isEmpty();
    }

    @Test
    @DisplayName("release nha lease trong DB")
    void release_delegatesToQueueRepository() {
        service.release(42);

        verify(queueRepository).releaseProcessingClaim(42);
    }

    private static CodeSnippet snippet(int codeId, String assignmentId) {
        CodeSnippet snippet = new CodeSnippet();
        snippet.setCodeId(codeId);
        snippet.setAssignmentId(assignmentId);
        snippet.setStatus(SnippetStatus.pending);
        return snippet;
    }
}
