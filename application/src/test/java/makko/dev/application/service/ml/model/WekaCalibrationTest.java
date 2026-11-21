package makko.dev.application.service.ml.model;
import makko.dev.application.service.ml.model.WekaClassificationService;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class WekaCalibrationTest {

    @Test
    void calibrateThresholdEmptyReturnsCurrent() throws Exception {
        WekaClassificationService svc = new WekaClassificationService("ml/x.weka", 30);
        // train minimal
        List<WekaClassificationService.TrainingSample> samples = new ArrayList<>();
        samples.add(new WekaClassificationService.TrainingSample(0, new double[]{0.1}));
        samples.add(new WekaClassificationService.TrainingSample(1, new double[]{0.9}));
        svc.train(samples, new String[]{"f1"});
        double before = svc.getAiThreshold();
        double after = svc.calibrateThreshold(List.of());
        assertEquals(before, after, 1e-9);
    }

    @Test
    void calibrateThresholdByFprSingleClassReturnsCurrent() throws Exception {
        WekaClassificationService svc = new WekaClassificationService("ml/x.weka", 30);
        List<WekaClassificationService.TrainingSample> samples = new ArrayList<>();
        samples.add(new WekaClassificationService.TrainingSample(0, new double[]{0.1}));
        samples.add(new WekaClassificationService.TrainingSample(1, new double[]{0.9}));
        svc.train(samples, new String[]{"f1"});
        double before = svc.getAiThreshold();
        List<WekaClassificationService.TrainingSample> val = new ArrayList<>();
        val.add(new WekaClassificationService.TrainingSample(0, new double[]{0.2}));
        val.add(new WekaClassificationService.TrainingSample(0, new double[]{0.3}));
        double after = svc.calibrateThresholdByFpr(val, 0.05);
        assertEquals(before, after, 1e-9);
    }
}
