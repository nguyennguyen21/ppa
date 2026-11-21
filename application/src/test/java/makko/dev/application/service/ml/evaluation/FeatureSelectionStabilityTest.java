package makko.dev.application.service.ml.evaluation;
import makko.dev.application.service.ml.evaluation.FeatureSelectionStability;

import org.junit.jupiter.api.Test;

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

class FeatureSelectionStabilityTest {

    @Test
    void kunchevaPerfectOverlap() {
        List<String> a = List.of("f1","f2");
        List<String> b = List.of("f1","f2");
        assertEquals(1.0, FeatureSelectionStability.kuncheva(a, b, 10), 1e-9);
    }

    @Test
    void selectionFrequencyCounts() {
        List<List<String>> sets = List.of(List.of("f1","f2"), List.of("f1","f3"));
        Map<String, Double> freq = FeatureSelectionStability.selectionFrequency(sets);
        assertEquals(1.0, freq.get("f1"));
        assertEquals(0.5, freq.get("f2"));
    }
}
