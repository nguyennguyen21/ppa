package makko.dev.application.service.job;

import makko.dev.application.dto.response.AnalysisJobResponse;

/**
 * Kenh phat su kien trang thai job cho client ma khong can polling.
 *
 * <p>Tang application chi biet interface nay; tang presentation cai dat bang
 * SSE ({@code SseEmitter}). Nho vay worker/service khong phu thuoc vao web
 * layer va co the thay bang kenh khac (WebSocket, message broker...) sau nay.</p>
 */
public interface AnalysisJobEventPublisher {

    /** Phat trang thai moi cua job cho tat ca client dang lang nghe job do. */
    void publish(AnalysisJobResponse job);
}
