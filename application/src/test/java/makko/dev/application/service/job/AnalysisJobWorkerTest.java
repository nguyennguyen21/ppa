package makko.dev.application.service.job;

import makko.dev.domain.entity.AnalysisJob;
import makko.dev.domain.enums.AnalysisJobStatus;
import makko.dev.domain.enums.AnalysisJobType;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.Duration;
import java.util.Optional;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Unit tests cho {@link AnalysisJobWorker}: gioi han so job chay dong thoi va
 * phuc hoi job treo.
 *
 * <p>Job trong test duoc dat ten theo assignment cua De 2 / De 3 (TH4) de de
 * doi chieu khi doc log.</p>
 */
class AnalysisJobWorkerTest {

    private AnalysisJobService jobService;
    private AnalysisJobWorker worker;

    @BeforeEach
    void setUp() {
        jobService = mock(AnalysisJobService.class);
        worker = new AnalysisJobWorker(jobService, 2);
    }

    @AfterEach
    void tearDown() {
        worker.shutdown();
    }

    @Test
    @DisplayName("pollQueue chi nhat toi da max-concurrent job")
    void pollQueue_claimsUpToMaxConcurrent() throws Exception {
        CountDownLatch release = new CountDownLatch(1);
        doAnswer(invocation -> {
            release.await(5, TimeUnit.SECONDS);
            return null;
        }).when(jobService).run(anyString());

        when(jobService.claimNext()).thenReturn(
                Optional.of(job("job-de02", AnalysisJobType.SIMILARITY, "DE_02")),
                Optional.of(job("job-de03", AnalysisJobType.AST, "DE_03")),
                Optional.of(job("job-extra", AnalysisJobType.TOKEN_CLONE, "DE_02"))
        );

        worker.pollQueue();

        verify(jobService, times(2)).claimNext();
        release.countDown();
        verify(jobService, timeout(3_000)).run("job-de02");
        verify(jobService, timeout(3_000)).run("job-de03");
        verify(jobService, never()).run("job-extra");
    }

    @Test
    @DisplayName("pollQueue khong lam gi khi hang doi rong")
    void pollQueue_emptyQueue() {
        when(jobService.claimNext()).thenReturn(Optional.empty());

        worker.pollQueue();

        verify(jobService, times(1)).claimNext();
        verify(jobService, never()).run(anyString());
    }

    @Test
    @DisplayName("recoverStuckJobs goi requeue voi timeout 30 phut")
    void recoverStuckJobs_callsRequeue() {
        when(jobService.requeueStuck(any(Duration.class))).thenReturn(2);

        worker.recoverStuckJobs();

        ArgumentCaptor<Duration> timeout = ArgumentCaptor.forClass(Duration.class);
        verify(jobService).requeueStuck(timeout.capture());
        assertThat(timeout.getValue()).isEqualTo(Duration.ofMinutes(30));
    }

    @Test
    @DisplayName("recoverStuckJobs khong nem loi ra scheduler")
    void recoverStuckJobs_swallowsFailure() {
        when(jobService.requeueStuck(any(Duration.class)))
                .thenThrow(new IllegalStateException("database down"));

        assertThatCode(() -> worker.recoverStuckJobs()).doesNotThrowAnyException();
    }

    private static AnalysisJob job(String jobId, AnalysisJobType type, String assignmentId) {
        AnalysisJob job = new AnalysisJob();
        job.setJobId(jobId);
        job.setType(type);
        job.setAssignmentId(assignmentId);
        job.setStatus(AnalysisJobStatus.QUEUED);
        job.setAttempts(0);
        return job;
    }
}
