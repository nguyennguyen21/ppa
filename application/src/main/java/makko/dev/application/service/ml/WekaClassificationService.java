package makko.dev.application.service.ml;

import weka.classifiers.trees.RandomForest;
import weka.core.Attribute;
import weka.core.DenseInstance;
import weka.core.Instances;
import weka.core.SerializationHelper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.io.File;
import java.util.*;

@Service
public class WekaClassificationService {

    private static final Logger log = LoggerFactory.getLogger(WekaClassificationService.class);
    public static final String[] CLASS_VALUES = new String[] {"human", "ai"};
    public static final double THRESHOLD_INTERMEDIATE = 0.50;

    private RandomForest baselineModel;   // RF (baseline)
    private RandomForest finalModel;     // RF (final, 300 trees)
    private RandomForest ensembleModel;  // RF (ensemble partner, 150 trees)
    private String[] featureNames;
    private Instances header;

    public static class TrainingSample {
        public final int label; // 0=human,1=ai
        public final double[] features;
        public TrainingSample(int label, double[] features) {
            this.label = label; this.features = features;
        }
    }

    public static class Prediction {
        public final String label; // human / ai / trung gian
        public final double probHuman;
        public final double probAi;
        public Prediction(String label, double probHuman, double probAi) {
            this.label = label; this.probHuman = probHuman; this.probAi = probAi;
        }
    }

    /** Train baseline + final models. */
    public void train(List<TrainingSample> samples, String[] featureNames) throws Exception {
        this.featureNames = featureNames;
        this.header = buildHeader(featureNames);

        Instances data = buildInstances(samples, featureNames);

        // Baseline: RF 100 iterations (trees)
        baselineModel = new RandomForest();
        baselineModel.setNumIterations(100);
        baselineModel.setSeed(42);
        baselineModel.buildClassifier(data);
        log.info("Baseline RF trained: {} iterations", baselineModel.getNumIterations());

        // Final: RF 300 iterations
        finalModel = new RandomForest();
        finalModel.setNumIterations(300);
        finalModel.setSeed(42);
        finalModel.buildClassifier(data);
        log.info("Final RF trained: {} iterations", finalModel.getNumIterations());

        // Ensemble partner: RF 150 iterations (diversity)
        ensembleModel = new RandomForest();
        ensembleModel.setNumIterations(150);
        ensembleModel.setSeed(7);
        ensembleModel.buildClassifier(data);
        log.info("Ensemble partner RF trained: {} iterations", ensembleModel.getNumIterations());
    }

    public Prediction predict(double[] features) throws Exception {
        if (finalModel == null) throw new IllegalStateException("Model not trained");
        Instances insts = new Instances(header, 0);
        DenseInstance inst = new DenseInstance(featureNames.length + 1);
        inst.setDataset(insts);
        for (int i = 0; i < features.length; i++) inst.setValue(i, features[i]);
        inst.setMissing(featureNames.length); // class unknown
        insts.add(inst);

        // Ensemble: average probabilities of finalModel + ensembleModel
        double[] distFinal = finalModel.distributionForInstance(insts.firstInstance());
        double[] distEns = ensembleModel.distributionForInstance(insts.firstInstance());
        double[] dist = new double[distFinal.length];
        for (int i = 0; i < dist.length; i++) {
            dist[i] = (distFinal[i] + distEns[i]) / 2.0;
        }
        double probHuman = dist.length > 0 ? dist[0] : 0.0;
        double probAi = dist.length > 1 ? dist[1] : 0.0;
        double maxp = Math.max(probHuman, probAi);
        String label;
        if (maxp < THRESHOLD_INTERMEDIATE) {
            label = "trung gian";
        } else {
            label = (probAi >= probHuman) ? "ai" : "human";
        }
        return new Prediction(label, probHuman, probAi);
    }

    public void save(File f) throws Exception {
        SerializationHelper.write(f.getAbsolutePath(), new Object[] {baselineModel, finalModel, ensembleModel, featureNames, header});
        log.info("Saved classification model: {}", f);
    }

    @SuppressWarnings("unchecked")
    public void load(File f) throws Exception {
        Object[] arr = (Object[]) SerializationHelper.read(f.getAbsolutePath());
        baselineModel = (RandomForest) arr[0];
        finalModel = (RandomForest) arr[1];
        ensembleModel = (RandomForest) arr[2];
        featureNames = (String[]) arr[3];
        header = (Instances) arr[4];
        log.info("Loaded classification model: {}", f);
    }

    public boolean isTrained() { return finalModel != null; }

    /** Stratified cross-validation (Weka Evaluation). */
    public String crossValidate(List<TrainingSample> samples, String[] featureNames, int folds) throws Exception {
        Instances data = buildInstances(samples, featureNames);
        data.setClassIndex(data.numAttributes() - 1);
        weka.classifiers.Evaluation eval = new weka.classifiers.Evaluation(data);
        RandomForest rf = new RandomForest();
        rf.setNumIterations(100);
        rf.setSeed(42);
        eval.crossValidateModel(rf, data, folds, new java.util.Random(42));
        return String.format("CV accuracy=%.4f, F1=%.4f, AUC=%.4f",
                eval.pctCorrect() / 100.0, eval.weightedFMeasure(), eval.weightedAreaUnderROC());
    }

    /** Danh gia tren test set (accuracy, F1, AUC-ROC). */
    public String evaluateTest(List<TrainingSample> samples, String[] featureNames) throws Exception {
        Instances data = buildInstances(samples, featureNames);
        data.setClassIndex(data.numAttributes() - 1);
        weka.classifiers.Evaluation eval = new weka.classifiers.Evaluation(data);
        eval.evaluateModel(finalModel, data);
        return String.format("Test accuracy=%.4f, F1=%.4f, AUC=%.4f",
                eval.pctCorrect() / 100.0, eval.weightedFMeasure(), eval.weightedAreaUnderROC());
    }

    private Instances buildHeader(String[] featureNames) {
        ArrayList<Attribute> attrs = new ArrayList<>();
        for (String n : featureNames) attrs.add(new Attribute(n));
        ArrayList<String> cls = new ArrayList<>(Arrays.asList(CLASS_VALUES));
        attrs.add(new Attribute("class", cls));
        Instances h = new Instances("ppa", attrs, 0);
        h.setClassIndex(h.numAttributes() - 1);
        return h;
    }

    private Instances buildInstances(List<TrainingSample> samples, String[] featureNames) {
        Instances data = new Instances(header, 0);
        // rebuild header with correct class index
        data = buildHeader(featureNames);
        for (TrainingSample s : samples) {
            DenseInstance inst = new DenseInstance(featureNames.length + 1);
            inst.setDataset(data);
            for (int i = 0; i < featureNames.length; i++) {
                double val = (i < s.features.length) ? s.features[i] : 0.0;
                if (Double.isNaN(val) || Double.isInfinite(val)) val = 0.0;
                inst.setValue(i, val);
            }
            inst.setValue(featureNames.length, CLASS_VALUES[s.label]);
            data.add(inst);
        }
        return data;
    }
}
