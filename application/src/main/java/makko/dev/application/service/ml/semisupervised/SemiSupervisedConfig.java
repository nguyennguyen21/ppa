package makko.dev.application.service.ml.semisupervised;

/**
 * Cau hinh cho pipeline Semi-supervised Learning.
 *
 * <p>Khong thay doi DB, khong ghi de nhãn that. Chi su dung du lieu chua nhan
 * thong qua pseudo-label co do tin cay cao.</p>
 */
public record SemiSupervisedConfig(
        /** Nguong do tin cay toi thieu de chap nhan pseudo-label (doi xung: probAi >= thr hoac probAi <= 1-thr). */
        double confidenceThreshold,
        /** Trong so (weight) cua pseudo-labeled sample khi train model semi-supervised (0..1). */
        double pseudoWeight,
        /** So cay RandomForest cho model baseline/semi. */
        int trees,
        /** Seed cho reproducibility. */
        int seed,
        /** So cay cua model baseline so sanh (Pipeline 1). */
        int baselineTrees
) {
    public static SemiSupervisedConfig defaults() {
        return new SemiSupervisedConfig(0.90, 0.5, 300, 42, 100);
    }

    public SemiSupervisedConfig {
        if (confidenceThreshold < 0.5 || confidenceThreshold > 1.0) {
            throw new IllegalArgumentException("confidenceThreshold must be in [0.5,1.0]");
        }
        if (pseudoWeight < 0.0 || pseudoWeight > 1.0) {
            throw new IllegalArgumentException("pseudoWeight must be in [0,1]");
        }
        if (trees <= 0 || baselineTrees <= 0) {
            throw new IllegalArgumentException("trees must be > 0");
        }
    }
}
