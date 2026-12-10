package makko.dev.application.service.ml.semisupervised;

/**
 * Ket qua mot kich ban thuc nghiem (vi du 100% / 50% / 25% du lieu co nhan).
 */
public record ScenarioResult(
        double labeledFraction,
        int labeledCount,
        int unlabeledCount,
        int pseudoAccepted,
        int pseudoRejected,
        EvaluationMetrics baseline,
        EvaluationMetrics semiSupervised
) {}
