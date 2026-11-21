package makko.dev.application.service.ml.evaluation;
import makko.dev.application.service.ml.evaluation.GroupFoldAssigner;

import java.util.*;

/**
 * Phan bo nhom (assignment) vao cac fold co can bang nhan (M3 / Group CV).
 * Khong truy cap database.
 */
public final class GroupFoldAssigner {

    private GroupFoldAssigner() {}

    /**
     * Gan moi nhom vao mot fold sao cho moi fold co ca hai lop (neu co the)
     * va so luong mau can bang.
     */
    public static Map<String, Integer> assign(Map<String, List<Integer>> groupLabels, int folds) {
        Map<String, Integer> result = new LinkedHashMap<>();
        if (groupLabels == null || groupLabels.isEmpty() || folds < 2) return result;

        int safeFolds = Math.min(folds, groupLabels.size());
        List<String> groups = new ArrayList<>(groupLabels.keySet());
        groups.sort((a, b) -> Integer.compare(groupLabels.get(b).size(), groupLabels.get(a).size()));

        int[] foldSize = new int[safeFolds];
        int[][] foldLabels = new int[safeFolds][2];

        for (String g : groups) {
            List<Integer> labels = groupLabels.get(g);
            int cnt0 = 0, cnt1 = 0;
            for (int l : labels) { if (l == 0) cnt0++; else if (l == 1) cnt1++; }

            int bestFold = 0;
            double bestCost = Double.MAX_VALUE;
            for (int f = 0; f < safeFolds; f++) {
                double sizeCost = foldSize[f];
                double labelCost = 0;
                if (cnt0 > 0 && foldLabels[f][0] == 0) labelCost -= 50;
                if (cnt1 > 0 && foldLabels[f][1] == 0) labelCost -= 50;
                double cost = sizeCost + labelCost;
                if (cost < bestCost) { bestCost = cost; bestFold = f; }
            }
            result.put(g, bestFold);
            foldSize[bestFold] += labels.size();
            foldLabels[bestFold][0] += cnt0;
            foldLabels[bestFold][1] += cnt1;
        }

        // Repair: ensure each fold has both classes if possible.
        boolean changed = true;
        int guard = 0;
        while (changed && guard++ < 100) {
            changed = false;
            for (int f = 0; f < safeFolds; f++) {
                if (foldLabels[f][0] > 0 && foldLabels[f][1] > 0) continue;
                // find a group in another fold that can provide missing class
                int missing = foldLabels[f][0] == 0 ? 0 : 1;
                for (String g : groups) {
                    if (result.get(g) == f) continue;
                    int other = result.get(g);
                    // check group has missing class
                    int gCnt = 0;
                    for (int l : groupLabels.get(g)) if (l == missing) gCnt++;
                    if (gCnt == 0) continue;
                    // check other fold still has both classes after removal
                    int other0 = foldLabels[other][0];
                    int other1 = foldLabels[other][1];
                    int g0 = 0, g1 = 0;
                    for (int l : groupLabels.get(g)) { if (l == 0) g0++; else if (l == 1) g1++; }
                    if (other0 - g0 <= 0 && missing == 0) continue;
                    if (other1 - g1 <= 0 && missing == 1) continue;
                    // move group
                    result.put(g, f);
                    foldSize[other] -= groupLabels.get(g).size();
                    foldSize[f] += groupLabels.get(g).size();
                    foldLabels[other][0] -= g0;
                    foldLabels[other][1] -= g1;
                    foldLabels[f][0] += g0;
                    foldLabels[f][1] += g1;
                    changed = true;
                    break;
                }
            }
        }
        return result;
    }

    public static boolean allFoldsHaveBothClasses(Map<String, Integer> assignment,
                                                   Map<String, List<Integer>> groupLabels, int folds) {
        int[][] counts = new int[folds][2];
        for (Map.Entry<String, Integer> e : assignment.entrySet()) {
            for (int l : groupLabels.get(e.getKey())) {
                if (l == 0 || l == 1) counts[e.getValue()][l]++;
            }
        }
        for (int f = 0; f < folds; f++) {
            if (counts[f][0] == 0 || counts[f][1] == 0) return false;
        }
        return true;
    }
}
