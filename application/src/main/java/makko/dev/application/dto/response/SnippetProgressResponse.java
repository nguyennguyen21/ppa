package makko.dev.application.dto.response;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Anh chup tien trinh xu ly mot assignment, dung cho SSE.
 *
 * <p>Moi lan backend xu ly xong mot snippet se day lai toan bo anh chup nay.
 * Client chi can thay the du lieu dang hien thi, khong phai tai lai trang va
 * khong phai tinh lai toan bo cap tuong dong.</p>
 *
 * @param assignmentId ma assignment
 * @param total        tong so snippet cua assignment
 * @param processed    so snippet da xu ly thanh cong
 * @param failed       so snippet xu ly loi
 * @param pending      so snippet con dang cho
 * @param done         {@code true} khi khong con snippet nao dang cho
 * @param snippets     trang thai tung snippet (ke ca snippet chua xu ly xong)
 * @param pairs        cac cap tuong dong da tinh va luu trong DB
 * @param generatedAt  thoi diem tao anh chup
 */
public record SnippetProgressResponse(
        String assignmentId,
        int total,
        int processed,
        int failed,
        int pending,
        boolean done,
        List<SnippetProgressItem> snippets,
        List<SimilarityCalculationResponse.SimilarityPair> pairs,
        LocalDateTime generatedAt
) {

    /**
     * Trang thai mot snippet.
     *
     * @param codeId        ma snippet
     * @param fileName      ten file
     * @param studentName   ten sinh vien
     * @param status        pending | processed | failed | skipped
     * @param algorithmName thuat toan AI nhan dien duoc (neu co)
     * @param similarity    diem tuong dong cao nhat voi cac snippet khac (0..1)
     * @param severity      muc do tuong dong cao nhat (NONE/LOW/MEDIUM/HIGH/CRITICAL)
     */
    public record SnippetProgressItem(
            Integer codeId,
            String fileName,
            String studentName,
            String status,
            String algorithmName,
            BigDecimal similarity,
            String severity
    ) {}
}
