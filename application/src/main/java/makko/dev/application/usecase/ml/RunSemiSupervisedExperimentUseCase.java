package makko.dev.application.usecase.ml;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import makko.dev.application.service.ml.feature.MlFeatureVectorBuilder;
import makko.dev.application.service.ml.model.WekaClassificationService;
import makko.dev.application.service.ml.semisupervised.EvaluationMetrics;
import makko.dev.application.service.ml.semisupervised.ScenarioResult;
import makko.dev.application.service.ml.semisupervised.SemiSupervisedConfig;
import makko.dev.application.service.ml.semisupervised.SemiSupervisedExperimentService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.io.File;
import java.util.*;

/**
 * Use case chay thuc nghiem semi-supervised (Pipeline 1 vs Pipeline 2) tren
 * dataset da co (train.json/test.json). Khong cham DB, khong ghi de model chinh.
 */
@Service
public class RunSemiSupervisedExperimentUseCase {

    private static final Logger log = LoggerFactory.getLogger(RunSemiSupervisedExperimentUseCase.class);
    private final ObjectMapper mapper = new ObjectMapper();
    private final SemiSupervisedExperimentService experimentService = new SemiSupervisedExperimentService();
    private final WekaClassificationService mlService;

    public RunSemiSupervisedExperimentUseCase(WekaClassificationService mlService) {
        this.mlService = mlService;
    }

    public Result run(String dataDir, SemiSupervisedConfig config, List<Double> fractions) throws Exception {
        if (dataDir == null || dataDir.isBlank()) {
            dataDir = resolveDataDir();
        }
        File trainFile = new File(dataDir, "train.json");
        File testFile = new File(dataDir, "test.json");
        if (!trainFile.isFile() || !testFile.isFile()) {
            throw new IllegalStateException("Khong tim thay train.json/test.json trong " + dataDir
                    + ". Hay chay ML pipeline (POST /api/v1/ml/run) truoc.");
        }
        List<Map<String, Object>> train = mapper.readValue(trainFile, new TypeReference<>() {});
        List<Map<String, Object>> test = mapper.readValue(testFile, new TypeReference<>() {});

        // Lay feature names theo dung model hien tai (co the la tap con sau
        // feature selection). Chi fallback ve FEATURE_NAMES khi model chua san
        // sang, de thuc nghiem train/evaluate cung khong gian feature voi model.
        String[] featureNames = mlService != null && mlService.isTrained()
                && mlService.getFeatureNames().length > 0
                ? mlService.getFeatureNames()
                : MlFeatureVectorBuilder.FULL_FEATURE_NAMES;

        List<WekaClassificationService.TrainingSample> trainSamples = toSamples(train, featureNames);
        List<WekaClassificationService.TrainingSample> testSamples = toSamples(test, featureNames);

        // Du lieu chua nhan: bo nhan cua mot phan train (mo phong unlabeled).
        // O day experiment service tu tao unlabeled tu split; truyen rong.
        List<double[]> unlabeledExtra = List.of();

        if (fractions == null || fractions.isEmpty()) fractions = List.of(1.0, 0.5, 0.25);
        if (config == null) config = SemiSupervisedConfig.defaults();

        List<ScenarioResult> scenarios = experimentService.run(
                trainSamples, unlabeledExtra, testSamples, featureNames, fractions, config);

        Result result = new Result();
        result.dataDir = new File(dataDir).getAbsolutePath();
        result.trainSize = trainSamples.size();
        result.testSize = testSamples.size();
        result.scenarios = scenarios;
        result.summary = experimentService.summarize(scenarios);
        log.info("Semi-supervised experiment completed: {} scenarios", scenarios.size());
        return result;
    }

    private List<WekaClassificationService.TrainingSample> toSamples(List<Map<String, Object>> records, String[] featureNames) {
        List<WekaClassificationService.TrainingSample> out = new ArrayList<>(records.size());
        for (Map<String, Object> rec : records) {
            Object labelObj = rec.get("label");
            Integer label = null;
            if (labelObj instanceof Number n) label = n.intValue();
            else if (labelObj != null) { try { label = Integer.parseInt(String.valueOf(labelObj)); } catch (Exception ignored) {} }
            if (label == null) continue;
            double[] vec = recordToVector(rec);
            double[] modelVec = MlFeatureVectorBuilder.toModelVector(vec, featureNames);
            out.add(new WekaClassificationService.TrainingSample(label, modelVec));
        }
        return out;
    }

    private double[] recordToVector(Map<String, Object> rec) {
        Object f = rec.get("features");
        Map<String, Object> fmap = (f instanceof Map) ? (Map<String, Object>) f : new HashMap<>();
        double[] vec = new double[MlFeatureVectorBuilder.FULL_FEATURE_NAMES.length];
        for (int i = 0; i < MlFeatureVectorBuilder.FULL_FEATURE_NAMES.length; i++) {
            Object v = fmap.get(MlFeatureVectorBuilder.FULL_FEATURE_NAMES[i]);
            double d = 0.0;
            if (v instanceof Number) d = ((Number) v).doubleValue();
            else if (v != null) { try { d = Double.parseDouble(String.valueOf(v)); } catch (Exception ignored) {} }
            if (Double.isNaN(d) || Double.isInfinite(d)) d = 0.0;
            vec[i] = d;
        }
        return vec;
    }

    private String resolveDataDir() {
        if (new File("Data").isDirectory()) return "Data";
        if (new File("presentation/Data").isDirectory()) return "presentation/Data";
        return "Data";
    }

    public static class Result {
        public String dataDir;
        public int trainSize;
        public int testSize;
        public List<ScenarioResult> scenarios;
        public Map<String, Object> summary;
    }
}
