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

    @Test
    void stratifiedSplitShufflesWithinClassInsteadOfTakingTail() {
        // 100 mau nhan 0 co feature tang dan 0..99, sap theo thu tu.
        List<WekaClassificationService.TrainingSample> data = new ArrayList<>();
        for (int i = 0; i < 100; i++) {
            data.add(new WekaClassificationService.TrainingSample(0, new double[]{i}));
        }
        SemiSupervisedExperimentService svc = new SemiSupervisedExperimentService();
        var split = svc.stratifiedSplit(data, 0.5);

        assertThat(split.labeled()).hasSize(50);
        assertThat(split.unlabeled()).hasSize(50);
        // Ban cu lay nguyen 50 phan tu cuoi (feature 50..99); sau khi xao tron
        // tap unlabeled phai la tap con ngau nhien, khong trung khop duoi.
        List<Double> unlabeledFeatures = split.unlabeled().stream()
                .map(s -> s.features[0]).sorted().toList();
        List<Double> tail = java.util.stream.IntStream.range(50, 100)
                .mapToObj(i -> (double) i).toList();
        assertThat(unlabeledFeatures).isNotEqualTo(tail);
    }
}
