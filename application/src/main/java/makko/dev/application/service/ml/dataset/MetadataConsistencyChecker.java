package makko.dev.application.service.ml.dataset;
import makko.dev.application.service.ml.dataset.MetadataConsistencyChecker;

import java.util.*;

/**
 * Kiem tra dong bo metadata mo hinh va Data Card (M1 / P1 #6).
 * Khong truy cap database.
 */
public final class MetadataConsistencyChecker {

    public static class Inconsistency {
        public String field;
        public Object metadataValue;
        public Object expectedValue;
        public String message;
    }

    private MetadataConsistencyChecker() {}

    /**
     * So sanh cac truong trong metadata voi gia tri ky vong.
     * Tra ve danh sach bat dong bo (rong neu dong bo).
     */
    public static List<Inconsistency> check(Map<String, Object> metadata, Map<String, Object> expected) {
        List<Inconsistency> out = new ArrayList<>();
        if (metadata == null) {
            Inconsistency inc = new Inconsistency();
            inc.field = "*";
            inc.message = "Metadata is null";
            out.add(inc);
            return out;
        }
        if (expected == null) {
            Inconsistency inc = new Inconsistency();
            inc.field = "*";
            inc.message = "Expected metadata is null";
            out.add(inc);
            return out;
        }
        for (Map.Entry<String, Object> e : expected.entrySet()) {
            Object mv = metadata.get(e.getKey());
            if (!Objects.equals(mv, e.getValue())) {
                Inconsistency inc = new Inconsistency();
                inc.field = e.getKey();
                inc.metadataValue = mv;
                inc.expectedValue = e.getValue();
                inc.message = "Metadata field '" + e.getKey() + "' mismatch: metadata=" + mv + ", expected=" + e.getValue();
                out.add(inc);
            }
        }
        return out;
    }

    /** groupCount khong duoc bang tong so mau (phan anh so nhom, khong phai so mau). */
    public static boolean isGroupCountConsistent(int groupCount, int totalSamples, int distinctAssignments) {
        if (groupCount <= 0) return false;
        if (groupCount == totalSamples) return false;
        if (distinctAssignments > 0 && groupCount < distinctAssignments) return false;
        return true;
    }
}
