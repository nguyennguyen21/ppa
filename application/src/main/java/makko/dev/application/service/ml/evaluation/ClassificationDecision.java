package makko.dev.application.service.ml.evaluation;
import makko.dev.application.service.ml.evaluation.ClassificationDecision;

/**
 * Quy tac phan loai ba trang thai (M3.5): AI, Human, chua du can cu.
 * Thong nhat cach hieu chinh nguong va danh gia ba trang thai.
 */
public final class ClassificationDecision {

    public static final String AI = "ai";
    public static final String HUMAN = "human";
    public static final String UNCERTAIN = "trung gian";
    public static final String UNKNOWN = "unknown";
    public static final String INSUFFICIENT_DATA = "khong du du lieu";

    private ClassificationDecision() {}

    /**
     * Quyet dinh nhan dua tren xac suat AI va cac nguong.
     *
     * @param probAi          xac suat AI (da hieu chuan neu co)
     * @param aiThreshold     nguong phan loai AI
     * @param uncertainLow    nguong duoi (duoi muc nay -> Human)
     * @param uncertainHigh   nguong tren (tren muc nay -> AI)
     * @param hasModel        co model khong
     * @param dataValid       du lieu/feature hop le khong
     */
    public static String decide(double probAi, double aiThreshold, double uncertainLow,
                                double uncertainHigh, boolean hasModel, boolean dataValid) {
        if (!dataValid) return INSUFFICIENT_DATA;
        if (!hasModel) return UNKNOWN;
        if (probAi >= Math.max(aiThreshold, uncertainHigh)) return AI;
        if (probAi <= Math.min(aiThreshold, uncertainLow)) return HUMAN;
        if (probAi >= uncertainHigh) return AI;
        if (probAi <= uncertainLow) return HUMAN;
        return UNCERTAIN;
    }

    /** Don gian: chi dua vao xac suat + 2 nguong uncertain. */
    public static String decide(double probAi, double uncertainLow, double uncertainHigh) {
        if (probAi >= uncertainHigh) return AI;
        if (probAi <= uncertainLow) return HUMAN;
        return UNCERTAIN;
    }

    public static boolean isUncertain(String label) {
        return UNCERTAIN.equals(label) || "trung gian".equals(label);
    }
}
