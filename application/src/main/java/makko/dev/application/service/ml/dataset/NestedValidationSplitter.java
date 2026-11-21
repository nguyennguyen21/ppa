package makko.dev.application.service.ml.dataset;
import makko.dev.application.service.ml.dataset.NestedValidationSplitter;

import java.util.*;

/**
 * Ho tro tach validation long nhau (M3): tach train thanh fit/validation de
 * Feature Selection va threshold calibration khong dung chung mot tap.
 * Ho tro chia theo nhom assignment de tranh ro ri.
 * Khong truy cap database.
 */
public final class NestedValidationSplitter {

    public static class Split {
        public final List<Integer> fitIndices;
        public final List<Integer> validationIndices;
        public Split(List<Integer> fit, List<Integer> validation) {
            this.fitIndices = fit;
            this.validationIndices = validation;
        }
    }

    private NestedValidationSplitter() {}

    /**
     * Chia indices thanh fit va validation theo ty le, co the stratify theo nhan.
     */
    public static Split split(List<Integer> labels, double validationRatio, boolean stratify, long seed) {
        List<Integer> all = new ArrayList<>();
        for (int i = 0; i < labels.size(); i++) all.add(i);
        List<Integer> fit = new ArrayList<>();
        List<Integer> val = new ArrayList<>();

        if (!stratify) {
            Collections.shuffle(all, new Random(seed));
            int nVal = Math.max(1, (int) Math.round(all.size() * validationRatio));
            for (int i = 0; i < all.size(); i++) {
                if (i < nVal) val.add(all.get(i));
                else fit.add(all.get(i));
            }
            return new Split(fit, val);
        }

        Map<Integer, List<Integer>> byLabel = new HashMap<>();
        for (int idx : all) {
            int l = labels.get(idx);
            byLabel.computeIfAbsent(l, k -> new ArrayList<>()).add(idx);
        }
        Random rnd = new Random(seed);
        for (Map.Entry<Integer, List<Integer>> e : byLabel.entrySet()) {
            List<Integer> idxs = new ArrayList<>(e.getValue());
            Collections.shuffle(idxs, rnd);
            int nVal = Math.max(1, (int) Math.round(idxs.size() * validationRatio));
            for (int i = 0; i < idxs.size(); i++) {
                if (i < nVal) val.add(idxs.get(i));
                else fit.add(idxs.get(i));
            }
        }
        return new Split(fit, val);
    }

    /**
     * Chia theo nhom assignment: cung mot assignment chi nam o mot tap con.
     * @param groups danh sach assignmentId tuong ung voi tung mau (cung do dai)
     * @param validationRatio ty le validation
     * @param seed seed
     */
    public static Split splitByGroup(List<String> groups, double validationRatio, long seed) {
        List<Integer> fit = new ArrayList<>();
        List<Integer> val = new ArrayList<>();
        if (groups == null || groups.isEmpty()) return new Split(fit, val);

        // distinct groups
        List<String> distinct = new ArrayList<>(new LinkedHashSet<>(groups));
        Collections.shuffle(distinct, new Random(seed));
        int targetVal = Math.max(1, (int) Math.round(groups.size() * validationRatio));
        Set<String> valGroups = new LinkedHashSet<>();
        int valCount = 0;
        for (String g : distinct) {
            if (valCount < targetVal) {
                valGroups.add(g);
                // count samples in this group
                for (String gg : groups) if (gg.equals(g)) valCount++;
            }
        }
        for (int i = 0; i < groups.size(); i++) {
            if (valGroups.contains(groups.get(i))) val.add(i);
            else fit.add(i);
        }
        // ensure both non-empty
        if (fit.isEmpty() || val.isEmpty()) {
            throw new IllegalStateException("NestedValidationSplitter: tap con rong.");
        }
        return new Split(fit, val);
    }
}
