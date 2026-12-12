package makko.dev.application.service.classification;

/**
 * Khoa ghi dung chung cho bang {@code code_origin_classification}.
 *
 * <p>Bang nay khong co rang buoc UNIQUE tren {@code codesnippets_id} (du lieu
 * lich su), trong khi moi duong ghi deu lam "tim ban ghi moi nhat roi save".
 * Neu hai luong cung thay "chua co" thi ca hai se INSERT. Lop nay cung cap cac
 * dai khoa (stripe) theo {@code codeId} de pipeline retrain, backfill dinh ky va
 * request highlight dung chung mot khoa trong cung JVM.</p>
 */
public final class ClassificationWriteLock {

    private static final Object[] LOCKS = new Object[64];

    static {
        for (int i = 0; i < LOCKS.length; i++) {
            LOCKS[i] = new Object();
        }
    }

    private ClassificationWriteLock() {}

    /** Tra ve doi tuong khoa on dinh cho mot snippet. */
    public static Object forCodeId(Integer codeId) {
        int key = codeId == null ? 0 : codeId;
        return LOCKS[Math.floorMod(key, LOCKS.length)];
    }
}
