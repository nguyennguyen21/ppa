package makko.dev.application.service.ml.dataset;
import makko.dev.application.service.ml.dataset.MlExportService;
import makko.dev.application.service.ml.dataset.GroupSplitAnalyzer;

import java.util.*;

/**
 * Ho tro xay dung va kiem chung chien luoc chia du lieu theo nhom (M1.3).
 * Khong truy cap database.
 */
public final class GroupSplitAnalyzer {

    private GroupSplitAnalyzer() {}

    /** Thong ke so assignment. */
    public static int countDistinctAssignments(List<Map<String, Object>> records) {
        Set<String> s = new HashSet<>();
        if (records == null) return 0;
        for (Map<String, Object> r : records) s.add(String.valueOf(r.getOrDefault("assignmentId", "")));
        return s.size();
    }

    /** Thong ke Human/AI theo tung assignment. */
    public static Map<String, long[]> labelCountsByAssignment(List<Map<String, Object>> records) {
        Map<String, long[]> out = new LinkedHashMap<>();
        if (records == null) return out;
        for (Map<String, Object> r : records) {
            String a = String.valueOf(r.getOrDefault("assignmentId", ""));
            int label = MlExportService.asInt(r.get("label"), -1);
            long[] c = out.computeIfAbsent(a, k -> new long[2]);
            if (label == 0 || label == 1) c[label]++;
        }
        return out;
    }

    /** Thong ke nguon sinh code theo tung assignment. */
    public static Map<String, Set<String>> generatorsByAssignment(List<Map<String, Object>> records) {
        Map<String, Set<String>> out = new LinkedHashMap<>();
        if (records == null) return out;
        for (Map<String, Object> r : records) {
            String a = String.valueOf(r.getOrDefault("assignmentId", ""));
            String g = String.valueOf(r.getOrDefault("generatorModel", r.getOrDefault("actorType", "")));
            out.computeIfAbsent(a, k -> new LinkedHashSet<>()).add(g);
        }
        return out;
    }

    /** Kiem tra assignment xuat hien o nhieu tap (ro ri). */
    public static boolean hasGroupLeakage(List<Map<String, Object>> train, List<Map<String, Object>> test) {
        Set<String> trainA = new HashSet<>();
        Set<String> testA = new HashSet<>();
        if (train != null) for (Map<String, Object> r : train) trainA.add(String.valueOf(r.getOrDefault("assignmentId", "")));
        if (test != null) for (Map<String, Object> r : test) testA.add(String.valueOf(r.getOrDefault("assignmentId", "")));
        for (String a : trainA) if (testA.contains(a)) return true;
        return false;
    }

    /** Kiem tra actor xuat hien o nhieu tap. */
    public static boolean hasActorLeakage(List<Map<String, Object>> train, List<Map<String, Object>> test) {
        Set<String> trainA = new HashSet<>();
        Set<String> testA = new HashSet<>();
        if (train != null) for (Map<String, Object> r : train) trainA.add(String.valueOf(r.getOrDefault("actorId", "")));
        if (test != null) for (Map<String, Object> r : test) testA.add(String.valueOf(r.getOrDefault("actorId", "")));
        for (String a : trainA) if (testA.contains(a)) return true;
        return false;
    }

    /** Bao cao so luong tung lop, tung assignment, tung nguon AI. */
    public static String report(List<Map<String, Object>> records) {
        StringBuilder sb = new StringBuilder();
        sb.append("total=").append(records == null ? 0 : records.size()).append("\n");
        sb.append("assignments=").append(countDistinctAssignments(records)).append("\n");
        Map<String, long[]> lc = labelCountsByAssignment(records);
        for (Map.Entry<String, long[]> e : lc.entrySet()) {
            sb.append("assignment=").append(e.getKey())
                    .append(" human=").append(e.getValue()[0])
                    .append(" ai=").append(e.getValue()[1]).append("\n");
        }
        return sb.toString();
    }
}
