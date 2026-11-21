package makko.dev.application.service.ml.feature;
import makko.dev.application.service.ml.feature.LineLevelLabelPolicy;

/**
 * Chinh sach bat/tat nhan dien AI cap do dong (M4/M5).
 * Chi bat khi co du lieu nhan cap dong dang tin cay.
 */
public final class LineLevelLabelPolicy {

    private LineLevelLabelPolicy() {}

    /**
     * Quyet dinh co bat model line-level hay khong.
     *
     * @param hasReliableLineLabels   co du lieu nhan cap dong dang tin cay
     * @param minLineSamples          so mau dong toi thieu
     * @param actualLineSamples       so mau dong thuc te
     */
    public static boolean shouldEnableModel(boolean hasReliableLineLabels, int minLineSamples, int actualLineSamples) {
        if (!hasReliableLineLabels) return false;
        if (actualLineSamples < minLineSamples) return false;
        return true;
    }

    /** Ly do khong bat (de ghi log/bao cao). */
    public static String reason(boolean hasReliableLineLabels, int minLineSamples, int actualLineSamples) {
        if (!hasReliableLineLabels) return "khong co du lieu nhan cap dong dang tin cay";
        if (actualLineSamples < minLineSamples) return "khong du mau dong: " + actualLineSamples + " < " + minLineSamples;
        return "du dieu kien";
    }
}
