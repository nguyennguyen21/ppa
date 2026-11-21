package makko.dev.application.service.ml.model;
import makko.dev.application.service.ml.model.WekaClassificationService;
import makko.dev.application.service.ml.model.ModelComparisonService;

import weka.classifiers.Classifier;
import weka.classifiers.Evaluation;
import weka.classifiers.functions.Logistic;
import weka.classifiers.functions.SMO;
import weka.classifiers.trees.RandomForest;
import weka.core.DenseInstance;
import weka.core.Instances;

import java.util.*;

/**
 * So sanh mo hinh RF, SVM (SMO), Logistic Regression (M3.3).
 * Khong truy cap database.
 */
public class ModelComparisonService {

    public static class ModelResult {
        public String name;
        public double accuracy;
        public double f1Macro;
        public double auc;
        public double fpr;
        public String error;
    }

    private ModelComparisonService() {}

    public static List<ModelResult> compare(List<WekaClassificationService.TrainingSample> train,
                                           List<WekaClassificationService.TrainingSample> test,
                                           String[] featureNames) {
        List<ModelResult> out = new ArrayList<>();
        if (train == null || test == null || featureNames == null) return out;

        Map<String, Classifier> factories = new LinkedHashMap<>();
        factories.put("RandomForest", new RandomForest());
        factories.put("SVM (SMO)", new SMO());
        factories.put("LogisticRegression", new Logistic());

        for (Map.Entry<String, Classifier> e : factories.entrySet()) {
            ModelResult r = new ModelResult();
            r.name = e.getKey();
            try {
                Classifier cls = e.getValue();
                if (cls instanceof RandomForest rf) {
                    rf.setNumIterations(100);
                    rf.setSeed(42);
                }
                Instances trainData = buildInstances(train, featureNames);
                trainData.setClassIndex(trainData.numAttributes() - 1);
                cls.buildClassifier(trainData);

                Instances testData = buildInstances(test, featureNames);
                testData.setClassIndex(testData.numAttributes() - 1);
                Evaluation ev = new Evaluation(trainData);
                ev.evaluateModel(cls, testData);

                r.accuracy = ev.pctCorrect() / 100.0;
                r.f1Macro = (ev.fMeasure(0) + ev.fMeasure(1)) / 2.0;
                r.auc = (ev.areaUnderROC(0) + ev.areaUnderROC(1)) / 2.0;
                r.fpr = ev.falsePositiveRate(1);
            } catch (Exception ex) {
                r.error = ex.getMessage();
            }
            out.add(r);
        }
        return out;
    }

    private static Instances buildInstances(List<WekaClassificationService.TrainingSample> samples, String[] featureNames) {
        Instances header = buildHeader(featureNames);
        Instances data = new Instances(header, 0);
        for (WekaClassificationService.TrainingSample s : samples) {
            DenseInstance inst = new DenseInstance(featureNames.length + 1);
            inst.setDataset(data);
            for (int i = 0; i < featureNames.length; i++) {
                double v = (s.features != null && i < s.features.length) ? s.features[i] : 0.0;
                if (Double.isNaN(v) || Double.isInfinite(v)) v = 0.0;
                inst.setValue(i, v);
            }
            inst.setValue(featureNames.length, s.label);
            data.add(inst);
        }
        return data;
    }

    private static Instances buildHeader(String[] featureNames) {
        ArrayList<weka.core.Attribute> attrs = new ArrayList<>();
        for (String name : featureNames) attrs.add(new weka.core.Attribute(name));
        List<String> classVals = Arrays.asList("human", "ai");
        attrs.add(new weka.core.Attribute("class", classVals));
        return new Instances("data", attrs, 0);
    }
}
