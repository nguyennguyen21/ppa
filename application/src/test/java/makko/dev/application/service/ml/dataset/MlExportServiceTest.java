package makko.dev.application.service.ml.dataset;
import makko.dev.application.service.ml.dataset.MlExportService;

import org.junit.jupiter.api.Test;

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

class MlExportServiceTest {

    @Test
    void normalizeForHashRemovesTrailingSpacesAndBlankLines() {
        String code = "int main() {  \r\n\r\n    return 0;   \r\n}\r\n\r\n";
        String normalized = MlExportService.normalizeForHash(code);
        assertFalse(normalized.contains("\r"));
        assertFalse(normalized.endsWith("\n\n"));
    }

    @Test
    void dedupeKeepsConflictingLabelsSeparate() {
        Map<String, Object> r1 = new LinkedHashMap<>();
        r1.put("codeId", 1);
        r1.put("label", 0);
        r1.put("contentHash", "abc");
        Map<String, Object> r2 = new LinkedHashMap<>();
        r2.put("codeId", 2);
        r2.put("label", 1);
        r2.put("contentHash", "abc");
        List<Map<String, Object>> out = MlExportService.dedupe(List.of(r1, r2));
        assertEquals(2, out.size());
    }

    @Test
    void dedupeRemovesExactDuplicateSameLabel() {
        Map<String, Object> r1 = new LinkedHashMap<>();
        r1.put("codeId", 1);
        r1.put("label", 0);
        r1.put("contentHash", "abc");
        Map<String, Object> r2 = new LinkedHashMap<>();
        r2.put("codeId", 2);
        r2.put("label", 0);
        r2.put("contentHash", "abc");
        List<Map<String, Object>> out = MlExportService.dedupe(List.of(r1, r2));
        assertEquals(1, out.size());
    }

    @Test
    void splitByGroupKeepsAssignmentTogether() {
        List<Map<String, Object>> records = new ArrayList<>();
        for (int i = 0; i < 4; i++) {
            Map<String, Object> r = new LinkedHashMap<>();
            r.put("codeId", i);
            r.put("assignmentId", "A" + (i < 2 ? 1 : 2));
            r.put("label", i % 2);
            records.add(r);
        }
        MlExportService.Split split = MlExportService.splitByGroup(records, 0.3);
        // assignment A1 must be entirely in one split
        Set<String> trainAssign = new HashSet<>();
        Set<String> testAssign = new HashSet<>();
        for (Map<String, Object> r : split.train()) trainAssign.add(String.valueOf(r.get("assignmentId")));
        for (Map<String, Object> r : split.test()) testAssign.add(String.valueOf(r.get("assignmentId")));
        for (String a : trainAssign) {
            assertFalse(testAssign.contains(a), "assignment leaked: " + a);
        }
    }
    @Test
    void splitByGroupExplainsLabelCountsWhenAssignmentsCannotFormValidSplit() {
        List<Map<String, Object>> records = new ArrayList<>();
        Map<String, Object> human = new LinkedHashMap<>();
        human.put("codeId", 1);
        human.put("assignmentId", "ASSIGNMENT_HUMAN_ONLY");
        human.put("label", 0);
        records.add(human);
        Map<String, Object> ai = new LinkedHashMap<>();
        ai.put("codeId", 2);
        ai.put("assignmentId", "ASSIGNMENT_AI_ONLY");
        ai.put("label", 1);
        records.add(ai);
        IllegalStateException error = assertThrows(IllegalStateException.class,
                () -> MlExportService.splitByGroup(records, 0.2));
        assertTrue(error.getMessage().contains("ASSIGNMENT_HUMAN_ONLY{Human=1, AI=0}"));
        assertTrue(error.getMessage().contains("ASSIGNMENT_AI_ONLY{Human=0, AI=1}"));
        assertTrue(error.getMessage().contains("không chia ngẫu nhiên từng snippet"));
    }
}
