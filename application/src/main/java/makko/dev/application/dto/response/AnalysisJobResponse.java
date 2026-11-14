package makko.dev.application.dto.response;

import makko.dev.domain.enums.AnalysisJobStatus;
import makko.dev.domain.enums.AnalysisJobType;

import java.time.LocalDateTime;

/**
 * Trang thai/ket qua cua mot job phan tich bat dong bo.
 *
 * @param jobId        ma job (UUID)
 * @param assignmentId assignment duoc phan tich
 * @param type         loai phan tich
 * @param status       trang thai hien tai
 * @param attempts     so lan da chay
 * @param threshold    nguong AST (neu co)
 * @param result       ket qua da parse JSON (chi co o endpoint chi tiet / SSE
 *                     khi job ket thuc); {@code null} o danh sach de nhe
 * @param errorMessage thong bao loi khi that bai
 * @param createdAt    thoi diem tao
 * @param startedAt    thoi diem bat dau chay lan gan nhat
 * @param finishedAt   thoi diem ket thuc (COMPLETED/FAILED)
 * @param terminal     job da ket thuc hay chua
 */
public record AnalysisJobResponse(
        String jobId,
        String assignmentId,
        AnalysisJobType type,
        AnalysisJobStatus status,
        int attempts,
        Double threshold,
        Object result,
        String errorMessage,
        LocalDateTime createdAt,
        LocalDateTime startedAt,
        LocalDateTime finishedAt,
        boolean terminal
) {
}
