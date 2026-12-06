package makko.dev.application.service.ml.semisupervised;

import makko.dev.application.service.ml.model.WekaClassificationService;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class SemiSupervisedExperimentServiceTest {

    private static List<WekaClassificationService.TrainingSample> makeData(int n, long seed) {
        java.util.Random rnd = new java.util.Random(seed);
        List<WekaClassificationService.TrainingSample> out = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            double x = rnd.nextDouble();
            int label = x > 0.5 ? 1 : 0;
            double f = x + (rnd.nextDouble() - 0.5) * 0.05;
            out.add(new WekaClassificationService.TrainingSample(label, new double[]{f}));
        }
        return out;
    }

    @Test
    void runsAllScenariosAndReturnsMetrics() throws Exception {
        List<WekaClassificationService.TrainingSample> all = makeData(240, 1L);
        int split = 200;
        List<WekaClassificationService.TrainingSample> train = new ArrayList<>(all.subList(0, split));
        List<WekaClassificationService.TrainingSample> test = new ArrayList<>(all.subList(split, all.size()));

        List<double[]> unlabeled = new ArrayList<>();
        for (int i = 0; i < 30; i++) unlabeled.add(new double[]{Math.random()});

        SemiSupervisedExperimentService svc = new SemiSupervisedExperimentService();
        String[] features = {"f0"};
        List<ScenarioResult> res = svc.run(train, unlabeled, test, features,
                List.of(1.0, 0.5, 0.25), SemiSupervisedConfig.defaults());

        assertThat(res).hasSize(3);
        for (ScenarioResult r : res) {
            assertThat(r.labeledCount()).isGreaterThan(0);
            assertThat(r.baseline()).isNotNull();
            assertThat(r.semiSupervised()).isNotNull();
            assertThat(r.baseline().f1Macro()).isFinite();
            assertThat(r.semiSupervised().f1Macro()).isFinite();
            assertThat(r.baseline().fpr()).isBetween(0.0, 1.0);
        }
        assertThat(res.get(0).labeledFraction()).isEqualTo(1.0);
    }

    @Test
    void configValidation() {
        org.junit.jupiter.api.Assertions.assertThrows(IllegalArgumentException.class,
                () -> new SemiSupervisedConfig(0.3, 0.5, 10, 1, 10));
    }
}
