package makko.dev.application.service.ml.dataset;
import makko.dev.application.service.ml.feature.MlFeatureVectorBuilder;
import makko.dev.application.service.ml.dataset.MlExportService;

import org.junit.jupiter.api.Test;

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

class MlExportServiceValidationTest {

    private Map<String, Object> rec(int codeId, String assignment, int label, String hash) {
        Map<String, Object> r = new LinkedHashMap<>();
        r.put("codeId", codeId);
        r.put("assignmentId", assignment);
        r.put("label", label);
        r.put("contentHash", hash);
        Map<String, Double> features = new LinkedHashMap<>();
        for (String name : MlFeatureVectorBuilder.FULL_FEATURE_NAMES) features.put(name, 1.0);
        r.put("features", features);
        return r;
    }

    @Test
    void splitByGroupKeepsEachAssignmentInOneSplit() {
        List<Map<String, Object>> records = new ArrayList<>();
        records.add(rec(1, "A", 0, "h1"));
        records.add(rec(2, "A", 1, "a1"));
        records.add(rec(3, "B", 0, "h2"));
        records.add(rec(4, "B", 1, "a2"));
        records.add(rec(5, "C", 0, "h3"));
        records.add(rec(6, "C", 1, "a3"));
        MlExportService.Split split = MlExportService.splitByGroup(records, 0.33);
        Set<String> trainA = new HashSet<>();
        Set<String> testA = new HashSet<>();
        for (Map<String, Object> r : split.train()) trainA.add(String.valueOf(r.get("assignmentId")));
        for (Map<String, Object> r : split.test()) testA.add(String.valueOf(r.get("assignmentId")));
        for (String a : trainA) assertFalse(testA.contains(a));
        assertTrue(MlExportService.countLabel(split.train(), 0) > 0);
        assertTrue(MlExportService.countLabel(split.train(), 1) > 0);
        assertTrue(MlExportService.countLabel(split.test(), 0) > 0);
        assertTrue(MlExportService.countLabel(split.test(), 1) > 0);
    }

    @Test
    void splitByGroupThrowsWhenNotEnoughAssignments() {
        List<Map<String, Object>> records = new ArrayList<>();
        records.add(rec(1, "A", 0, "h1"));
        records.add(rec(2, "A", 1, "a1"));
        assertThrows(IllegalStateException.class, () -> MlExportService.splitByGroup(records, 0.3));
    }

    @Test
    void hasAssignmentLeakageDetectsOverlap() {
        List<Map<String, Object>> train = List.of(rec(1, "A", 0, "h1"));
        List<Map<String, Object>> test = List.of(rec(2, "A", 1, "a1"));
        assertTrue(MlExportService.hasAssignmentLeakage(train, test));
    }

    @Test
    void validateSplitRejectsDuplicateContent() {
        List<Map<String, Object>> train = List.of(rec(1, "A", 0, "dup"));
        List<Map<String, Object>> test = List.of(rec(2, "B", 1, "dup"));
        // ensure both labels in both? adjust: add opposite labels
        // make valid labels
        List<Map<String, Object>> t1 = new ArrayList<>();
        t1.add(rec(1, "A", 0, "dup"));
        t1.add(rec(2, "A", 1, "a1"));
        List<Map<String, Object>> t2 = new ArrayList<>();
        t2.add(rec(3, "B", 0, "h2"));
        t2.add(rec(4, "B", 1, "dup"));
        assertThrows(IllegalStateException.class, () -> MlExportService.validateSplit(t1, t2));
    }

    @Test
    void validateSplitRejectsMissingLabel() {
        List<Map<String, Object>> train = List.of(rec(1, "A", 0, "h1"), rec(2, "A", 0, "h2"));
        List<Map<String, Object>> test = List.of(rec(3, "B", 1, "a1"), rec(4, "B", 1, "a2"));
        assertThrows(IllegalStateException.class, () -> MlExportService.validateSplit(train, test));
    }

    @Test
    void validateSplitAcceptsValidData() {
        List<Map<String, Object>> train = List.of(rec(1, "A", 0, "h1"), rec(2, "A", 1, "a1"));
        List<Map<String, Object>> test = List.of(rec(3, "B", 0, "h2"), rec(4, "B", 1, "a2"));
        assertDoesNotThrow(() -> MlExportService.validateSplit(train, test));
    }

    @Test
    void auditAssignmentsFlagsConfoundingWhenEachAssignmentIsPure() {
        List<Map<String, Object>> records = List.of(
                rec(1, "A", 1, "a1"), rec(2, "A", 1, "a2"),
                rec(3, "B", 0, "h1"), rec(4, "B", 0, "h2"));

        MlExportService.AssignmentAudit audit = MlExportService.auditAssignments(records);

        assertEquals(1.0, audit.assignmentOnlyAuc(), 1e-9);
        assertTrue(audit.confounded());
        assertTrue(audit.rows().stream().allMatch(row -> Boolean.TRUE.equals(row.get("pureLabel"))));
    }

    @Test
    void auditAssignmentsDoesNotFlagMixedAssignments() {
        List<Map<String, Object>> records = List.of(
                rec(1, "A", 1, "a1"), rec(2, "A", 0, "h1"),
                rec(3, "B", 1, "a2"), rec(4, "B", 0, "h2"));

        MlExportService.AssignmentAudit audit = MlExportService.auditAssignments(records);

        assertEquals(0.5, audit.assignmentOnlyAuc(), 1e-9);
        assertFalse(audit.confounded());
        assertTrue(audit.rows().stream().noneMatch(row -> Boolean.TRUE.equals(row.get("pureLabel"))));
    }
}
