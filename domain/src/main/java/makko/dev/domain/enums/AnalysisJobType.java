package makko.dev.domain.enums;

/**
 * Loai tac vu phan tich nang co the dua vao hang doi bat dong bo.
 *
 * <p>Cac tac vu nay truoc day duoc goi truc tiep qua HTTP va co the chay rat
 * lau (tinh tuong dong O(n^2), phat hien clone token, phan tich AST). Khi dua
 * vao hang doi, client nhan ngay 202 + jobId thay vi giu ket noi HTTP trong
 * nhieu phut (de bi timeout/5xx khi tai cao).</p>
 */
public enum AnalysisJobType {

    /** Tinh tuong dong toan bo cap snippet cua assignment. */
    SIMILARITY,

    /** Phat hien clone token (STSC/ILCS) cho assignment. */
    TOKEN_CLONE,

    /** Phat hien dao van cau truc AST cho assignment. */
    AST;

    /**
     * Chuyen chuoi tu request thanh enum, khong phan biet hoa/thuong va chap
     * nhan ca dau gach ngang (vi du {@code token-clone}).
     *
     * @param raw gia tri nguoi dung gui len
     * @return enum tuong ung, hoac {@code null} neu khong hop le
     */
    public static AnalysisJobType from(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String normalized = raw.trim().toUpperCase().replace('-', '_');
        try {
            return valueOf(normalized);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
