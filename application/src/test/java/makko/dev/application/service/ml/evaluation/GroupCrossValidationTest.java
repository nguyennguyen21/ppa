package makko.dev.application.service.ml.evaluation;
import makko.dev.application.service.ml.model.WekaClassificationService;

import org.junit.jupiter.api.Test;

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

class GroupCrossValidationTest {

    @Test
    void groupCrossValidationRuns() {
        WekaClassificationService svc = new WekaClassificationService("ml/x.weka", 30);
        List<WekaClassificationService.TrainingSample> samples = new ArrayList<>();
        int[] groups = new int[20];
        for (int i = 0; i < 20; i++) {
            int label = i % 2;
            double[] f = new double[]{i % 2 == 0 ? 0.1 : 0.9};
            samples.add(new WekaClassificationService.TrainingSample(label, f));
            groups[i] = i / 4; // 5 groups
        }
        String[] names = new String[]{"f1"};
        String res = svc.crossValidateGrouped(samples, groups, names, 3);
        assertNotNull(res);
        assertTrue(res.startsWith("GroupCV"));
        assertFalse(res.contains("no valid fold"), "GroupCV should have valid folds: " + res);
        assertFalse(res.contains("not enough groups"), "GroupCV should have enough groups: " + res);
    }

    @Test
    void groupCrossValidationRejectsMismatchedGroups() {
        WekaClassificationService svc = new WekaClassificationService("ml/x.weka", 30);
        List<WekaClassificationService.TrainingSample> samples = List.of(
                new WekaClassificationService.TrainingSample(0, new double[]{0.1})
        );
        String res = svc.crossValidateGrouped(samples, new int[0], new String[]{"f1"}, 3);
        assertTrue(res.contains("invalid input"));
    }
}
