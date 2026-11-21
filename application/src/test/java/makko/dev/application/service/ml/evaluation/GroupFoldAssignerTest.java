package makko.dev.application.service.ml.evaluation;
import makko.dev.application.service.ml.evaluation.GroupFoldAssigner;

import org.junit.jupiter.api.Test;

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

class GroupFoldAssignerTest {

    @Test
    void assignKeepsAllFoldsWhenPossible() {
        Map<String, List<Integer>> g = new LinkedHashMap<>();
        g.put("A", Arrays.asList(0,0,1,1));
        g.put("B", Arrays.asList(0,1));
        g.put("C", Arrays.asList(0,1));
        Map<String, Integer> a = GroupFoldAssigner.assign(g, 3);
        assertTrue(GroupFoldAssigner.allFoldsHaveBothClasses(a, g, 3));
    }
}
