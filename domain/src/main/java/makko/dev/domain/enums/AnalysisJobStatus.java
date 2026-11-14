package makko.dev.domain.enums;

/**
 * Trang thai cua mot job phan tich bat dong bo.
 *
 * <p>Luong trang thai: {@code QUEUED -> RUNNING -> COMPLETED}; neu loi va con
 * luot thu thi quay lai {@code QUEUED}, het luot thu thi {@code FAILED}.</p>
 */
public enum AnalysisJobStatus {

    /** Dang cho worker nhat len xu ly. */
    QUEUED,

    /** Worker dang chay. */
    RUNNING,

    /** Hoan thanh thanh cong; {@code resultJson} chua ket qua. */
    COMPLETED,

    /** That bai sau khi het so lan thu. */
    FAILED;

    /** Trang thai ket thuc (khong con thay doi nua). */
    public boolean isTerminal() {
        return this == COMPLETED || this == FAILED;
    }
}
