package makko.dev.application.service.ml.evaluation;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import weka.classifiers.trees.RandomForest;
import weka.core.Attribute;
import weka.core.DenseInstance;
import weka.core.Instances;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Chay ablation tren bo train/test da dong bang.
 * Service nay doc file trong research/ablation_study va khong ghi vao model production.
 */
@Service
public class AblationStudyService {

    private static final double UNCERTAIN_LOW = 0.40;
    private static final double AI_THRESHOLD = 0.50;
    private static final int BASELINE_TREES = 100;
    private static final int FINAL_TREES = 500;
    private static final int ENSEMBLE_TREES = 250;

    private static final Map<String, List<String>> FEATURE_GROUPS = createFeatureGroups();

    private final ObjectMapper objectMapper;
    private final String configuredDatasetDir;

    public AblationStudyService(
            @Value("${ppa.ml.ablation.dataset-dir:research/ablation_study/baseline_20261128_235125/dataset/presentation_Data}")
            String configuredDatasetDir) {
        // Tu tao ObjectMapper rieng cho nghien cuu, khong phu thuoc bean toan cuc cua Spring.
        this.objectMapper = new ObjectMapper();
        this.configuredDatasetDir = configuredDatasetDir;
    }

    /** Thuc hien 4 lan huan luyen: Full va loai lan luot tung nhom feature. */
    public Map<String, Object> run() throws Exception {
        Path datasetDir = resolveDatasetDirectory();
        JsonNode metadata = objectMapper.readTree(datasetDir.resolve("dataset_meta.json").toFile());
        JsonNode modelMetadata = objectMapper.readTree(
                datasetDir.getParent().getParent().resolve("model/ml/model_metadata.json").toFile());

        String datasetHash = requiredText(metadata, "datasetHash");
        String modelDatasetHash = requiredText(modelMetadata, "datasetHash");
        if (!datasetHash.equals(modelDatasetHash)) {
            throw new IllegalStateException("Dataset hash khong khop metadata model: dataset="
                    + datasetHash + ", model=" + modelDatasetHash);
        }

        List<String> allFeatures = readSelectedFeatures(modelMetadata.path("selectedFeatures"));
        validateFeatureGroups(allFeatures);
        List<Sample> train = readSamples(datasetDir.resolve("train.json"), allFeatures);
        List<Sample> test = readSamples(datasetDir.resolve("test.json"), allFeatures);
        if (train.isEmpty() || test.isEmpty()) {
            throw new IllegalStateException("Tap train/test rong; khong the chay ablation.");
        }
        if (metadata.path("trainSize").asInt(-1) != train.size()
                || metadata.path("testSize").asInt(-1) != test.size()) {
            throw new IllegalStateException("So luong mau train/test khong khop dataset_meta.json.");
        }
        validateBothClasses(train, "train");
        validateBothClasses(test, "test");

        List<Map<String, Object>> results = new ArrayList<>();
        Result full = trainAndEvaluate("Full", null, allFeatures, train, test);
        results.add(full.toMap());

        for (Map.Entry<String, List<String>> group : FEATURE_GROUPS.entrySet()) {
            List<String> remaining = new ArrayList<>();
            for (String feature : allFeatures) {
                if (!group.getValue().contains(feature)) remaining.add(feature);
            }
            Result ablated = trainAndEvaluate("Without " + group.getKey(), group.getKey(),
                    remaining, train, test);
            ablated.deltaF1 = full.f1Macro - ablated.f1Macro;
            results.add(ablated.toMap());
        }

        Path resultsDir = datasetDir.getParent().getParent().getParent().resolve("results");
        Files.createDirectories(resultsDir);
        String runId = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss_SSS"));
        Path jsonPath = resultsDir.resolve("ablation_" + runId + ".json");
        Path csvPath = resultsDir.resolve("ablation_" + runId + ".csv");

        Map<String, Object> response = new LinkedHashMap<>();
        response.put("runId", runId);
        response.put("datasetDirectory", datasetDir.toAbsolutePath().toString());
        response.put("datasetHash", datasetHash);
        response.put("modelVersionReference", modelMetadata.path("modelVersion").asText("unknown"));
        response.put("trainSize", train.size());
        response.put("testSize", test.size());
        response.put("fullFeatureCount", allFeatures.size());
        response.put("featureGroups", FEATURE_GROUPS);
        response.put("groupingNote", "Moi feature duoc xep vao mot nhom theo y nghia chinh; cac feature tong hop co the su dung thong tin tu nhieu nhom.");
        response.put("trainingConfiguration", Map.of(
                "algorithm", "RandomForest",
                "baselineTrees", BASELINE_TREES,
                "finalTrees", FINAL_TREES,
                "ensembleTrees", ENSEMBLE_TREES,
                "baselineSeed", 42,
                "finalSeed", 42,
                "ensembleSeed", 7,
                "aiThreshold", AI_THRESHOLD,
                "uncertainLow", UNCERTAIN_LOW,
                "prediction", "average(final RF probability, ensemble RF probability)"));
        response.put("results", results);
        response.put("jsonFile", jsonPath.toAbsolutePath().toString());
        response.put("csvFile", csvPath.toAbsolutePath().toString());
        response.put("status", "completed");

        objectMapper.writerWithDefaultPrettyPrinter().writeValue(jsonPath.toFile(), response);
        Files.writeString(csvPath, toCsv(results), StandardCharsets.UTF_8);
        return response;
    }

    private Result trainAndEvaluate(String scenario, String removedGroup, List<String> features,
                                    List<Sample> train, List<Sample> test) throws Exception {
        if (features.isEmpty()) throw new IllegalStateException("Khong con feature de huan luyen: " + scenario);
        Instances trainingData = buildInstances(train, features);

        // Giu dung bo tham so RF cua WekaClassificationService hien tai.
        RandomForest baseline = new RandomForest();
        baseline.setNumIterations(BASELINE_TREES);
        baseline.setSeed(42);
        baseline.buildClassifier(trainingData);

        RandomForest finalModel = new RandomForest();
        finalModel.setNumIterations(FINAL_TREES);
        finalModel.setSeed(42);
        finalModel.buildClassifier(trainingData);

        RandomForest ensemble = new RandomForest();
        ensemble.setNumIterations(ENSEMBLE_TREES);
        ensemble.setSeed(7);
        ensemble.buildClassifier(trainingData);

        Instances predictionHeader = new Instances(trainingData, 0);
        Result result = new Result();
        result.scenario = scenario;
        result.removedGroup = removedGroup == null ? "none" : removedGroup;
        result.featureCount = features.size();
        result.trainSize = train.size();
        result.testSize = test.size();

        List<Double> positiveScores = new ArrayList<>();
        List<Double> negativeScores = new ArrayList<>();
        for (Sample sample : test) {
            DenseInstance instance = new DenseInstance(features.size() + 1);
            instance.setDataset(predictionHeader);
            for (int i = 0; i < features.size(); i++) instance.setValue(i, sample.value(features.get(i)));
            instance.setMissing(features.size());
            double[] finalDistribution = finalModel.distributionForInstance(instance);
            double[] ensembleDistribution = ensemble.distributionForInstance(instance);
            double probabilityAi = (finalDistribution[1] + ensembleDistribution[1]) / 2.0;

            // Dung chung quy tac 3 trang thai voi ClassificationDecision de bao
            // cao ablation khop voi model that (0.40 thuoc ve "trung gian").
            String decided = ClassificationDecision.decide(
                    probabilityAi, AI_THRESHOLD, UNCERTAIN_LOW, AI_THRESHOLD, true, true);
            boolean predictedAi = ClassificationDecision.AI.equals(decided);
            boolean uncertain = ClassificationDecision.isUncertain(decided);
            if (uncertain) result.uncertainCount++;
            if (sample.label == 1) {
                result.supportAi++;
                if (predictedAi) result.truePositive++;
                else if (!uncertain) result.falseNegative++;
                positiveScores.add(probabilityAi);
            } else {
                result.supportHuman++;
                if (predictedAi) result.falsePositive++;
                else if (!uncertain) result.trueNegative++;
                negativeScores.add(probabilityAi);
            }
        }

        double precisionAi = div(result.truePositive, result.truePositive + result.falsePositive);
        double recallAi = div(result.truePositive, result.truePositive + result.falseNegative);
        double precisionHuman = div(result.trueNegative, result.trueNegative + result.falseNegative);
        double recallHuman = div(result.trueNegative, result.trueNegative + result.falsePositive);
        result.accuracy = div(result.truePositive + result.trueNegative, test.size());
        result.precisionMacro = (precisionAi + precisionHuman) / 2.0;
        result.recallMacro = (recallAi + recallHuman) / 2.0;
        result.f1Macro = (f1(precisionAi, recallAi) + f1(precisionHuman, recallHuman)) / 2.0;
        result.auc = calculateAuc(positiveScores, negativeScores);
        result.fpr = div(result.falsePositive, result.falsePositive + result.trueNegative);
        result.coverage = (double) (test.size() - result.uncertainCount) / test.size();
        result.threshold = AI_THRESHOLD;
        result.deltaF1 = 0.0;
        return result;
    }

    private Instances buildInstances(List<Sample> samples, List<String> features) {
        ArrayList<Attribute> attributes = new ArrayList<>();
        for (String feature : features) attributes.add(new Attribute(feature));
        attributes.add(new Attribute("class", new ArrayList<>(Arrays.asList("human", "ai"))));
        Instances data = new Instances("ppa_ablation", attributes, samples.size());
        data.setClassIndex(features.size());
        for (Sample sample : samples) {
            DenseInstance instance = new DenseInstance(features.size() + 1);
            instance.setDataset(data);
            for (int i = 0; i < features.size(); i++) instance.setValue(i, sample.value(features.get(i)));
            instance.setValue(features.size(), sample.label == 1 ? "ai" : "human");
            data.add(instance);
        }
        return data;
    }

    private List<Sample> readSamples(Path file, List<String> features) throws IOException {
        JsonNode root = objectMapper.readTree(file.toFile());
        if (!root.isArray()) throw new IllegalStateException(file + " khong phai JSON array.");
        List<Sample> samples = new ArrayList<>();
        for (JsonNode row : root) {
            int label = row.path("label").asInt(-1);
            if (label != 0 && label != 1) throw new IllegalStateException("Label khong hop le trong " + file);
            JsonNode featureNode = row.path("features");
            if (!featureNode.isObject()) throw new IllegalStateException("Thieu object features trong " + file);
            Map<String, Double> values = new LinkedHashMap<>();
            for (String feature : features) {
                JsonNode value = featureNode.get(feature);
                if (value == null || !value.isNumber()) {
                    throw new IllegalStateException("Thieu feature so '" + feature + "' trong " + file
                            + " (codeId=" + row.path("codeId").asText("unknown") + ")");
                }
                double number = value.asDouble();
                values.put(feature, Double.isFinite(number) ? number : 0.0);
            }
            samples.add(new Sample(label, values));
        }
        return samples;
    }

    private List<String> readSelectedFeatures(JsonNode node) {
        if (!node.isArray() || node.isEmpty()) throw new IllegalStateException("Metadata khong co selectedFeatures.");
        List<String> features = new ArrayList<>();
        node.forEach(value -> features.add(value.asText()));
        return features;
    }

    private Path resolveDatasetDirectory() {
        Path configured = Path.of(configuredDatasetDir);
        List<Path> candidates = List.of(configured, Path.of("..").resolve(configured), Path.of("..").resolve("..").resolve(configured));
        for (Path candidate : candidates) {
            Path normalized = candidate.toAbsolutePath().normalize();
            if (Files.isRegularFile(normalized.resolve("train.json"))
                    && Files.isRegularFile(normalized.resolve("test.json"))
                    && Files.isRegularFile(normalized.resolve("dataset_meta.json"))) return normalized;
        }
        throw new IllegalStateException("Khong tim thay dataset ablation. Da kiem tra: " + candidates);
    }

    private static void validateFeatureGroups(List<String> features) {
        List<String> grouped = new ArrayList<>();
        FEATURE_GROUPS.values().forEach(grouped::addAll);
        List<String> missing = new ArrayList<>(features);
        missing.removeAll(grouped);
        List<String> unexpected = new ArrayList<>(grouped);
        unexpected.removeAll(features);
        if (!missing.isEmpty() || !unexpected.isEmpty()) {
            throw new IllegalStateException("Phan nhom feature chua khop metadata. Chua phan nhom="
                    + missing + "; khong co trong metadata=" + unexpected);
        }
        if (grouped.size() != grouped.stream().distinct().count()) {
            throw new IllegalStateException("Mot feature dang bi xep vao nhieu nhom ablation.");
        }
    }

    private static void validateBothClasses(List<Sample> samples, String name) {
        boolean human = samples.stream().anyMatch(sample -> sample.label == 0);
        boolean ai = samples.stream().anyMatch(sample -> sample.label == 1);
        if (!human || !ai) throw new IllegalStateException("Tap " + name + " phai co ca hai nhan Human va AI.");
    }

    private static Map<String, List<String>> createFeatureGroups() {
        Map<String, List<String>> groups = new LinkedHashMap<>();
        groups.put("Naming", List.of("functionNamingConsistency", "variableNamingConsistency",
                "classNamingConsistency", "constantNamingConsistency", "functionNameLengthAvg",
                "variableNameLengthAvg", "commentNamingSynergy", "namingLengthDiff", "namingLengthRatio",
                "perfectNaming", "perfectVarNaming", "shortVarNames", "shortFuncNames", "namingQualityScore"));
        groups.put("Structure", List.of("nestingDepthAvg", "nestingDepthMax", "complexityDensity",
                "functionDensity", "controlDensity", "variablePerFunction", "paramPerFunction",
                "complexityPerFunction", "controlPerFunction", "returnPerFunction", "loopVsConditional",
                "controlRatio", "highComplexity", "deepNesting", "modernCppFeatureCount", "rangeForCount",
                "ioStatementCount"));
        groups.put("Statistical", List.of("averageLineLength", "blankLineRatio", "indentationConsistency",
                "commentRatio", "whitespaceRatio", "commentDensity", "commentPerFunction",
                "commentPerStatement", "commentComplexityRatio", "identifierDensity", "variableDensity",
                "hasAnyComment", "aiStyleScore", "identifierEntropy", "commentWordDensity", "tokenCount",
                "uniqueTokenRatio", "averageTokenLength", "lineLengthStdDev", "maxLineLength",
                "indentationVariance", "magicNumberRatio", "functionLengthStdDev"));
        return Collections.unmodifiableMap(groups);
    }

    private static String requiredText(JsonNode node, String field) {
        String value = node.path(field).asText("");
        if (value.isBlank()) throw new IllegalStateException("Metadata thieu truong " + field);
        return value;
    }

    private static double div(int numerator, int denominator) {
        return denominator == 0 ? 0.0 : (double) numerator / denominator;
    }

    private static double f1(double precision, double recall) {
        return precision + recall == 0.0 ? 0.0 : 2.0 * precision * recall / (precision + recall);
    }

    private static double calculateAuc(List<Double> positive, List<Double> negative) {
        if (positive.isEmpty() || negative.isEmpty()) return 0.0;
        double wins = 0.0;
        for (double p : positive) for (double n : negative) {
            int comparison = Double.compare(p, n);
            if (comparison > 0) wins++;
            else if (comparison == 0) wins += 0.5;
        }
        return wins / ((double) positive.size() * negative.size());
    }

    private static String toCsv(List<Map<String, Object>> rows) {
        StringBuilder csv = new StringBuilder("scenario,removedGroup,featureCount,trainSize,testSize,accuracy,precisionMacro,recallMacro,f1Macro,deltaF1,auc,fpr,tn,fp,fn,tp,supportHuman,supportAi,uncertainCount,coverage,threshold\n");
        for (Map<String, Object> row : rows) {
            String[] keys = {"scenario", "removedGroup", "featureCount", "trainSize", "testSize", "accuracy",
                    "precisionMacro", "recallMacro", "f1Macro", "deltaF1", "auc", "fpr", "trueNegative",
                    "falsePositive", "falseNegative", "truePositive", "supportHuman", "supportAi",
                    "uncertainCount", "coverage", "threshold"};
            for (int i = 0; i < keys.length; i++) {
                if (i > 0) csv.append(',');
                Object value = row.get(keys[i]);
                String text = value == null ? "" : String.valueOf(value);
                csv.append('"').append(text.replace("\"", "\"\"")).append('"');
            }
            csv.append('\n');
        }
        return csv.toString();
    }

    private static final class Sample {
        private final int label;
        private final Map<String, Double> features;
        private Sample(int label, Map<String, Double> features) {
            this.label = label;
            this.features = features;
        }
        private double value(String feature) { return features.get(feature); }
    }

    private static final class Result {
        private String scenario;
        private String removedGroup;
        private int featureCount;
        private int trainSize;
        private int testSize;
        private double accuracy;
        private double precisionMacro;
        private double recallMacro;
        private double f1Macro;
        private double deltaF1;
        private double auc;
        private double fpr;
        private int truePositive;
        private int falsePositive;
        private int trueNegative;
        private int falseNegative;
        private int supportAi;
        private int supportHuman;
        private int uncertainCount;
        private double coverage;
        private double threshold;

        private Map<String, Object> toMap() {
            Map<String, Object> map = new LinkedHashMap<>();
            map.put("scenario", scenario);
            map.put("removedGroup", removedGroup);
            map.put("featureCount", featureCount);
            map.put("trainSize", trainSize);
            map.put("testSize", testSize);
            map.put("accuracy", accuracy);
            map.put("precisionMacro", precisionMacro);
            map.put("recallMacro", recallMacro);
            map.put("f1Macro", f1Macro);
            map.put("deltaF1", deltaF1);
            map.put("auc", auc);
            map.put("fpr", fpr);
            map.put("truePositive", truePositive);
            map.put("falsePositive", falsePositive);
            map.put("trueNegative", trueNegative);
            map.put("falseNegative", falseNegative);
            map.put("supportAi", supportAi);
            map.put("supportHuman", supportHuman);
            map.put("uncertainCount", uncertainCount);
            map.put("coverage", coverage);
            map.put("threshold", threshold);
            return map;
        }
    }
}
