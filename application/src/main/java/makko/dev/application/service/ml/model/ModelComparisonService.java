package makko.dev.application.service.ml.model;
import makko.dev.application.service.ml.model.WekaClassificationService;
import org.springframework.stereotype.Service;

import weka.classifiers.Classifier;
import weka.classifiers.Evaluation;
import weka.classifiers.functions.Logistic;
import weka.classifiers.functions.SMO;
import weka.classifiers.trees.RandomForest;
import weka.filters.Filter;
import weka.filters.unsupervised.attribute.Standardize;
import weka.core.DenseInstance;
import weka.core.Instances;

import java.util.*;

/**
 * So sanh mo hinh RF, SVM (SMO), Logistic Regression (M3.3).
 * Khong truy cap database.
 */
@Service
public class ModelComparisonService {

    public static class ModelResult {
        public String name;
        public double accuracy;
        public double f1Macro;
        public double auc;
        public double fpr;
        public String error;
    }

    public ModelComparisonService() {}

    /** Instance wrapper cho static compare() de tien tich hop Spring. */
    public List<ModelResult> compareModels(List<WekaClassificationService.TrainingSample> train,
                                          List<WekaClassificationService.TrainingSample> test,
                                          String[] featureNames) {
        return compare(train, test, featureNames);
    }



    public static List<ModelResult> compare(List<WekaClassificationService.TrainingSample> train,
                                           List<WekaClassificationService.TrainingSample> test,
                                           String[] featureNames) {
        List<ModelResult> out = new ArrayList<>();
        if (train == null || test == null || featureNames == null) return out;

        // Xay dung du lieu mot lan de tranh lap lai cho tung thuat toan.
        Instances rawTrainData = buildInstances(train, featureNames);
        rawTrainData.setClassIndex(rawTrainData.numAttributes() - 1);
        Instances rawTestData = buildInstances(test, featureNames);
        rawTestData.setClassIndex(rawTestData.numAttributes() - 1);

        // Chuan hoa feature (fit tren train) de SVM/Logistic/KNN hoc on dinh hon.
        Instances trainDataTmp;
        Instances testDataTmp;
        try {
            Standardize standardize = new Standardize();
            standardize.setInputFormat(rawTrainData);
            trainDataTmp = Filter.useFilter(rawTrainData, standardize);
            testDataTmp = Filter.useFilter(rawTestData, standardize);
        } catch (Exception e) {
            trainDataTmp = rawTrainData;
            testDataTmp = rawTestData;
        }
        final Instances trainData = trainDataTmp;
        final Instances testData = testDataTmp;

        Map<String, Classifier> factories = new LinkedHashMap<>();
        factories.put("RandomForest", new RandomForest());
        factories.put("SVM (SMO)", new SMO());
        factories.put("LogisticRegression", new Logistic());

        // So sanh song song cac thuat toan de tra ket qua nhanh hon.
        List<Map.Entry<String, Classifier>> entries = new ArrayList<>(factories.entrySet());
        List<ModelResult> parallel = entries.parallelStream().map(e -> {
            ModelResult r = new ModelResult();
            r.name = e.getKey();
            try {
                Classifier cls = e.getValue();
                if (cls instanceof RandomForest rf) {
                    rf.setNumIterations(300);
                    rf.setSeed(42);
                } else if (cls instanceof weka.classifiers.functions.Logistic lg) {
                    lg.setMaxIts(500);
                    lg.setRidge(1.0e-8);
                } else if (cls instanceof SMO smo) {
                    smo.setC(1.0);
                }
                cls.buildClassifier(trainData);

                Evaluation ev = new Evaluation(trainData);
                ev.evaluateModel(cls, testData);

                r.accuracy = ev.pctCorrect() / 100.0;
                r.f1Macro = (ev.fMeasure(0) + ev.fMeasure(1)) / 2.0;
                r.auc = (ev.areaUnderROC(0) + ev.areaUnderROC(1)) / 2.0;
                r.fpr = ev.falsePositiveRate(1);
            } catch (Exception ex) {
                r.error = ex.getMessage();
            }
            return r;
        }).collect(java.util.stream.Collectors.toList());

        out.addAll(parallel);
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
