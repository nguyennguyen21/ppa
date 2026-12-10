package makko.dev.application.service.ml.semisupervised;

import makko.dev.application.service.ml.model.WekaClassificationService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import weka.classifiers.trees.RandomForest;
import weka.core.Attribute;
import weka.core.DenseInstance;
import weka.core.Instance;
import weka.core.Instances;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Wrapper nhe cho mot RandomForest (Weka) dung trong thi nghiem semi-supervised.
 *
 * <p>Tach rieng khoi {@link WekaClassificationService} (model chinh cua he thong)
 * de khong ghi de / khong anh huong baseline. Chi doc, khong cham DB.</p>
 */
public class RfModel {

    private static final Logger log = LoggerFactory.getLogger(RfModel.class);
    private static final String[] CLASS_VALUES = new String[]{"human", "ai"};

    private final int trees;
    private final int seed;
    private RandomForest rf;
    private String[] featureNames;
    private Instances header;

    public RfModel(int trees, int seed) {
        this.trees = Math.max(1, trees);
        this.seed = seed;
    }

    public boolean isTrained() { return rf != null; }

    /** Train tren tap co nhan that. */
    public void train(List<WekaClassificationService.TrainingSample> samples) throws Exception {
        train(samples, null);
    }

    /** Train voi trong so (weight) cho tung sample (null = 1.0). Dung cho pseudo-labeled. */
    public void train(List<WekaClassificationService.TrainingSample> samples, double[] weights) throws Exception {
        if (samples == null || samples.isEmpty()) {
            throw new IllegalArgumentException("Khong co mau training");
        }
        // featureNames suy ra tu sample dau tien neu chua co; caller nen set truoc.
        if (featureNames == null) {
            // khong biet ten -> sinh f0..fN-1 (chi danh cho test nhanh)
            int n = samples.get(0).features.length;
            String[] names = new String[n];
            for (int i = 0; i < n; i++) names[i] = "f" + i;
            setFeatureNames(names);
        }
        this.header = buildHeader(featureNames);
        Instances data = new Instances(header, 0);
        for (int i = 0; i < samples.size(); i++) {
            WekaClassificationService.TrainingSample s = samples.get(i);
            DenseInstance inst = new DenseInstance(featureNames.length + 1);
            inst.setDataset(data);
            for (int j = 0; j < featureNames.length; j++) {
                double v = (j < s.features.length) ? s.features[j] : 0.0;
                if (Double.isNaN(v) || Double.isInfinite(v)) v = 0.0;
                inst.setValue(j, v);
            }
            inst.setValue(featureNames.length, CLASS_VALUES[s.label]);
            if (weights != null && i < weights.length) {
                inst.setWeight(Math.max(0.0, weights[i]));
            } else {
                inst.setWeight(1.0);
            }
            data.add(inst);
        }
        RandomForest model = new RandomForest();
        model.setNumIterations(trees);
        model.setSeed(seed);
        model.buildClassifier(data);
        this.rf = model;
        log.debug("RfModel trained: trees={}, samples={}, features={}", trees, samples.size(), featureNames.length);
    }

    public void setFeatureNames(String[] featureNames) {
        this.featureNames = featureNames == null ? new String[0] : featureNames.clone();
    }

    public String[] getFeatureNames() {
        return featureNames == null ? new String[0] : featureNames.clone();
    }

    /** Xac suat lop AI (index 1). */
    public double probAi(double[] features) {
        if (rf == null) return 0.0;
        try {
            Instances insts = new Instances(header, 0);
            DenseInstance inst = new DenseInstance(featureNames.length + 1);
            inst.setDataset(insts);
            for (int i = 0; i < featureNames.length; i++) {
                double v = (features != null && i < features.length) ? features[i] : 0.0;
                if (Double.isNaN(v) || Double.isInfinite(v)) v = 0.0;
                inst.setValue(i, v);
            }
            inst.setMissing(featureNames.length);
            insts.add(inst);
            double[] dist = rf.distributionForInstance(insts.firstInstance());
            return dist.length > 1 ? dist[1] : 0.0;
        } catch (Exception e) {
            log.warn("probAi failed: {}", e.getMessage());
            return 0.0;
        }
    }

    public WekaClassificationService.Prediction predict(double[] features) {
        double pAi = probAi(features);
        String label;
        if (pAi >= 0.5) label = "ai"; else label = "human";
        return new WekaClassificationService.Prediction(label, 1.0 - pAi, pAi);
    }

    /** Danh gia tren tap co nhan that. */
    public EvaluationMetrics evaluate(List<WekaClassificationService.TrainingSample> samples) {
        if (samples == null || samples.isEmpty() || rf == null) return EvaluationMetrics.empty();
        int tp = 0, fp = 0, tn = 0, fn = 0, uncertain = 0;
        int supportAi = 0, supportHuman = 0;
        List<Double> pos = new ArrayList<>();
        List<Double> neg = new ArrayList<>();
        for (WekaClassificationService.TrainingSample s : samples) {
            double pAi = probAi(s.features);
            boolean actualAi = s.label == 1;
            boolean predAi = pAi >= 0.5;
            if (actualAi) {
                supportAi++;
                if (predAi) tp++; else fn++;
                pos.add(pAi);
            } else {
                supportHuman++;
                if (predAi) fp++; else tn++;
                neg.add(pAi);
            }
        }
        int n = samples.size();
        double precisionAi = safeDiv(tp, tp + fp);
        double recallAi = safeDiv(tp, tp + fn);
        double f1Ai = safeF1(precisionAi, recallAi);
        double precisionHuman = safeDiv(tn, tn + fn);
        double recallHuman = safeDiv(tn, tn + fp);
        double f1Human = safeF1(precisionHuman, recallHuman);
        double acc = safeDiv(tp + tn, n);
        double fpr = safeDiv(fp, fp + tn);
        double auc = auc(pos, neg);
        return new EvaluationMetrics(
                acc,
                (precisionAi + precisionHuman) / 2.0,
                (recallAi + recallHuman) / 2.0,
                (f1Ai + f1Human) / 2.0,
                fpr, auc, tp, fp, tn, fn, supportAi, supportHuman, n, uncertain);
    }

    private static double safeDiv(int a, int b) { return b == 0 ? 0.0 : (double) a / b; }
    private static double safeF1(double p, double r) { return (p + r) == 0 ? 0.0 : 2 * p * r / (p + r); }
    private static double auc(List<Double> pos, List<Double> neg) {
        if (pos.isEmpty() || neg.isEmpty()) return 0.0;
        double wins = 0.0;
        for (double p : pos) for (double n : neg) {
            if (p > n) wins += 1.0;
            else if (Double.compare(p, n) == 0) wins += 0.5;
        }
        return wins / ((double) pos.size() * neg.size());
    }

    private Instances buildHeader(String[] names) {
        ArrayList<Attribute> attrs = new ArrayList<>();
        for (String n : names) attrs.add(new Attribute(n));
        ArrayList<String> cls = new ArrayList<>(Arrays.asList(CLASS_VALUES));
        attrs.add(new Attribute("class", cls));
        Instances h = new Instances("ppa_ss", attrs, 0);
        h.setClassIndex(h.numAttributes() - 1);
        return h;
    }
}
