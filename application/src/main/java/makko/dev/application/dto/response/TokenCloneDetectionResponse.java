package makko.dev.application.dto.response;

import java.time.LocalDateTime;

/**
 * DTO chuẩn hóa phản hồi sau khi hoàn thành quá trình phát hiện clone.
 */
public record TokenCloneDetectionResponse(
        boolean success,
        String message,
        String assignmentId,
        LocalDateTime executedAt
) {
    public static TokenCloneDetectionResponse success(String assignmentId) {
        // ✅ ĐÃ SỬA: Đổi từ TokenCloneResponse thành TokenCloneDetectionResponse
        return new TokenCloneDetectionResponse(
                true,
                "Quá trình phát hiện clone dựa trên token đã hoàn tất thành công.",
                assignmentId,
                LocalDateTime.now()
        );
    }

    public static TokenCloneDetectionResponse error(String assignmentId, String errorMessage) {
        return new TokenCloneDetectionResponse(
                false,
                "Lỗi: " + errorMessage,
                assignmentId,
                LocalDateTime.now()
        );
    }
}