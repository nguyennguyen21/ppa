package makko.dev.application.service.ml.dataset;
import makko.dev.application.service.ml.dataset.MetadataConsistencyChecker;

import org.junit.jupiter.api.Test;

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

class MetadataConsistencyCheckerTest {

    @Test
    void checkDetectsMismatch() {
        Map<String, Object> meta = new LinkedHashMap<>();
        meta.put("trainSize", 92);
        Map<String, Object> expected = new LinkedHashMap<>();
        expected.put("trainSize", 141);
        assertFalse(MetadataConsistencyChecker.check(meta, expected).isEmpty());
    }

    @Test
    void checkNullMetadataReturnsInconsistency() {
        assertFalse(MetadataConsistencyChecker.check(null, Map.of("a", 1)).isEmpty());
    }

    @Test
    void groupCountConsistent() {
        assertTrue(MetadataConsistencyChecker.isGroupCountConsistent(3, 176, 3));
        assertFalse(MetadataConsistencyChecker.isGroupCountConsistent(176, 176, 3));
    }
}
