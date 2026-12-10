package makko.dev.application.service.ml.semisupervised;

import makko.dev.application.service.ml.model.WekaClassificationService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;

/**
 * Huấn luyện model semi-supervised:
 *  - baseline: chi hoc du lieu co nhan that (Pipeline 1).
 *  - semi: hoc du lieu co nhan + pseudo-labeled (trong so thap hon cho pseudo).
 *
 * Khong cham DB, khong ghi de model chinh.
 */
public class SemiSupervisedTrainer {

    private static final Logger log = LoggerFactory.getLogger(SemiSupervisedTrainer.class);

    public RfModel trainBaseline(List<WekaClassificationService.TrainingSample> labeled,
                                 int trees, int seed, String[] featureNames) throws Exception {
        RfModel m = new RfModel(trees, seed);
        m.setFeatureNames(featureNames);
        m.train(labeled);
        return m;
    }

    public RfModel trainSemi(List<WekaClassificationService.TrainingSample> labeled,
                             List<WekaClassificationService.TrainingSample> pseudo,
                             double pseudoWeight,
                             int trees, int seed, String[] featureNames) throws Exception {
        List<WekaClassificationService.TrainingSample> combined = new ArrayList<>();
        List<Double> weights = new ArrayList<>();
        if (labeled != null) {
            for (WekaClassificationService.TrainingSample s : labeled) {
                combined.add(s);
                weights.add(1.0);
            }
        }
        if (pseudo != null) {
            for (WekaClassificationService.TrainingSample s : pseudo) {
                combined.add(s);
                weights.add(Math.max(0.0, Math.min(1.0, pseudoWeight)));
            }
        }
        if (combined.isEmpty()) {
            throw new IllegalArgumentException("Khong co mau de train semi-supervised");
        }
        double[] w = new double[weights.size()];
        for (int i = 0; i < w.length; i++) w[i] = weights.get(i);
        RfModel m = new RfModel(trees, seed);
        m.setFeatureNames(featureNames);
        m.train(combined, w);
        log.info("Semi model trained: labeled={}, pseudo={}, total={}, pseudoWeight={}",
                labeled == null ? 0 : labeled.size(),
                pseudo == null ? 0 : pseudo.size(),
                combined.size(), pseudoWeight);
        return m;
    }
}
