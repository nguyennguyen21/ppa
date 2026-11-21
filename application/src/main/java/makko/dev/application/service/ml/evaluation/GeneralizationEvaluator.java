package makko.dev.application.service.ml.evaluation;
import makko.dev.application.service.ml.evaluation.GeneralizationEvaluator;

import java.util.*;

/**
 * Danh gia kha nang tong quat hoa theo nguon sinh code (M4.5).
 * Khong truy cap database.
 */
public final class GeneralizationEvaluator {

    public static class GroupResult {
        public String group;
        public int total;
        public int correct;
        public double accuracy;
        public int tp, fp, tn, fn;
    }

    private GeneralizationEvaluator() {}

    /**
     * Danh gia theo tung nhom (generator/assignment). predictions va actuals phai cung do dai.
     */
    public static List<GroupResult> evaluateByGroup(List<String> groups,
                                                   List<Integer> actuals,
                                                   List<Integer> predictions) {
        List<GroupResult> out = new ArrayList<>();
        if (groups == null || actuals == null || predictions == null) return out;
        int n = Math.min(groups.size(), Math.min(actuals.size(), predictions.size()));
        Map<String, GroupResult> map = new LinkedHashMap<>();
        for (int i = 0; i < n; i++) {
            String g = groups.get(i);
            GroupResult r = map.computeIfAbsent(g, k -> {
                GroupResult x = new GroupResult();
                x.group = k;
                return x;
            });
            r.total++;
            int a = actuals.get(i), p = predictions.get(i);
            if (a == p) r.correct++;
            if (a == 1 && p == 1) r.tp++;
            if (a == 0 && p == 1) r.fp++;
            if (a == 0 && p == 0) r.tn++;
            if (a == 1 && p == 0) r.fn++;
        }
        for (GroupResult r : map.values()) {
            r.accuracy = r.total == 0 ? 0.0 : (double) r.correct / r.total;
            out.add(r);
        }
        return out;
    }

    /** Accuracy tong the. */
    public static double overallAccuracy(List<Integer> actuals, List<Integer> predictions) {
        if (actuals == null || predictions == null) return 0.0;
        int n = Math.min(actuals.size(), predictions.size());
        if (n == 0) return 0.0;
        int c = 0;
        for (int i = 0; i < n; i++) if (Objects.equals(actuals.get(i), predictions.get(i))) c++;
        return (double) c / n;
    }
}
