package makko.dev.presentation.sse;

import makko.dev.application.dto.response.AnalysisJobResponse;
import makko.dev.domain.enums.AnalysisJobStatus;
import makko.dev.domain.enums.AnalysisJobType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.web.servlet.mvc.method.annotation.ResponseBodyEmitter;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

/**
 * Unit tests cho {@link AnalysisJobSseRegistry}: dang ky, gui snapshot, phat
 * trang thai va dong ket noi khi job ket thuc.
 *
 * <p>Job trong test dat theo assignment cua De 2 / De 3 (TH4).</p>
 *
 * <p>{@code ResponseBodyEmitter.Handler} la interface package-private cua
 * Spring nen test dung {@link Proxy} de ghi lai su kien SSE thay vi mock
 * truc tiep.</p>
 */
class AnalysisJobSseRegistryTest {

    private AnalysisJobSseRegistry registry;

    @BeforeEach
    void setUp() {
        registry = new AnalysisJobSseRegistry();
    }

    @Test
    @DisplayName("open gui snapshot hien tai va giu ket noi khi job chua xong")
    void open_queuedSnapshot_sendsAndKeepsOpen() throws Exception {
        RecordingHandler recorder = new RecordingHandler();
        AnalysisJobResponse queued = job("job-de02", "DE_02", AnalysisJobStatus.QUEUED, false);

        SseEmitter emitter = registry.open("job-de02", () -> queued);
        attach(emitter, recorder);

        assertThat(recorder.sentData()).contains(queued);
        assertThat(recorder.completions()).isZero();

        recorder.reset();
        AnalysisJobResponse running = job("job-de02", "DE_02", AnalysisJobStatus.RUNNING, false);
        registry.publish(running);

        assertThat(recorder.sentData()).contains(running);
        assertThat(recorder.completions()).isZero();
    }

    @Test
    @DisplayName("open voi job da xong gui snapshot roi dong ket noi")
    void open_terminalSnapshot_completesImmediately() throws Exception {
        RecordingHandler recorder = new RecordingHandler();
        AnalysisJobResponse completed = job("job-de03", "DE_03", AnalysisJobStatus.COMPLETED, true);

        SseEmitter emitter = registry.open("job-de03", () -> completed);
        attach(emitter, recorder);

        assertThat(recorder.sentData()).contains(completed);
        assertThat(recorder.completions()).isEqualTo(1);
    }

    @Test
    @DisplayName("open voi snapshot null khong gui gi va khong dong")
    void open_nullSnapshot_doesNothing() throws Exception {
        RecordingHandler recorder = new RecordingHandler();

        SseEmitter emitter = registry.open("job-de02", () -> null);
        attach(emitter, recorder);

        assertThat(recorder.sendCount()).isZero();
        assertThat(recorder.completions()).isZero();
    }

    @Test
    @DisplayName("publish khi khong co nguoi nghe khong gay loi")
    void publish_withoutSubscribers_isNoop() {
        AnalysisJobResponse queued = job("job-de02", "DE_02", AnalysisJobStatus.QUEUED, false);

        assertThatCode(() -> registry.publish(queued)).doesNotThrowAnyException();
        assertThatCode(() -> registry.publish(null)).doesNotThrowAnyException();
        assertThatCode(() -> registry.publish(new AnalysisJobResponse(
                null, "DE_02", AnalysisJobType.AST, AnalysisJobStatus.QUEUED,
                0, null, null, null, LocalDateTime.now(), null, null, false)))
                .doesNotThrowAnyException();
    }

    @Test
    @DisplayName("publish trang thai ket thuc gui su kien cuoi roi xoa nguoi nghe")
    void publish_terminal_completesAndRemoves() throws Exception {
        RecordingHandler recorder = new RecordingHandler();
        AnalysisJobResponse queued = job("job-de02", "DE_02", AnalysisJobStatus.QUEUED, false);
        SseEmitter emitter = registry.open("job-de02", () -> queued);
        attach(emitter, recorder);
        recorder.reset();

        AnalysisJobResponse completed = job("job-de02", "DE_02", AnalysisJobStatus.COMPLETED, true);
        registry.publish(completed);

        assertThat(recorder.sentData()).contains(completed);
        assertThat(recorder.completions()).isEqualTo(1);

        recorder.reset();
        registry.publish(completed);
        assertThat(recorder.sendCount()).isZero();
        assertThat(recorder.completions()).isZero();
    }

    @Test
    @DisplayName("heartbeat gui comment de giu ket noi song")
    void heartbeat_sendsPing() throws Exception {
        RecordingHandler recorder = new RecordingHandler();
        AnalysisJobResponse running = job("job-de03", "DE_03", AnalysisJobStatus.RUNNING, false);
        SseEmitter emitter = registry.open("job-de03", () -> running);
        attach(emitter, recorder);
        recorder.reset();

        registry.heartbeat();

        assertThat(recorder.sendCount()).isPositive();
    }

    @Test
    @DisplayName("Nhieu client cung nghe mot job deu nhan duoc su kien")
    void publish_multipleSubscribers_allReceive() throws Exception {
        RecordingHandler first = new RecordingHandler();
        RecordingHandler second = new RecordingHandler();
        AnalysisJobResponse queued = job("job-de03", "DE_03", AnalysisJobStatus.QUEUED, false);

        SseEmitter firstEmitter = registry.open("job-de03", () -> queued);
        SseEmitter secondEmitter = registry.open("job-de03", () -> queued);
        attach(firstEmitter, first);
        attach(secondEmitter, second);
        first.reset();
        second.reset();

        AnalysisJobResponse running = job("job-de03", "DE_03", AnalysisJobStatus.RUNNING, false);
        registry.publish(running);

        assertThat(first.sentData()).contains(running);
        assertThat(second.sentData()).contains(running);
    }

    @Test
    @DisplayName("Client da dong ket noi bi loai khoi registry")
    void publish_sendFailure_removesSubscriber() throws Exception {
        RecordingHandler recorder = new RecordingHandler();
        AnalysisJobResponse queued = job("job-de02", "DE_02", AnalysisJobStatus.QUEUED, false);
        SseEmitter emitter = registry.open("job-de02", () -> queued);
        attach(emitter, recorder);
        recorder.reset();

        recorder.failOnNextSend();
        registry.publish(job("job-de02", "DE_02", AnalysisJobStatus.RUNNING, false));

        recorder.reset();
        registry.publish(job("job-de02", "DE_02", AnalysisJobStatus.RUNNING, false));

        assertThat(recorder.sendCount()).isZero();
    }

    private static AnalysisJobResponse job(String jobId,
                                           String assignmentId,
                                           AnalysisJobStatus status,
                                           boolean terminal) {
        return new AnalysisJobResponse(
                jobId,
                assignmentId,
                AnalysisJobType.SIMILARITY,
                status,
                status == AnalysisJobStatus.QUEUED ? 0 : 1,
                null,
                null,
                null,
                LocalDateTime.of(2026, 11, 14, 9, 0),
                status == AnalysisJobStatus.QUEUED ? null : LocalDateTime.of(2026, 11, 14, 9, 1),
                terminal ? LocalDateTime.of(2026, 11, 14, 9, 2) : null,
                terminal
        );
    }

    /**
     * Gan mot handler gia de ghi lai su kien SSE.
     * {@code initialize} va {@code Handler} la API noi bo cua Spring nen phai
     * truy cap qua reflection.
     */
    private static void attach(SseEmitter emitter, RecordingHandler recorder) throws Exception {
        Method initialize = null;
        for (Method method : ResponseBodyEmitter.class.getDeclaredMethods()) {
            if ("initialize".equals(method.getName()) && method.getParameterCount() == 1) {
                initialize = method;
                break;
            }
        }
        assertThat(initialize)
                .as("ResponseBodyEmitter#initialize(Handler) phai ton tai de test SSE")
                .isNotNull();
        initialize.setAccessible(true);

        Class<?> handlerType = initialize.getParameterTypes()[0];
        Object proxy = Proxy.newProxyInstance(
                handlerType.getClassLoader(),
                new Class<?>[]{handlerType},
                recorder
        );
        initialize.invoke(emitter, proxy);
    }

    /** Ghi lai cac lan Spring goi handler cua SSE emitter. */
    private static final class RecordingHandler implements InvocationHandler {

        private final List<Object> sentData = Collections.synchronizedList(new ArrayList<>());
        private final AtomicInteger sendCount = new AtomicInteger();
        private final AtomicInteger completions = new AtomicInteger();
        private final AtomicInteger errors = new AtomicInteger();
        private volatile boolean failSend;

        @Override
        public Object invoke(Object proxy, Method method, Object[] args) throws Throwable {
            switch (method.getName()) {
                case "send" -> {
                    if (failSend) {
                        failSend = false;
                        throw new IOException("connection closed");
                    }
                    sendCount.incrementAndGet();
                    if (args != null && args.length > 0) {
                        // Spring 7 gui ca lo su kien qua send(Set<DataWithMediaType>).
                        // Phai copy ngay vi emitter se clear() chinh tap hop do sau
                        // khi initialize() tra ve.
                        for (Object payload : flatten(args[0])) {
                            sentData.add(payload);
                        }
                    }
                    return null;
                }
                case "complete" -> {
                    completions.incrementAndGet();
                    return null;
                }
                case "completeWithError" -> {
                    errors.incrementAndGet();
                    return null;
                }
                case "equals" -> {
                    return proxy == args[0];
                }
                case "hashCode" -> {
                    return System.identityHashCode(proxy);
                }
                case "toString" -> {
                    return "RecordingSseHandler";
                }
                default -> {
                    return null;
                }
            }
        }

        /** Tach payload that su ra khoi Set&lt;DataWithMediaType&gt; cua Spring. */
        private static List<Object> flatten(Object value) {
            List<Object> flattened = new ArrayList<>();
            collect(value, flattened);
            return flattened;
        }

        private static void collect(Object value, List<Object> out) {
            if (value instanceof Collection<?> collection) {
                for (Object item : collection) {
                    collect(item, out);
                }
                return;
            }
            if (value != null && "DataWithMediaType".equals(value.getClass().getSimpleName())) {
                try {
                    Method getData = value.getClass().getMethod("getData");
                    collect(getData.invoke(value), out);
                    return;
                } catch (ReflectiveOperationException ignored) {
                    // Khong unwrap duoc thi ghi lai nguyen gia tri.
                }
            }
            out.add(value);
        }

        List<Object> sentData() {
            synchronized (sentData) {
                return new ArrayList<>(sentData);
            }
        }        int sendCount() {
            return sendCount.get();
        }

        int completions() {
            return completions.get();
        }

        int errors() {
            return errors.get();
        }

        void failOnNextSend() {
            failSend = true;
        }

        void reset() {
            sentData.clear();
            sendCount.set(0);
            completions.set(0);
            errors.set(0);
            failSend = false;
        }
    }
}
