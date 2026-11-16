package makko.dev.presentation.sse;

import makko.dev.application.dto.response.SnippetProgressResponse;
import makko.dev.application.service.snippet.SnippetProgressPublisher;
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
 * Day tien trinh xu ly snippet cua mot assignment cho client qua SSE.
 *
 * <p>Moi ket noi chi giu mot HTTP connection. Ngay khi snippet tiep theo duoc
 * xu ly xong, server day lai toan bo anh chup tien trinh moi nhat, nho vay ket
 * qua tren trang khong can tai lai ma van cap nhat theo thoi gian thuc.</p>
 *
 * <p>Su kien co ten {@code progress}; data la {@link SnippetProgressResponse}.
 * Khi {@code done = true}, server gui su kien cuoi cung roi dong ket noi.</p>
 */
@Component
public class SnippetProgressSseRegistry implements SnippetProgressPublisher {

    private static final Logger log = LoggerFactory.getLogger(SnippetProgressSseRegistry.class);

    /** Thoi gian song toi da cua mot ket noi SSE (30 phut). */
    private static final long SSE_TIMEOUT_MS = 30L * 60L * 1000L;

    private final Map<String, CopyOnWriteArrayList<SseEmitter>> emittersByAssignment = new ConcurrentHashMap<>();

    /**
     * Mo ket noi SSE cho assignment: dang ky emitter truoc roi moi lay snapshot,
     * de khong bo lo su kien snippet ket thuc ngay sau khi dang ky.
     *
     * @param assignmentId    ma assignment
     * @param initialSnapshot ham lay anh chup hien tai (goi sau khi da dang ky)
     * @return emitter de controller tra ve
     */
    public SseEmitter open(String assignmentId, Supplier<SnippetProgressResponse> initialSnapshot) {
        SseEmitter emitter = new SseEmitter(SSE_TIMEOUT_MS);
        emittersByAssignment.computeIfAbsent(assignmentId, key -> new CopyOnWriteArrayList<>()).add(emitter);

        emitter.onCompletion(() -> remove(assignmentId, emitter));
        emitter.onTimeout(() -> {
            log.debug("SSE timeout for snippet progress {}", assignmentId);
            remove(assignmentId, emitter);
            emitter.complete();
        });
        emitter.onError(error -> {
            log.debug("SSE error for snippet progress {}: {}", assignmentId, error.getMessage());
            remove(assignmentId, emitter);
        });

        SnippetProgressResponse snapshot = initialSnapshot.get();
        if (snapshot != null) {
            boolean sent = send(emitter, snapshot);
            if (sent && snapshot.done()) {
                emitter.complete();
                remove(assignmentId, emitter);
            }
        }
        return emitter;
    }

    @Override
    public boolean hasSubscribers(String assignmentId) {
        if (assignmentId == null) {
            return false;
        }
        List<SseEmitter> emitters = emittersByAssignment.get(assignmentId);
        return emitters != null && !emitters.isEmpty();
    }

    @Override
    public void publish(SnippetProgressResponse progress) {
        if (progress == null || progress.assignmentId() == null) {
            return;
        }
        List<SseEmitter> emitters = emittersByAssignment.get(progress.assignmentId());
        if (emitters == null || emitters.isEmpty()) {
            return;
        }
        for (SseEmitter emitter : emitters) {
            boolean sent = send(emitter, progress);
            if (sent && progress.done()) {
                emitter.complete();
                remove(progress.assignmentId(), emitter);
            } else if (!sent) {
                remove(progress.assignmentId(), emitter);
            }
        }
    }

    /**
     * Gui comment dinh ky de proxy/trinh duyet khong dong ket noi khi assignment
     * xu ly lau (AI nhan dien thuat toan co the mat 10-25 giay moi snippet).
     */
    @Scheduled(fixedDelay = 10_000L, initialDelay = 10_000L)
    public void heartbeat() {
        emittersByAssignment.forEach((assignmentId, emitters) -> {
            for (SseEmitter emitter : emitters) {
                try {
                    emitter.send(SseEmitter.event().comment("ping"));
                } catch (IOException | IllegalStateException e) {
                    log.debug("Removing dead SSE emitter of assignment {}: {}", assignmentId, e.getMessage());
                    remove(assignmentId, emitter);
                }
            }
        });
    }

    private boolean send(SseEmitter emitter, SnippetProgressResponse progress) {
        try {
            emitter.send(SseEmitter.event().name("progress").data(progress));
            return true;
        } catch (IOException | IllegalStateException e) {
            log.debug("Cannot send SSE progress for assignment {}: {}", progress.assignmentId(), e.getMessage());
            return false;
        }
    }

    private void remove(String assignmentId, SseEmitter emitter) {
        CopyOnWriteArrayList<SseEmitter> emitters = emittersByAssignment.get(assignmentId);
        if (emitters == null) {
            return;
        }
        emitters.remove(emitter);
        if (emitters.isEmpty()) {
            emittersByAssignment.remove(assignmentId, emitters);
        }
    }
}
