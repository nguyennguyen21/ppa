package makko.dev.application.service.ml.model;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import makko.dev.application.service.ml.model.ModelComparisonService;
import makko.dev.application.service.ml.model.WekaClassificationService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Chay so sanh cac thuat toan phan loai (RF/SVM/Logistic) tren bo train/test
 * da dong bang. Service nay doc file trong research/ablation_study va khong ghi
 * vao model production.
 */
@Service
public class ModelComparisonStudyService {

    private final ObjectMapper objectMapper;
    private final String configuredDatasetDir;

    private volatile Map<String, Object> cachedResult;
    private volatile String cachedHash;

    public ModelComparisonStudyService(
            @Value("${ppa.ml.ablation.dataset-dir:research/ablation_study/baseline_20261128_235125/dataset/presentation_Data}")
            String configuredDatasetDir) {
        this.objectMapper = new ObjectMapper();
        this.configuredDatasetDir = configuredDatasetDir;
    }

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

        if (cachedHash != null && cachedHash.equals(datasetHash) && cachedResult != null) {
            return new LinkedHashMap<>(cachedResult);
        }

        List<String> features = readSelectedFeatures(modelMetadata.path("selectedFeatures"));
        if (features.isEmpty()) {
            throw new IllegalStateException("Metadata khong co selectedFeatures.");
        }

        List<WekaClassificationService.TrainingSample> train = readSamples(datasetDir.resolve("train.json"), features);
        List<WekaClassificationService.TrainingSample> test = readSamples(datasetDir.resolve("test.json"), features);
        if (train.isEmpty() || test.isEmpty()) {
            throw new IllegalStateException("Tap train/test rong; khong the so sanh model.");
        }

        List<ModelComparisonService.ModelResult> comparison =
                ModelComparisonService.compare(train, test, features.toArray(new String[0]));

        Map<String, Object> response = new LinkedHashMap<>();
        response.put("datasetDirectory", datasetDir.toAbsolutePath().toString());
        response.put("datasetHash", datasetHash);
        response.put("trainSize", train.size());
        response.put("testSize", test.size());
        response.put("featureCount", features.size());
        response.put("features", features);
        response.put("results", comparison);
        response.put("modelComparison", comparison);
        response.put("modelComparisonResults", comparison);
        response.put("algorithmComparison", comparison);
        response.put("status", "completed");
        cachedHash = datasetHash;
        cachedResult = new LinkedHashMap<>(response);
        return response;
    }

    private List<WekaClassificationService.TrainingSample> readSamples(Path file, List<String> features) throws IOException {
        JsonNode root = objectMapper.readTree(file.toFile());
        if (!root.isArray()) throw new IllegalStateException(file + " khong phai JSON array.");
        List<WekaClassificationService.TrainingSample> samples = new ArrayList<>();
        for (JsonNode row : root) {
            int label = row.path("label").asInt(-1);
            if (label != 0 && label != 1) throw new IllegalStateException("Label khong hop le trong " + file);
            JsonNode featureNode = row.path("features");
            if (!featureNode.isObject()) throw new IllegalStateException("Thieu object features trong " + file);
            double[] vector = new double[features.size()];
            for (int i = 0; i < features.size(); i++) {
                JsonNode value = featureNode.get(features.get(i));
                double number = 0.0;
                if (value != null && value.isNumber()) number = value.asDouble();
                else if (value != null) {
                    try { number = Double.parseDouble(value.asText()); } catch (Exception ignored) {}
                }
                vector[i] = Double.isFinite(number) ? number : 0.0;
            }
            samples.add(new WekaClassificationService.TrainingSample(label, vector));
        }
        return samples;
    }

    private List<String> readSelectedFeatures(JsonNode node) {
        if (!node.isArray() || node.isEmpty()) return List.of();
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
        throw new IllegalStateException("Khong tim thay dataset model comparison. Da kiem tra: " + candidates);
    }

    private static String requiredText(JsonNode node, String field) {
        String value = node.path(field).asText("");
        if (value.isBlank()) throw new IllegalStateException("Metadata thieu truong " + field);
        return value;
    }
}
