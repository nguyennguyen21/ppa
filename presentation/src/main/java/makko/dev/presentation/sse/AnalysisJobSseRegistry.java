package makko.dev.presentation.sse;

import makko.dev.application.dto.response.AnalysisJobResponse;
import makko.dev.application.service.job.AnalysisJobEventPublisher;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Supplier;

/**
 * Gui trang thai job cho client qua Server-Sent Events.
 *
 * <p>Client khong can polling (moi lan polling la mot request, lam tang quota
 * va tai server). Moi ket noi SSE chi giu mot HTTP connection va nhan day du
 * cac trang thai: QUEUED -&gt; RUNNING -&gt; COMPLETED/FAILED.</p>
 */
@Component
public class AnalysisJobSseRegistry implements AnalysisJobEventPublisher {

    private static final Logger log = LoggerFactory.getLogger(AnalysisJobSseRegistry.class);

    /** Thoi gian song toi da cua mot ket noi SSE (30 phut). */
    private static final long SSE_TIMEOUT_MS = 30L * 60L * 1000L;

    private final Map<String, CopyOnWriteArrayList<SseEmitter>> emittersByJob = new ConcurrentHashMap<>();

    /**
     * Mo mot ket noi SSE cho job: dang ky emitter truoc, sau do moi lay snapshot
     * va gui, de khong bo lo su kien job ket thuc ngay sau khi dang ky.
     *
     * @param jobId            ma job
     * @param initialSnapshot  ham lay trang thai hien tai (goi sau khi da dang ky)
     * @return emitter de controller tra ve
     */
    public SseEmitter open(String jobId, Supplier<AnalysisJobResponse> initialSnapshot) {
        SseEmitter emitter = new SseEmitter(SSE_TIMEOUT_MS);
        emittersByJob.computeIfAbsent(jobId, key -> new CopyOnWriteArrayList<>()).add(emitter);

        emitter.onCompletion(() -> remove(jobId, emitter));
        emitter.onTimeout(() -> {
            log.debug("SSE timeout for job {}", jobId);
            remove(jobId, emitter);
            emitter.complete();
        });
        emitter.onError(error -> {
            log.debug("SSE error for job {}: {}", jobId, error.getMessage());
            remove(jobId, emitter);
        });

        AnalysisJobResponse snapshot = initialSnapshot.get();
        if (snapshot != null) {
            boolean sent = send(emitter, snapshot);
            if (sent && snapshot.terminal()) {
                emitter.complete();
                remove(jobId, emitter);
            }
        }
        return emitter;
    }

    @Override
    public void publish(AnalysisJobResponse job) {
        if (job == null || job.jobId() == null) {
            return;
        }
        List<SseEmitter> emitters = emittersByJob.get(job.jobId());
        if (emitters == null || emitters.isEmpty()) {
            return;
        }
        for (SseEmitter emitter : emitters) {
            boolean sent = send(emitter, job);
            if (sent && job.terminal()) {
                emitter.complete();
                remove(job.jobId(), emitter);
            } else if (!sent) {
                remove(job.jobId(), emitter);
            }
        }
    }

    /**
     * Gui comment dinh ky de proxy/trinh duyet khong dong ket noi SSO khi job
     * chay lau (vi du tinh tuong dong assignment lon).
     */
    @Scheduled(fixedDelay = 15_000L, initialDelay = 15_000L)
    public void heartbeat() {
        emittersByJob.forEach((jobId, emitters) -> {
            for (SseEmitter emitter : emitters) {
                try {
                    emitter.send(SseEmitter.event().comment("ping"));
                } catch (IOException | IllegalStateException e) {
                    log.debug("Removing dead SSE emitter of job {}: {}", jobId, e.getMessage());
                    remove(jobId, emitter);
                }
            }
        });
    }

    private boolean send(SseEmitter emitter, AnalysisJobResponse job) {
        try {
            emitter.send(SseEmitter.event().name("job").data(job));
            return true;
        } catch (IOException | IllegalStateException e) {
            log.debug("Cannot send SSE event for job {}: {}", job.jobId(), e.getMessage());
            return false;
        }
    }

    private void remove(String jobId, SseEmitter emitter) {
        CopyOnWriteArrayList<SseEmitter> emitters = emittersByJob.get(jobId);
        if (emitters == null) {
            return;
        }
        emitters.remove(emitter);
        if (emitters.isEmpty()) {
            emittersByJob.remove(jobId, emitters);
        }
    }
}
