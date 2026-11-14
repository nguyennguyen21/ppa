package makko.dev.application.service.job;

import jakarta.annotation.PreDestroy;
import makko.dev.domain.entity.AnalysisJob;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.Optional;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Worker nen nhat job tu hang doi va chay phan tich.
 *
 * <p>Thay vi de request HTTP chay tinh toan nang (de timeout/5xx khi tai cao),
 * client gui job va nhan 202 + jobId; worker chay nen va phat trang thai qua
 * {@link AnalysisJobEventPublisher} (SSE), khong can client polling.</p>
 *
 * <p>So job chay dong thoi bi gioi han boi {@code ppa.jobs.max-concurrent}
 * (mac dinh 1) de khong dot CPU/RAM cua may.</p>
 */
@Component
public class AnalysisJobWorker {

    private static final Logger log = LoggerFactory.getLogger(AnalysisJobWorker.class);

    /** Job RUNNING lau hon nguong nay bi coi la treo (restart/timeout). */
    private static final Duration STUCK_TIMEOUT = Duration.ofMinutes(30);

    private final AnalysisJobService jobService;
    private final int maxConcurrent;
    private final AtomicInteger active = new AtomicInteger();
    private final ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor();

    public AnalysisJobWorker(AnalysisJobService jobService,
                             @Value("${ppa.jobs.max-concurrent:1}") int maxConcurrent) {
        this.jobService = jobService;
        this.maxConcurrent = Math.max(maxConcurrent, 1);
    }

    /**
     * Nhat toi da {@code max-concurrent} job moi chu ky. Chi nhat khi con slot
     * trong, nho vay khong tao them tai khi tat ca slot dang ban.
     */
    @Scheduled(
            fixedDelayString = "${ppa.jobs.poll-interval-ms:1000}",
            initialDelayString = "${ppa.jobs.poll-interval-ms:1000}"
    )
    public void pollQueue() {
        while (active.get() < maxConcurrent) {
            Optional<AnalysisJob> claimed = jobService.claimNext();
            if (claimed.isEmpty()) {
                return;
            }
            AnalysisJob job = claimed.get();
            active.incrementAndGet();
            executor.execute(() -> {
                try {
                    jobService.run(job.getJobId());
                } catch (Throwable t) {
                    log.error("Unexpected error running analysis job {}", job.getJobId(), t);
                } finally {
                    active.decrementAndGet();
                }
            });
        }
    }

    /**
     * Dinh ky dua cac job RUNNING qua lau tro lai hang doi, tranh job bi ket
     * vinh vien khi ung dung restart giua chung.
     */
    @Scheduled(initialDelay = 60_000L, fixedDelay = 300_000L)
    public void recoverStuckJobs() {
        try {
            int requeued = jobService.requeueStuck(STUCK_TIMEOUT);
            if (requeued > 0) {
                log.warn("Requeued {} stuck analysis jobs", requeued);
            }
        } catch (Exception e) {
            log.error("Failed to recover stuck analysis jobs", e);
        }
    }

    @PreDestroy
    public void shutdown() {
        executor.shutdownNow();
    }
}
