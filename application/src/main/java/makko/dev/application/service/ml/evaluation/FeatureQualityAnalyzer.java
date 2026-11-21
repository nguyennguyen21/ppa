package makko.dev.application.service.ml.evaluation;
import makko.dev.application.service.ml.evaluation.FeatureQualityAnalyzer;

import java.util.*;

/**
 * Kiem tra chat luong 78 dac trung (M1.4): NULL, gia tri 0 bat thuong,
 * phuong sai bang 0, tuong quan cao, dac trung trung y nghia, phu thuoc kich thuoc.
 */
public final class FeatureQualityAnalyzer {

    private FeatureQualityAnalyzer() {}

    public static class FeatureQuality {
        public String name;
        public int nullCount = 0;
        public int zeroCount = 0;
        public double mean = 0.0;
        public double variance = 0.0;
        public double min = Double.MAX_VALUE;
        public double max = -Double.MAX_VALUE;
        public boolean zeroVariance = false;
        public boolean highZeroRatio = false;
    }

    /** Kiem tra mang co gia tri NaN/Infinity. */
    public static boolean hasInvalid(double[] values) {
        if (values == null) return true;
        for (double v : values) {
            if (Double.isNaN(v) || Double.isInfinite(v)) return true;
        }
        return false;
    }

    /** Phuong sai cua mang. */
    public static double variance(double[] values) {
        if (values == null || values.length == 0) return 0.0;
        double mean = 0.0;
        for (double v : values) mean += v;
        mean /= values.length;
        double sum = 0.0;
        for (double v : values) sum += (v - mean) * (v - mean);
        return sum / values.length;
    }

    /** Tuong quan Pearson giua hai mang. */
    public static double correlation(double[] a, double[] b) {
        if (a == null || b == null) return 0.0;
        int n = Math.min(a.length, b.length);
        if (n == 0) return 0.0;
        double ma = 0, mb = 0;
        for (int i = 0; i < n; i++) { ma += a[i]; mb += b[i]; }
        ma /= n; mb /= n;
        double cov = 0, va = 0, vb = 0;
        for (int i = 0; i < n; i++) {
            double da = a[i] - ma, db = b[i] - mb;
            cov += da * db;
            va += da * da;
            vb += db * db;
        }
        if (va == 0 || vb == 0) return 0.0;
        return cov / Math.sqrt(va * vb);
    }

    /** Phan tich chat luong mot dac trung. */
    public static FeatureQuality analyze(String name, double[] values) {
        FeatureQuality q = new FeatureQuality();
        q.name = name;
        if (values == null || values.length == 0) {
            q.zeroVariance = true;
            return q;
        }
        int nulls = 0, zeros = 0;
        double sum = 0;
        for (double v : values) {
            if (Double.isNaN(v)) nulls++;
            if (v == 0.0) zeros++;
            if (v < q.min) q.min = v;
            if (v > q.max) q.max = v;
            sum += (Double.isNaN(v) ? 0 : v);
        }
        q.nullCount = nulls;
        q.zeroCount = zeros;
        q.mean = sum / values.length;
        q.variance = variance(values);
        q.zeroVariance = q.variance == 0.0;
        q.highZeroRatio = (double) zeros / values.length > 0.9;
        return q;
    }

    /** Loc danh sach dac trung co phuong sai bang 0. */
    public static List<String> zeroVarianceFeatures(Map<String, double[]> featureColumns) {
        List<String> out = new ArrayList<>();
        if (featureColumns == null) return out;
        for (Map.Entry<String, double[]> e : featureColumns.entrySet()) {
            if (variance(e.getValue()) == 0.0) out.add(e.getKey());
        }
        return out;
    }

    /** Loc cap dac trung tuong quan qua cao (|r| >= threshold). */
    public static List<String[]> highlyCorrelated(Map<String, double[]> featureColumns, double threshold) {
        List<String[]> out = new ArrayList<>();
        if (featureColumns == null) return out;
        List<String> names = new ArrayList<>(featureColumns.keySet());
        for (int i = 0; i < names.size(); i++) {
            for (int j = i + 1; j < names.size(); j++) {
                double r = Math.abs(correlation(featureColumns.get(names.get(i)), featureColumns.get(names.get(j))));
                if (r >= threshold) out.add(new String[] { names.get(i), names.get(j), String.valueOf(r) });
            }
        }
        return out;
    }
}
