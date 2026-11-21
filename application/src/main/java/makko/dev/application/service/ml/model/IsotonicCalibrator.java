package makko.dev.application.service.ml.model;
import makko.dev.application.service.ml.model.IsotonicCalibrator;

import java.util.*;

/**
 * Isotonic Regression (M3.4): hieu chuan don dieu (non-decreasing).
 * Su dung thuat toan Pool Adjacent Violators (PAV).
 */
public class IsotonicCalibrator {

    private double[] xs = new double[0];
    private double[] ys = new double[0];
    private boolean fitted = false;

    public IsotonicCalibrator() {}

    public void fit(double[] scores, int[] labels) {
        if (scores == null || labels == null || scores.length == 0) return;
        int n = Math.min(scores.length, labels.length);
        // Sap xep theo score tang dan.
        Integer[] idx = new Integer[n];
        for (int i = 0; i < n; i++) idx[i] = i;
        Arrays.sort(idx, (a, b) -> Double.compare(scores[a], scores[b]));

        double[] xSorted = new double[n];
        double[] ySorted = new double[n];
        for (int i = 0; i < n; i++) {
            xSorted[i] = scores[idx[i]];
            ySorted[i] = labels[idx[i]];
        }

        // PAV
        List<double[]> blocks = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            blocks.add(new double[] { xSorted[i], ySorted[i], 1.0 }); // x, ySum, count
            while (blocks.size() >= 2) {
                double[] last = blocks.get(blocks.size() - 1);
                double[] prev = blocks.get(blocks.size() - 2);
                double meanPrev = prev[1] / prev[2];
                double meanLast = last[1] / last[2];
                if (meanPrev <= meanLast) break;
                // merge
                double[] merged = new double[] { prev[0], prev[1] + last[1], prev[2] + last[2] };
                blocks.remove(blocks.size() - 1);
                blocks.remove(blocks.size() - 1);
                blocks.add(merged);
            }
        }

        int m = blocks.size();
        xs = new double[m];
        ys = new double[m];
        for (int i = 0; i < m; i++) {
            xs[i] = blocks.get(i)[0];
            ys[i] = blocks.get(i)[1] / blocks.get(i)[2];
        }
        fitted = true;
    }

    public double calibrate(double rawScore) {
        if (!fitted || xs.length == 0) return clamp(rawScore);
        if (rawScore <= xs[0]) return clamp(ys[0]);
        if (rawScore >= xs[xs.length - 1]) return clamp(ys[ys.length - 1]);
        // linear interpolation
        for (int i = 0; i < xs.length - 1; i++) {
            if (rawScore >= xs[i] && rawScore <= xs[i + 1]) {
                double t = (rawScore - xs[i]) / (xs[i + 1] - xs[i]);
                return clamp(ys[i] + t * (ys[i + 1] - ys[i]));
            }
        }
        return clamp(ys[ys.length - 1]);
    }

    public boolean isFitted() { return fitted; }

    private static double clamp(double v) {
        if (Double.isNaN(v) || Double.isInfinite(v)) return 0.5;
        return Math.max(0.0, Math.min(1.0, v));
    }
}
