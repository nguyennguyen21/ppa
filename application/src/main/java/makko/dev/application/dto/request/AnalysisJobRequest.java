package makko.dev.application.dto.request;

/**
 * Yeu cau gui mot job phan tich bat dong bo.
 *
 * <p>{@code type} nhan cac gia tri: {@code SIMILARITY}, {@code TOKEN_CLONE},
 * {@code AST} (khong phan biet hoa/thuong, chap nhan dau gach ngang).</p>
 *
 * @param assignmentId ma assignment can phan tich
 * @param type         loai phan tich, mac dinh {@code SIMILARITY} neu bo trong
 * @param threshold    nguong chi ap dung cho {@code AST} (0..1)
 */
public record AnalysisJobRequest(
        String assignmentId,
        String type,
        Double threshold
) {
}
