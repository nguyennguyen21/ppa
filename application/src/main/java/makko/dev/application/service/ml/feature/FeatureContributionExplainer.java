package makko.dev.application.service.ml.feature;
import makko.dev.application.service.ml.feature.FeatureContributionExplainer;

import java.util.*;

/**
 * Giai thich mo hinh theo tung mau (M4.4): dong gop cua tung dac trung.
 * Khong phai bang chung chac chan ve tac gia, chi la tin hieu mo hinh su dung.
 */
public final class FeatureContributionExplainer {

    public static class Contribution {
        public String feature;
        public double value;
        public double baseline;
        public double weight;
        public double contribution;
        public String direction; // "tang nghi van AI" / "giam nghi van AI"
    }

    private FeatureContributionExplainer() {}

    /**
     * Tinh dong gop tung dac trung cho mot mau.
     *
     * @param sampleValues  gia tri dac trung cua mau
     * @param baselineMeans gia tri trung binh (baseline) cua tung dac trung
     * @param featureNames  ten dac trung
     * @param weights       trong so (importance) cua tung dac trung
     * @return danh sach Contribution sap xep theo |contribution| giam dan
     */
    public static List<Contribution> explain(double[] sampleValues, double[] baselineMeans,
                                             String[] featureNames, double[] weights) {
        List<Contribution> out = new ArrayList<>();
        if (sampleValues == null || featureNames == null) return out;
        int n = Math.min(sampleValues.length, featureNames.length);
        for (int i = 0; i < n; i++) {
            double base = (baselineMeans != null && i < baselineMeans.length) ? baselineMeans[i] : 0.0;
            double w = (weights != null && i < weights.length) ? weights[i] : 1.0;
            Contribution c = new Contribution();
            c.feature = featureNames[i];
            c.value = sampleValues[i];
            c.baseline = base;
            c.weight = w;
            c.contribution = (sampleValues[i] - base) * w;
            c.direction = c.contribution >= 0 ? "tang nghi van AI" : "giam nghi van AI";
            out.add(c);
        }
        out.sort((a, b) -> Double.compare(Math.abs(b.contribution), Math.abs(a.contribution)));
        return out;
    }

    /** Top-k dac trung dong gop nhieu nhat. */
    public static List<Contribution> topK(List<Contribution> contributions, int k) {
        if (contributions == null) return new ArrayList<>();
        int end = Math.min(k, contributions.size());
        return new ArrayList<>(contributions.subList(0, end));
    }
}
