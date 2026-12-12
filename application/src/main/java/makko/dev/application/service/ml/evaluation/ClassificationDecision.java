package makko.dev.application.service.ml.evaluation;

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
     * <p>{@code aiThreshold} la nguon su that duy nhat cho nguong AI: mot mau
     * duoc coi la AI khi {@code probAi >= aiThreshold}. {@code uncertainHigh}
     * duoc giu de tuong thich nguoc va chi dung lam fallback khi
     * {@code aiThreshold} khong hop le; binh thuong hai gia tri bang nhau.</p>
     *
     * @param probAi          xac suat AI (da hieu chuan neu co)
     * @param aiThreshold     nguong phan loai AI (nguon chinh)
     * @param uncertainLow    nguong duoi (duoi muc nay -> Human)
     * @param uncertainHigh   nguong tren (alias cua aiThreshold, giu tuong thich)
     * @param hasModel        co model khong
     * @param dataValid       du lieu/feature hop le khong
     */
    public static String decide(double probAi, double aiThreshold, double uncertainLow,
                                double uncertainHigh, boolean hasModel, boolean dataValid) {
        if (!dataValid) return INSUFFICIENT_DATA;
        if (!hasModel) return UNKNOWN;
        if (!Double.isFinite(probAi) || probAi < 0.0 || probAi > 1.0) return INSUFFICIENT_DATA;
        // Mot quy tac duy nhat cho moi noi: [0, low) = human, [low, aiThreshold) = trung gian,
        // [aiThreshold, 1] = ai. Bien low thuoc ve "trung gian" (dung quy uoc nghien cuu),
        // nen dung '<' cho human va '>=' cho ai.
        double aiBoundary = Double.isFinite(aiThreshold) ? aiThreshold : uncertainHigh;
        if (!Double.isFinite(aiBoundary)) return INSUFFICIENT_DATA;
        aiBoundary = clamp01(aiBoundary);
        double lowBoundary = Math.min(clamp01(uncertainLow), aiBoundary);
        if (probAi >= aiBoundary) return AI;
        if (probAi < lowBoundary) return HUMAN;
        return UNCERTAIN;
    }

    /**
     * Don gian: chi dua vao xac suat + nguong AI + nguong duoi.
     * Tham so thu ba la nguong AI (dong thoi la upper bound cua dai "trung gian").
     */
    public static String decide(double probAi, double uncertainLow, double aiThreshold) {
        if (!Double.isFinite(probAi) || probAi < 0.0 || probAi > 1.0
                || !Double.isFinite(aiThreshold)) return INSUFFICIENT_DATA;
        double aiBoundary = clamp01(aiThreshold);
        double lowBoundary = Math.min(clamp01(uncertainLow), aiBoundary);
        if (probAi >= aiBoundary) return AI;
        if (probAi < lowBoundary) return HUMAN;
        return UNCERTAIN;
    }

    private static double clamp01(double value) {
        if (Double.isNaN(value)) return 0.0;
        return Math.max(0.0, Math.min(1.0, value));
    }

    public static boolean isUncertain(String label) {
        return UNCERTAIN.equals(label) || "trung gian".equals(label);
    }
}
