package makko.dev.application.service.ml.evaluation;
import makko.dev.application.service.ml.evaluation.GeneralizationEvaluator;

import org.junit.jupiter.api.Test;

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

class GeneralizationEvaluatorTest {

    @Test
    void overallAccuracy() {
        List<Integer> a = List.of(0,1,1);
        List<Integer> p = List.of(0,1,0);
        assertEquals(2.0/3.0, GeneralizationEvaluator.overallAccuracy(a, p), 1e-9);
    }

    @Test
    void byGroup() {
        List<String> groups = List.of("gpt","gpt","claude");
        List<Integer> actual = List.of(0,1,1);
        List<Integer> pred = List.of(0,1,0);
        List<GeneralizationEvaluator.GroupResult> r = GeneralizationEvaluator.evaluateByGroup(groups, actual, pred);
        assertEquals(2, r.size());
    }
}
