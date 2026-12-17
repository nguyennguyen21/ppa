package makko.dev.presentation.config;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ModelDatasetSyncCheckerTest {

    @Test
    void usesNestedDatasetBlockWhenPresent() {
        String model = "{\"trainSize\":6753,\"dataset\":{\"trainSize\":205,\"testSize\":34,"
                + "\"groupCount\":4},\"testSize\":1379}";

        String section = ModelDatasetSyncChecker.datasetSection(model);

        assertTrue(section.contains("\"trainSize\":205"));
        assertTrue(section.contains("\"testSize\":34"));
        assertTrue(section.contains("\"groupCount\":4"));
        assertFalse(section.contains("6753"));
    }

    @Test
    void fallsBackToWholeTextWhenNoNestedBlock() {
        String model = "{\"trainSize\":205,\"testSize\":34}";

        assertEquals(model, ModelDatasetSyncChecker.datasetSection(model));
    }
}
