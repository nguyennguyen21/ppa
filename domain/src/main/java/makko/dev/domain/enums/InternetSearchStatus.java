package makko.dev.domain.enums;

/**
 * Trang thai cua mot lan tim kiem ma nguon tren Internet.
 *
 * <p>Luong trang thai: {@code PENDING -> RUNNING -> COMPLETED}; neu loi thi
 * {@code FAILED}. Khac voi {@link AnalysisJobStatus}, khong co buoc requeue
 * tu dong trong enum nay.</p>
 */
public enum InternetSearchStatus {

    /** Moi tao, chua co worker nhat len. */
    PENDING,

    /** Dang goi cac provider tim kiem. */
    RUNNING,

    /** Da hoan thanh va co ket qua (co the 0 ket qua). */
    COMPLETED,

    /** That bai; xem {@code errorMessage}. */
    FAILED;

    /** Trang thai ket thuc (khong con thay doi nua). */
    public boolean isTerminal() {
        return this == COMPLETED || this == FAILED;
    }
}
