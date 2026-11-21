package makko.dev.application.service.ml.evaluation;
import makko.dev.application.service.ml.evaluation.AblationStudy;

import java.util.*;

/**
 * Ablation Study (M4.1): danh gia tung nhom dac trung bang cach loai bo.
 * Khong truy cap database; can mot ham danh gia (Evaluator) do nguoi goi cung cap.
 */
public final class AblationStudy {

    @FunctionalInterface
    public interface Evaluator {
        /** Tra ve metric (vd. F1) cho danh sach feature duoc cung cap. */
        double evaluate(List<String> features);
    }

    public static class Result {
        public String removedGroup;
        public double metricWithAll;
        public double metricWithout;
        public double drop;
    }

    private AblationStudy() {}

    /**
     * Loai bo tung nhom feature va so sanh metric.
     *
     * @param allFeatures   danh sach tat ca feature
     * @param groups        map: ten nhom -> danh sach feature thuoc nhom
     * @param evaluator     ham danh gia
     */
    public static List<Result> run(List<String> allFeatures, Map<String, List<String>> groups, Evaluator evaluator) {
        List<Result> out = new ArrayList<>();
        if (allFeatures == null || groups == null || evaluator == null) return out;
        double base = evaluator.evaluate(allFeatures);
        for (Map.Entry<String, List<String>> e : groups.entrySet()) {
            Set<String> removed = new HashSet<>(e.getValue());
            List<String> subset = new ArrayList<>();
            for (String f : allFeatures) if (!removed.contains(f)) subset.add(f);
            double m = evaluator.evaluate(subset);
            Result r = new Result();
            r.removedGroup = e.getKey();
            r.metricWithAll = base;
            r.metricWithout = m;
            r.drop = base - m;
            out.add(r);
        }
        out.sort((a, b) -> Double.compare(b.drop, a.drop));
        return out;
    }
}
