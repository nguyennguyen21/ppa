package makko.dev.application.service.ml.feature;
import makko.dev.application.service.ml.feature.MlFeatureImportanceService;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.*;

@Service
public class MlFeatureImportanceService {

    private static final Logger log = LoggerFactory.getLogger(MlFeatureImportanceService.class);

    public static class Importance {
        public final String feature;
        public final double score;
        public Importance(String feature, double score) { this.feature = feature; this.score = score; }
    }

    /**
     * Permutation importance (model-agnostic).
     * predictFn: (double[][]) -> double[] (predicted label index)
     * metric: accuracy (higher better). Returns sorted desc.
     */
    public List<Importance> permutationImportance(String[] featureNames,
                                                  double[][] X,
                                                  int[] y,
                                                  PredictFn predictFn,
                                                  int nRepeats) {
        if (X == null || X.length == 0) return new ArrayList<>();
        int vecLen = X[0].length;
        int nFeatures = Math.min(featureNames.length, vecLen);
        if (nFeatures != featureNames.length) {
            log.warn("featureNames length ({}) != vector length ({}); using {}", featureNames.length, vecLen, nFeatures);
        }
        double baseAcc = accuracy(y, predictFn.predict(X));

        List<Importance> out = new ArrayList<>();
        Random rnd = new Random(42);
        for (int f = 0; f < nFeatures; f++) {
            double drop = 0.0;
            for (int r = 0; r < nRepeats; r++) {
                double[][] Xp = copy(X);
                // shuffle column f
                int[] idx = new int[X.length];
                for (int i = 0; i < X.length; i++) idx[i] = i;
                // Fisher-Yates
                for (int i = X.length - 1; i > 0; i--) {
                    int j = rnd.nextInt(i + 1);
                    int t = idx[i]; idx[i] = idx[j]; idx[j] = t;
                }
                for (int i = 0; i < X.length; i++) {
                    Xp[i][f] = X[idx[i]][f];
                }
                double acc = accuracy(y, predictFn.predict(Xp));
                drop += (baseAcc - acc);
            }
            out.add(new Importance(featureNames[f], drop / nRepeats));
        }
        out.sort((a, b) -> Double.compare(b.score, a.score));
        return out;
    }

    private double[][] copy(double[][] X) {
        double[][] c = new double[X.length][];
        for (int i = 0; i < X.length; i++) c[i] = Arrays.copyOf(X[i], X[i].length);
        return c;
    }

    private double accuracy(int[] y, double[] pred) {
        int correct = 0;
        for (int i = 0; i < y.length; i++) {
            if ((int) Math.round(pred[i]) == y[i]) correct++;
        }
        return y.length == 0 ? 0.0 : (double) correct / y.length;
    }

    @FunctionalInterface
    public interface PredictFn {
        double[] predict(double[][] X);
    }
}
