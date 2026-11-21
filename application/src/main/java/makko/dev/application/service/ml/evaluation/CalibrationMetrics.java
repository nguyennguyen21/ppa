package makko.dev.application.service.ml.evaluation;
import makko.dev.application.service.ml.evaluation.CalibrationMetrics;

import java.util.*;

/**
 * Danh gia chat luong hieu chuan xac suat (M3.4): Brier score, ECE.
 * Khong truy cap database.
 */
public final class CalibrationMetrics {

    private CalibrationMetrics() {}

    /** Brier score: MSE giua xac suat du doan va nhan thuc te. */
    public static double brierScore(double[] probs, int[] labels) {
        if (probs == null || labels == null) return Double.NaN;
        int n = Math.min(probs.length, labels.length);
        if (n == 0) return Double.NaN;
        double sum = 0.0;
        for (int i = 0; i < n; i++) {
            double p = clamp(probs[i]);
            double y = labels[i] == 1 ? 1.0 : 0.0;
            sum += (p - y) * (p - y);
        }
        return sum / n;
    }

    /** Expected Calibration Error (ECE) voi numBins bins. */
    public static double expectedCalibrationError(double[] probs, int[] labels, int numBins) {
        if (probs == null || labels == null || numBins <= 0) return Double.NaN;
        int n = Math.min(probs.length, labels.length);
        if (n == 0) return Double.NaN;
        double[] binSumP = new double[numBins];
        double[] binSumY = new double[numBins];
        int[] binCount = new int[numBins];
        for (int i = 0; i < n; i++) {
            double p = clamp(probs[i]);
            int bin = Math.min(numBins - 1, (int) (p * numBins));
            binSumP[bin] += p;
            binSumY[bin] += (labels[i] == 1 ? 1.0 : 0.0);
            binCount[bin]++;
        }
        double ece = 0.0;
        for (int b = 0; b < numBins; b++) {
            if (binCount[b] == 0) continue;
            double avgP = binSumP[b] / binCount[b];
            double avgY = binSumY[b] / binCount[b];
            ece += (double) binCount[b] / n * Math.abs(avgP - avgY);
        }
        return ece;
    }

    private static double clamp(double v) {
        if (Double.isNaN(v) || Double.isInfinite(v)) return 0.5;
        return Math.max(0.0, Math.min(1.0, v));
    }
}
