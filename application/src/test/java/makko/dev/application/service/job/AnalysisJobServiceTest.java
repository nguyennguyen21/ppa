package makko.dev.application.service.job;

import makko.dev.application.dto.request.AnalysisJobRequest;
import makko.dev.application.dto.response.AnalysisJobResponse;
import makko.dev.application.dto.response.SimilarityCalculationResponse;
import makko.dev.application.service.similarity.SimilarityResultQueryService;
import makko.dev.application.usecase.similarity.CalculateSimilarityUseCase;
import makko.dev.application.usecase.detection.DetectAstPlagiarismUseCase;
import makko.dev.application.usecase.detection.DetectTokenClonesUseCase;
import makko.dev.domain.entity.AnalysisJob;
import makko.dev.domain.enums.AnalysisJobStatus;
import makko.dev.domain.enums.AnalysisJobType;
import makko.dev.domain.repository.AnalysisJobRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Unit tests cho {@link AnalysisJobService}: tiep nhan, nhat job, chay,
 * thu lai, requeue va serialize ket qua.
 *
 * <p>Du lieu test dung assignment {@code DE_02} / {@code DE_03} cua 10 bai
 * C++ trong TH4 (5 bai moi de). Ket qua tuong dong duoc mo phong tu cap
 * snippet cua hai bai cung de.</p>
 */
class AnalysisJobServiceTest {

    private static final String DE02 = "DE_02";
    private static final String DE03 = "DE_03";

    private AnalysisJobRepository repository;
    private CalculateSimilarityUseCase calculateSimilarityUseCase;
    private DetectTokenClonesUseCase detectTokenClonesUseCase;
    private DetectAstPlagiarismUseCase detectAstPlagiarismUseCase;
    private SimilarityResultQueryService similarityResultQueryService;
    private AnalysisJobEventPublisher eventPublisher;
    private AnalysisJobService service;

    private Map<String, AnalysisJob> store;
    private AtomicInteger sequence;

    @BeforeEach
    void setUp() {
        repository = mock(AnalysisJobRepository.class);
        calculateSimilarityUseCase = mock(CalculateSimilarityUseCase.class);
        detectTokenClonesUseCase = mock(DetectTokenClonesUseCase.class);
        detectAstPlagiarismUseCase = mock(DetectAstPlagiarismUseCase.class);
        similarityResultQueryService = mock(SimilarityResultQueryService.class);
        eventPublisher = mock(AnalysisJobEventPublisher.class);
        service = new AnalysisJobService(
                repository,
                calculateSimilarityUseCase,
                detectTokenClonesUseCase,
                detectAstPlagiarismUseCase,
                similarityResultQueryService,
                eventPublisher,
                3
        );

        store = new LinkedHashMap<>();
        sequence = new AtomicInteger();

        when(repository.save(any(AnalysisJob.class))).thenAnswer(invocation -> {
            AnalysisJob job = invocation.getArgument(0);
            store.put(job.getJobId(), job);
            return job;
        });
        when(repository.update(any(AnalysisJob.class))).thenAnswer(invocation -> {
            AnalysisJob job = invocation.getArgument(0);
            store.put(job.getJobId(), job);
            return job;
        });
        when(repository.findById(anyString()))
                .thenAnswer(invocation -> Optional.ofNullable(store.get(invocation.getArgument(0))));
        when(repository.findQueued(anyInt())).thenAnswer(invocation -> {
            int limit = invocation.getArgument(0);
            return store.values().stream()
                    .filter(job -> job.getStatus() == AnalysisJobStatus.QUEUED)
                    .sorted(Comparator.comparing(AnalysisJob::getCreatedAt))
                    .limit(limit)
                    .collect(Collectors.toList());
        });
        when(repository.findRecent(anyInt())).thenAnswer(invocation -> {
            int limit = invocation.getArgument(0);
            return store.values().stream()
                    .sorted(Comparator.comparing(AnalysisJob::getCreatedAt).reversed())
                    .limit(limit)
                    .collect(Collectors.toList());
        });
    }

    // ------------------------------------------------------------------
    // submit
    // ------------------------------------------------------------------

    @Test
    @DisplayName("submit tu choi assignmentId rong")
    void submit_blankAssignmentId_throws() {
        assertThatThrownBy(() -> service.submit(null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("assignmentId");

        assertThatThrownBy(() -> service.submit(new AnalysisJobRequest("  ", "SIMILARITY", null)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("assignmentId");

        verify(repository, never()).save(any(AnalysisJob.class));
    }

    @Test
    @DisplayName("submit tu choi loai job khong ho tro")
    void submit_unsupportedType_throws() {
        assertThatThrownBy(() -> service.submit(new AnalysisJobRequest(DE02, "GPT-4", null)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Unsupported job type")
                .hasMessageContaining("SIMILARITY");
    }

    @Test
    @DisplayName("submit mac dinh SIMILARITY va trang thai QUEUED")
    void submit_defaultsToSimilarity() {
        AnalysisJobResponse response = service.submit(new AnalysisJobRequest(DE02, null, null));

        assertThat(response.type()).isEqualTo(AnalysisJobType.SIMILARITY);
        assertThat(response.status()).isEqualTo(AnalysisJobStatus.QUEUED);
        assertThat(response.attempts()).isZero();
        assertThat(response.terminal()).isFalse();
        assertThat(response.result()).isNull();
        assertThat(response.jobId()).isNotBlank();
        verify(eventPublisher).publish(argThat(job -> job.jobId().equals(response.jobId())));
    }

    @Test
    @DisplayName("submit chap nhan chu thuong, dau gach ngang va khoang trang")
    void submit_acceptsLowercaseAndHyphen() {
        AnalysisJobRequest tokenClone = new AnalysisJobRequest(" " + DE03 + " ", "token-clone", null);
        AnalysisJobRequest ast = new AnalysisJobRequest(DE03, " ast ", 0.55);

        AnalysisJobResponse tokenResponse = service.submit(tokenClone);
        AnalysisJobResponse astResponse = service.submit(ast);

        assertThat(tokenResponse.type()).isEqualTo(AnalysisJobType.TOKEN_CLONE);
        assertThat(tokenResponse.assignmentId()).isEqualTo(DE03);
        assertThat(astResponse.type()).isEqualTo(AnalysisJobType.AST);
        assertThat(astResponse.threshold()).isEqualTo(0.55);
    }

    // ------------------------------------------------------------------
    // claimNext
    // ------------------------------------------------------------------

    @Test
    @DisplayName("claimNext chuyen job cu nhat sang RUNNING va tang attempts")
    void claimNext_marksRunning() {
        AnalysisJobResponse submitted = service.submit(new AnalysisJobRequest(DE02, "SIMILARITY", null));

        Optional<AnalysisJob> claimed = service.claimNext();

        assertThat(claimed).isPresent();
        assertThat(claimed.get().getJobId()).isEqualTo(submitted.jobId());
        assertThat(claimed.get().getStatus()).isEqualTo(AnalysisJobStatus.RUNNING);
        assertThat(claimed.get().getAttempts()).isEqualTo(1);
        assertThat(claimed.get().getStartedAt()).isNotNull();
        assertThat(service.claimNext()).isEmpty();
    }

    @Test
    @DisplayName("claimNext khi hang doi rong tra Optional.empty")
    void claimNext_emptyQueue() {
        assertThat(service.claimNext()).isEmpty();
    }

    @Test
    @DisplayName("claimNext dung claim nguyen tu DB, khong update lai job da thang")
    void claimNext_usesAtomicDbClaim() {
        AnalysisJob job = newJob(AnalysisJobType.SIMILARITY, DE02, AnalysisJobStatus.QUEUED, 0);
        when(repository.claimQueued(eq(job.getJobId()), any(LocalDateTime.class)))
                .thenAnswer(invocation -> {
                    job.setStatus(AnalysisJobStatus.RUNNING);
                    job.setStartedAt(invocation.getArgument(1));
                    job.setAttempts(1);
                    return true;
                });

        Optional<AnalysisJob> claimed = service.claimNext();

        assertThat(claimed).isPresent();
        assertThat(claimed.get().getStatus()).isEqualTo(AnalysisJobStatus.RUNNING);
        verify(repository).claimQueued(eq(job.getJobId()), any(LocalDateTime.class));
        verify(repository, never()).update(any(AnalysisJob.class));
    }

    // ------------------------------------------------------------------
    // run - thanh cong
    // ------------------------------------------------------------------

    @Test
    @DisplayName("run SIMILARITY thanh cong: luu JSON, cap nhat cache, phat su kien")
    void run_similarity_success() {
        SimilarityCalculationResponse response = similarityResponse(DE02);
        when(calculateSimilarityUseCase.execute(DE02)).thenReturn(response);
        AnalysisJob job = newJob(AnalysisJobType.SIMILARITY, DE02, AnalysisJobStatus.RUNNING, 1);

        service.run(job.getJobId());

        AnalysisJob stored = store.get(job.getJobId());
        assertThat(stored.getStatus()).isEqualTo(AnalysisJobStatus.COMPLETED);
        assertThat(stored.getFinishedAt()).isNotNull();
        assertThat(stored.getErrorMessage()).isNull();
        assertThat(stored.getResultJson())
                .contains("\"assignmentId\":\"" + DE02 + "\"")
                .contains("\"executedAt\"");

        verify(similarityResultQueryService).put(DE02, response);
        verify(eventPublisher).publish(argThat(event ->
                event.jobId().equals(job.getJobId())
                        && event.status() == AnalysisJobStatus.COMPLETED
                        && event.terminal()));

        AnalysisJobResponse detail = service.get(job.getJobId()).orElseThrow();
        assertThat(detail.result()).isInstanceOf(Map.class);

        Map<Object, Object> result = (Map<Object, Object>) detail.result();
        assertThat(result)
                .containsEntry("assignmentId", DE02)
                .containsEntry("success", true)
                .containsEntry("totalComparisons", 10)
                .containsEntry("plagiarismDetected", 1);

        assertThat(result.get("pairs")).isInstanceOf(List.class);
        List<?> pairs = (List<?>) result.get("pairs");
        assertThat(pairs).hasSize(1);
        Map<Object, Object> pair = (Map<Object, Object>) pairs.get(0);
        assertThat(pair)
                .containsEntry("snippetId1", 101)
                .containsEntry("snippetId2", 102)
                .containsEntry("severity", "HIGH");

        // Regression: truoc day Jackson 2 khong co serializer LocalDateTime nen
        // job FAILED. Nay executedAt phai duoc ghi thanh chuoi ISO-8601.
        assertThat(result.get("executedAt")).isInstanceOf(String.class);
        assertThat((String) result.get("executedAt")).startsWith("2026-11-14T09:30");
    }

    @Test
    @DisplayName("run TOKEN_CLONE thanh cong: xoa cache tuong dong")
    void run_tokenClone_success() {
        AnalysisJob job = newJob(AnalysisJobType.TOKEN_CLONE, DE03, AnalysisJobStatus.RUNNING, 1);

        service.run(job.getJobId());

        AnalysisJob stored = store.get(job.getJobId());
        assertThat(stored.getStatus()).isEqualTo(AnalysisJobStatus.COMPLETED);
        assertThat(stored.getResultJson()).contains("Token clone detection completed");
        verify(detectTokenClonesUseCase).executeForAssignment(DE03);
        verify(similarityResultQueryService).invalidate(DE03);
        verify(calculateSimilarityUseCase, never()).execute(anyString());
    }

    @Test
    @DisplayName("run AST dung threshold mac dinh 0.40 khi request khong truyen")
    void run_ast_defaultThreshold() {
        when(detectAstPlagiarismUseCase.execute(eq(DE03), any(BigDecimal.class)))
                .thenReturn(new DetectAstPlagiarismUseCase.PlagiarismReport(DE03, 5, 10, List.of()));
        AnalysisJob job = newJob(AnalysisJobType.AST, DE03, AnalysisJobStatus.RUNNING, 1);

        service.run(job.getJobId());

        ArgumentCaptor<BigDecimal> threshold = ArgumentCaptor.forClass(BigDecimal.class);
        verify(detectAstPlagiarismUseCase).execute(eq(DE03), threshold.capture());
        assertThat(threshold.getValue()).isEqualByComparingTo("0.40");
        assertThat(store.get(job.getJobId()).getStatus()).isEqualTo(AnalysisJobStatus.COMPLETED);
    }

    @Test
    @DisplayName("run AST dung threshold tu request")
    void run_ast_customThreshold() {
        when(detectAstPlagiarismUseCase.execute(eq(DE02), any(BigDecimal.class)))
                .thenReturn(new DetectAstPlagiarismUseCase.PlagiarismReport(DE02, 5, 10, List.of()));
        AnalysisJob job = newJob(AnalysisJobType.AST, DE02, AnalysisJobStatus.RUNNING, 1);
        job.setThreshold(0.55);

        service.run(job.getJobId());

        ArgumentCaptor<BigDecimal> threshold = ArgumentCaptor.forClass(BigDecimal.class);
        verify(detectAstPlagiarismUseCase).execute(eq(DE02), threshold.capture());
        assertThat(threshold.getValue()).isEqualByComparingTo("0.55");
    }

    // ------------------------------------------------------------------
    // run - loi, retry
    // ------------------------------------------------------------------

    @Test
    @DisplayName("run loi: QUEUED khi con luot, FAILED khi het luot")
    void run_failure_retriesThenFails() {
        when(calculateSimilarityUseCase.execute(DE03))
                .thenReturn(new SimilarityCalculationResponse(
                        false, "No snippets found for assignment " + DE03,
                        DE03, 0, 0, List.of(), LocalDateTime.now()));
        AnalysisJob job = newJob(AnalysisJobType.SIMILARITY, DE03, AnalysisJobStatus.RUNNING, 1);

        service.run(job.getJobId());
        assertThat(store.get(job.getJobId()).getStatus()).isEqualTo(AnalysisJobStatus.QUEUED);
        assertThat(store.get(job.getJobId()).getFinishedAt()).isNull();
        assertThat(store.get(job.getJobId()).getErrorMessage()).contains("No snippets found");

        job.setStatus(AnalysisJobStatus.RUNNING);
        job.setAttempts(2);
        service.run(job.getJobId());
        assertThat(store.get(job.getJobId()).getStatus()).isEqualTo(AnalysisJobStatus.QUEUED);

        job.setStatus(AnalysisJobStatus.RUNNING);
        job.setAttempts(3);
        service.run(job.getJobId());
        assertThat(store.get(job.getJobId()).getStatus()).isEqualTo(AnalysisJobStatus.FAILED);
        assertThat(store.get(job.getJobId()).getFinishedAt()).isNotNull();

        verify(calculateSimilarityUseCase, times(3)).execute(DE03);
    }

    @Test
    @DisplayName("run bo qua job khong o trang thai RUNNING")
    void run_skipsWhenNotRunning() {
        AnalysisJob job = newJob(AnalysisJobType.SIMILARITY, DE02, AnalysisJobStatus.QUEUED, 0);

        service.run(job.getJobId());

        assertThat(store.get(job.getJobId()).getStatus()).isEqualTo(AnalysisJobStatus.QUEUED);
        verify(calculateSimilarityUseCase, never()).execute(anyString());
        verify(eventPublisher, never()).publish(any());
    }

    @Test
    @DisplayName("run job khong ton tai khong lam hong worker")
    void run_unknownJob_returnsQuietly() {
        service.run("khong-ton-tai");

        verify(repository).findById("khong-ton-tai");
        verify(calculateSimilarityUseCase, never()).execute(anyString());
    }

    @Test
    @DisplayName("run cat errorMessage toi da 4000 ky tu")
    void run_errorMessageTruncated() {
        when(calculateSimilarityUseCase.execute(DE02))
                .thenThrow(new IllegalStateException("x".repeat(5_000)));
        AnalysisJob job = newJob(AnalysisJobType.SIMILARITY, DE02, AnalysisJobStatus.RUNNING, 1);

        service.run(job.getJobId());

        assertThat(store.get(job.getJobId()).getErrorMessage()).hasSize(4_000);
        assertThat(store.get(job.getJobId()).getStatus()).isEqualTo(AnalysisJobStatus.QUEUED);
    }

    @Test
    @DisplayName("maxAttempts nho hon 1 duoc nang len 1")
    void run_maxAttemptsLowerThanOne_isClamped() {
        AnalysisJobService singleAttemptService = new AnalysisJobService(
                repository,
                calculateSimilarityUseCase,
                detectTokenClonesUseCase,
                detectAstPlagiarismUseCase,
                similarityResultQueryService,
                eventPublisher,
                0
        );
        when(calculateSimilarityUseCase.execute(DE02))
                .thenReturn(new SimilarityCalculationResponse(
                        false, "boom", DE02, 0, 0, List.of(), LocalDateTime.now()));
        AnalysisJob job = newJob(AnalysisJobType.SIMILARITY, DE02, AnalysisJobStatus.RUNNING, 1);

        singleAttemptService.run(job.getJobId());

        assertThat(store.get(job.getJobId()).getStatus()).isEqualTo(AnalysisJobStatus.FAILED);
    }

    // ------------------------------------------------------------------
    // requeue / recent / get
    // ------------------------------------------------------------------

    @Test
    @DisplayName("requeueStuck dua job treo ve hang doi, job het luot thi FAILED")
    void requeueStuck_requeuesAndFails() {
        AnalysisJob retryable = newJob(AnalysisJobType.SIMILARITY, DE02, AnalysisJobStatus.RUNNING, 1);
        retryable.setStartedAt(LocalDateTime.now().minusHours(2));
        AnalysisJob exhausted = newJob(AnalysisJobType.AST, DE03, AnalysisJobStatus.RUNNING, 3);
        exhausted.setStartedAt(LocalDateTime.now().minusHours(2));
        when(repository.findRunningStartedBefore(any(LocalDateTime.class)))
                .thenReturn(List.of(retryable, exhausted));

        int requeued = service.requeueStuck(Duration.ofMinutes(30));

        assertThat(requeued).isEqualTo(1);
        assertThat(store.get(retryable.getJobId()).getStatus()).isEqualTo(AnalysisJobStatus.QUEUED);
        assertThat(store.get(retryable.getJobId()).getStartedAt()).isNull();
        assertThat(store.get(retryable.getJobId()).getErrorMessage()).contains("Requeued");
        assertThat(store.get(exhausted.getJobId()).getStatus()).isEqualTo(AnalysisJobStatus.FAILED);
        assertThat(store.get(exhausted.getJobId()).getErrorMessage()).contains("exceeded max attempts");
        verify(repository, times(2)).update(any(AnalysisJob.class));
    }

    @Test
    @DisplayName("recent gioi han 100 va khong kem result")
    void recent_capsLimitAndOmitsResult() {
        AnalysisJob first = newJob(AnalysisJobType.SIMILARITY, DE02, AnalysisJobStatus.COMPLETED, 1);
        first.setResultJson("{\"assignmentId\":\"DE_02\"}");
        first.setFinishedAt(LocalDateTime.now());
        AnalysisJob second = newJob(AnalysisJobType.AST, DE03, AnalysisJobStatus.QUEUED, 0);

        List<AnalysisJobResponse> recent = service.recent(1_000);

        assertThat(recent).hasSize(2);
        assertThat(recent).extracting(AnalysisJobResponse::jobId)
                .containsExactlyInAnyOrder(first.getJobId(), second.getJobId());
        assertThat(recent).extracting(AnalysisJobResponse::result).containsOnlyNulls();
        verify(repository).findRecent(100);
    }

    @Test
    @DisplayName("get job khong ton tai tra Optional.empty")
    void get_unknownJob() {
        assertThat(service.get("missing")).isEmpty();
    }

    @Test
    @DisplayName("get job co resultJson hong van tra response hop le")
    void get_brokenResultJson_fallsBackToRawString() {
        AnalysisJob job = newJob(AnalysisJobType.SIMILARITY, DE02, AnalysisJobStatus.COMPLETED, 1);
        job.setResultJson("{not-json");

        AnalysisJobResponse response = service.get(job.getJobId()).orElseThrow();

        assertThat(response.result()).isEqualTo("{not-json");
        assertThat(response.terminal()).isTrue();
    }

    // ------------------------------------------------------------------
    // helpers
    // ------------------------------------------------------------------

    private AnalysisJob newJob(AnalysisJobType type,
                               String assignmentId,
                               AnalysisJobStatus status,
                               int attempts) {
        AnalysisJob job = new AnalysisJob();
        job.setJobId("job-" + sequence.incrementAndGet());
        job.setAssignmentId(assignmentId);
        job.setType(type);
        job.setStatus(status);
        job.setAttempts(attempts);
        job.setCreatedAt(LocalDateTime.now().minusMinutes(10));
        job.setUpdatedAt(LocalDateTime.now().minusMinutes(10));
        if (status == AnalysisJobStatus.RUNNING) {
            job.setStartedAt(LocalDateTime.now().minusMinutes(5));
        }
        store.put(job.getJobId(), job);
        return job;
    }

    private static SimilarityCalculationResponse similarityResponse(String assignmentId) {
        SimilarityCalculationResponse.SimilarityPair pair = new SimilarityCalculationResponse.SimilarityPair(
                101,
                102,
                "SV_DE_02_1",
                "SV_DE_02_2",
                new BigDecimal("0.8750"),
                new BigDecimal("0.8200"),
                new BigDecimal("0.9000"),
                new BigDecimal("0.7800"),
                "HIGH",
                3,
                new BigDecimal("0.5600")
        );
        List<SimilarityCalculationResponse.SimilarityPair> pairs = new ArrayList<>();
        pairs.add(pair);
        return new SimilarityCalculationResponse(
                true,
                "Similarity calculated",
                assignmentId,
                10,
                1,
                pairs,
                LocalDateTime.of(2026, 11, 14, 9, 30, 15)
        );
    }
}
