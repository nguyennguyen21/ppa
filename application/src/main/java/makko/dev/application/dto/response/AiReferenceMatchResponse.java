package makko.dev.application.dto.response;

import java.math.BigDecimal;

/**
 * Ket qua so khop mot snippet voi thu vien code AI tham chieu.
 *
 * <p>Thu vien tham chieu la cac snippet da xu ly co ten file bat dau bang
 * {@code AI_} (xem {@code ppa.ai-reference.file-prefix}). Moi lan chi tra ve
 * cap giong nhat de client hien them mot khung code AI cho nguoi dung doi
 * chieu — khong lam thay doi ket qua tuong dong giua cac bai nop.</p>
 *
 * @param found                 {@code true} neu tim thay it nhat mot snippet AI
 * @param codeId                snippet dang duoc kiem tra
 * @param aiCodeId              snippet AI giong nhat
 * @param aiFileName            ten file code AI
 * @param aiStudentName         ten tac gia cua snippet AI (neu co)
 * @param overallSimilarity     diem tong hop (0..1)
 * @param winnowingSimilarity   diem winnowing (0..1)
 * @param tfidfSimilarity       diem TF-IDF (0..1)
 * @param structuralSimilarity  diem cau truc (0..1)
 * @param severity              muc do (NONE/LOW/MEDIUM/HIGH/CRITICAL)
 * @param matchingSegmentsCount so doan trung khop
 * @param highSimilarity        {@code true} khi diem tong hop >= nguong
 * @param threshold             nguong dang dung de danh gia "tuong dong cao"
 */
public record AiReferenceMatchResponse(
        boolean found,
        Integer codeId,
        Integer aiCodeId,
        String aiFileName,
        String aiStudentName,
        BigDecimal overallSimilarity,
        BigDecimal winnowingSimilarity,
        BigDecimal tfidfSimilarity,
        BigDecimal structuralSimilarity,
        String severity,
        int matchingSegmentsCount,
        boolean highSimilarity,
        double threshold
) {

    /** Khong co snippet AI nao so khop duoc (chua co thu vien / thieu du lieu). */
    public static AiReferenceMatchResponse notFound(Integer codeId, double threshold) {
        return new AiReferenceMatchResponse(
                false,
                codeId,
                null,
                null,
                null,
                BigDecimal.ZERO,
                BigDecimal.ZERO,
                BigDecimal.ZERO,
                BigDecimal.ZERO,
                "NONE",
                0,
                false,
                threshold
        );
    }
}
