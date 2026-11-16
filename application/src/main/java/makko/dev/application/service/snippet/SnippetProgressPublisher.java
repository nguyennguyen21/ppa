package makko.dev.application.service.snippet;

import makko.dev.application.dto.response.SnippetProgressResponse;

/**
 * Cong phat tien trinh xu ly snippet cho client dang lang nghe (SSE).
 *
 * <p>Nam o lop application de use case khong phu thuoc truc tiep vao tang
 * presentation; implementation that (SseEmitter) duoc dang ky o presentation.</p>
 */
public interface SnippetProgressPublisher {

    /**
     * Co client nao dang nghe tien trinh cua assignment nay khong. Use case dung
     * de bo qua viec doc DB khi khong ai theo doi.
     */
    boolean hasSubscribers(String assignmentId);

    /**
     * Phat anh chup tien trinh moi nhat cua assignment.
     * Khong duoc nem exception ra ngoai: loi mang/SSE khong duoc lam hong
     * qua trinh xu ly snippet.
     */
    void publish(SnippetProgressResponse progress);
}
