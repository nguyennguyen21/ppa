package makko.dev.application.service.ml.evaluation;
import makko.dev.application.service.ml.evaluation.CalibrationMetrics;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class CalibrationMetricsTest {

    @Test
    void brierPerfect() {
        double[] probs = {0.0, 1.0};
        int[] labels = {0, 1};
        assertEquals(0.0, CalibrationMetrics.brierScore(probs, labels), 1e-9);
    }

    @Test
    void ecePerfect() {
        double[] probs = {0.0, 1.0};
        int[] labels = {0, 1};
        assertEquals(0.0, CalibrationMetrics.expectedCalibrationError(probs, labels, 5), 1e-9);
    }
}
