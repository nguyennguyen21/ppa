package makko.dev.application.service.ml.model;
import makko.dev.application.service.ml.model.PlattCalibrator;

import java.util.*;

/**
 * Platt Scaling (M3.4): hieu chuan xac suat Random Forest bang hoi quy logistic.
 * P(y=1|x) = 1 / (1 + exp(A * f(x) + B)).
 */
public class PlattCalibrator {

    private double A = 0.0;
    private double B = 0.0;
    private boolean fitted = false;

    public PlattCalibrator() {}

    public void fit(double[] scores, int[] labels) {
        fit(toSamples(scores, labels));
    }

    public void fit(List<double[]> samples) {
        if (samples == null || samples.isEmpty()) return;
        // Gradient descent don gian tren log-loss.
        double a = 0.0, b = 0.0;
        double lr = 0.01;
        int epochs = 2000;
        int n = samples.size();
        for (int e = 0; e < epochs; e++) {
            double ga = 0.0, gb = 0.0;
            for (double[] s : samples) {
                double f = s[0];
                int y = (int) s[1];
                double p = 1.0 / (1.0 + Math.exp(a * f + b));
                double err = p - y;
                ga += err * f;
                gb += err;
            }
            a -= lr * ga / n;
            b -= lr * gb / n;
        }
        this.A = a;
        this.B = b;
        this.fitted = true;
    }

    public double calibrate(double rawScore) {
        if (!fitted) return clamp(rawScore);
        double p = 1.0 / (1.0 + Math.exp(A * rawScore + B));
        return clamp(p);
    }

    public double getA() { return A; }
    public double getB() { return B; }
    public boolean isFitted() { return fitted; }

    public static double[] fitAndCalibrate(double[] scores, int[] labels, double[] toCalibrate) {
        PlattCalibrator c = new PlattCalibrator();
        c.fit(scores, labels);
        double[] out = new double[toCalibrate.length];
        for (int i = 0; i < toCalibrate.length; i++) out[i] = c.calibrate(toCalibrate[i]);
        return out;
    }

    private static List<double[]> toSamples(double[] scores, int[] labels) {
        List<double[]> out = new ArrayList<>();
        if (scores == null || labels == null) return out;
        int n = Math.min(scores.length, labels.length);
        for (int i = 0; i < n; i++) out.add(new double[] { scores[i], labels[i] });
        return out;
    }

    private static double clamp(double v) {
        if (Double.isNaN(v) || Double.isInfinite(v)) return 0.5;
        return Math.max(0.0, Math.min(1.0, v));
    }
}
