package makko.dev.application.service.ml.evaluation;
import makko.dev.application.service.ml.evaluation.FeatureSelectionStability;

import java.util.*;

/**
 * Danh gia tinh on dinh cua Feature Selection qua nhieu lan chia tap (M3.2).
 * Khong truy cap database.
 */
public final class FeatureSelectionStability {

    private FeatureSelectionStability() {}

    /**
     * Kuncheva stability index giua hai danh sach feature.
     * r = |intersection|, n = tong so feature, k = so feature chon.
     * Khoang [-1, 1], cang cao cang on dinh.
     */
    public static double kuncheva(List<String> a, List<String> b, int totalFeatures) {
        if (a == null || b == null || a.isEmpty() || b.isEmpty()) return 0.0;
        Set<String> sa = new HashSet<>(a), sb = new HashSet<>(b);
        int r = 0;
        for (String x : sa) if (sb.contains(x)) r++;
        int k = a.size();
        if (totalFeatures <= k) return 1.0;
        double expected = (double) k * k / totalFeatures;
        double denom = k - expected;
        if (denom == 0) return 1.0;
        return (r - expected) / denom;
    }

    /**
     * On dinh trung binh qua nhieu danh sach feature (pairwise Kuncheva).
     */
    public static double averageStability(List<List<String>> featureSets, int totalFeatures) {
        if (featureSets == null || featureSets.size() < 2) return 1.0;
        double sum = 0.0;
        int pairs = 0;
        for (int i = 0; i < featureSets.size(); i++) {
            for (int j = i + 1; j < featureSets.size(); j++) {
                sum += kuncheva(featureSets.get(i), featureSets.get(j), totalFeatures);
                pairs++;
            }
        }
        return pairs == 0 ? 1.0 : sum / pairs;
    }

    /** Ty le feature xuat hien trong tat ca cac lan chon. */
    public static Map<String, Double> selectionFrequency(List<List<String>> featureSets) {
        Map<String, Integer> counts = new HashMap<>();
        int n = featureSets == null ? 0 : featureSets.size();
        if (n == 0) return new LinkedHashMap<>();
        for (List<String> fs : featureSets) {
            for (String f : fs) counts.merge(f, 1, Integer::sum);
        }
        Map<String, Double> out = new LinkedHashMap<>();
        counts.entrySet().stream()
                .sorted(Map.Entry.<String, Integer>comparingByValue().reversed())
                .forEach(e -> out.put(e.getKey(), (double) e.getValue() / n));
        return out;
    }
}
