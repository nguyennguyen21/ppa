package makko.dev.application.service.ml.semisupervised;

/**
 * Cac chi so danh gia cho mot model (Precision/Recall/F1/FPR/AUC).
 * Chi danh gia tren tap co nhan that (test set), khong bao gio chua pseudo-label.
 */
public record EvaluationMetrics(
        double accuracy,
        double precisionMacro,
        double recallMacro,
        double f1Macro,
        double fpr,
        double auc,
        int truePositive,
        int falsePositive,
        int trueNegative,
        int falseNegative,
        int supportAi,
        int supportHuman,
        int total,
        int uncertainCount
) {
    public static EvaluationMetrics empty() {
        return new EvaluationMetrics(0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
    }
}
