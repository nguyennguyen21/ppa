import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import weka.classifiers.trees.RandomForest;
import weka.core.DenseInstance;
import weka.core.Instances;
import weka.core.SerializationHelper;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

/**
 * Reproduce the application's 3-repeat permutation importance from the
 * exact saved Weka model bundle and the matching held-out test.json.
 * It does not retrain, update the model, or access the application database.
 */
public class compute_feature_importance {
    @SuppressWarnings("unchecked")
    public static void main(String[] args) throws Exception {
        Path root = Path.of(".").toAbsolutePath().normalize();
        Path modelPath = root.resolve("ml/model_bundle.weka");
        Path metadataPath = root.resolve("ml/model_metadata.json");
        Path datasetMetaPath = root.resolve("presentation/Data/dataset_meta.json");
        Path testPath = root.resolve("presentation/Data/test.json");
        Path outputPath = root.resolve("research/experiment_final/figures/feature_importance_all.csv");

        ObjectMapper mapper = new ObjectMapper();
        Map<String, Object> modelMeta = mapper.readValue(metadataPath.toFile(), new TypeReference<>() {});
        Map<String, Object> datasetMeta = mapper.readValue(datasetMetaPath.toFile(), new TypeReference<>() {});
        String modelHash = String.valueOf(modelMeta.get("datasetHash"));
        String datasetHash = String.valueOf(datasetMeta.get("datasetHash"));
        if (!modelHash.equals(datasetHash)) {
            throw new IllegalStateException("Model/dataset hash mismatch: " + modelHash + " != " + datasetHash);
        }

        Object[] bundle = (Object[]) SerializationHelper.read(modelPath.toString());
        RandomForest finalModel = (RandomForest) bundle[1];
        RandomForest ensembleModel = (RandomForest) bundle[2];
        String[] featureNames = (String[]) bundle[3];
        Instances modelHeader = (Instances) bundle[4];
        double uncertainLow = ((Number) bundle[7]).doubleValue();
        double uncertainHigh = ((Number) bundle[8]).doubleValue();
        if (!String.valueOf(modelMeta.get("modelVersion")).equals(String.valueOf(bundle[5]))) {
            throw new IllegalStateException("Model version does not match metadata.");
        }

        List<Map<String, Object>> records = mapper.readValue(testPath.toFile(), new TypeReference<>() {});
        if (records.size() != ((Number) modelMeta.get("testSize")).intValue()) {
            throw new IllegalStateException("Test sample count does not match model metadata.");
        }
        double[][] X = new double[records.size()][featureNames.length];
        int[] y = new int[records.size()];
        for (int r = 0; r < records.size(); r++) {
            Map<String, Object> record = records.get(r);
            y[r] = ((Number) record.get("label")).intValue();
            Map<String, Object> features = (Map<String, Object>) record.get("features");
            for (int c = 0; c < featureNames.length; c++) {
                Object value = features.get(featureNames[c]);
                X[r][c] = value instanceof Number ? ((Number) value).doubleValue() : 0.0;
                if (!Double.isFinite(X[r][c])) X[r][c] = 0.0;
            }
        }

        java.util.function.Function<double[][], double[]> predictLabels = input -> {
            double[] predictions = new double[input.length];
            for (int r = 0; r < input.length; r++) {
                try {
                    Instances one = new Instances(modelHeader, 0);
                    DenseInstance instance = new DenseInstance(featureNames.length + 1);
                    instance.setDataset(one);
                    for (int c = 0; c < featureNames.length; c++) instance.setValue(c, input[r][c]);
                    instance.setMissing(featureNames.length);
                    one.add(instance);
                    double[] a = finalModel.distributionForInstance(one.firstInstance());
                    double[] b = ensembleModel.distributionForInstance(one.firstInstance());
                    double pAi = ((a.length > 1 ? a[1] : 0.0) + (b.length > 1 ? b[1] : 0.0)) / 2.0;
                    // Match RunMlPipelineUseCase.predictLabels(): only "ai" maps to 1;
                    // both "human" and "trung gian" map to 0 for this accuracy metric.
                    predictions[r] = pAi >= uncertainHigh ? 1.0 : 0.0;
                } catch (Exception e) {
                    throw new RuntimeException(e);
                }
            }
            return predictions;
        };

        double baseAccuracy = accuracy(y, predictLabels.apply(X));
        List<double[]> scores = new ArrayList<>();
        Random random = new Random(42);
        for (int f = 0; f < featureNames.length; f++) {
            double drop = 0.0;
            for (int repeat = 0; repeat < 3; repeat++) {
                double[][] permuted = copy(X);
                int[] indices = new int[X.length];
                for (int i = 0; i < indices.length; i++) indices[i] = i;
                for (int i = indices.length - 1; i > 0; i--) {
                    int j = random.nextInt(i + 1);
                    int temp = indices[i]; indices[i] = indices[j]; indices[j] = temp;
                }
                for (int i = 0; i < X.length; i++) permuted[i][f] = X[indices[i]][f];
                drop += baseAccuracy - accuracy(y, predictLabels.apply(permuted));
            }
            scores.add(new double[]{f, drop / 3.0});
        }
        scores.sort((a, b) -> Double.compare(b[1], a[1]));

        StringBuilder csv = new StringBuilder("rank,feature,permutation_importance,baseline_accuracy,test_samples,repeats,model_version,dataset_hash\n");
        for (int i = 0; i < scores.size(); i++) {
            int featureIndex = (int) scores.get(i)[0];
            csv.append(i + 1).append(',').append(featureNames[featureIndex]).append(',')
                    .append(String.format(Locale.ROOT, "%.12f", scores.get(i)[1])).append(',')
                    .append(String.format(Locale.ROOT, "%.12f", baseAccuracy)).append(',')
                    .append(records.size()).append(",3,")
                    .append(modelMeta.get("modelVersion")).append(',').append(modelHash).append('\n');
        }
        Files.createDirectories(outputPath.getParent());
        Files.writeString(outputPath, csv.toString());
        System.out.println("Model version: " + modelMeta.get("modelVersion"));
        System.out.println("Dataset hash: " + modelHash);
        System.out.println("Test samples: " + records.size() + ", selected features: " + featureNames.length);
        System.out.println("Baseline accuracy (AI vs non-AI, matching application importance): " + baseAccuracy);
        System.out.println("Top 10 permutation importance:");
        for (int i = 0; i < Math.min(10, scores.size()); i++) {
            int f = (int) scores.get(i)[0];
            System.out.printf(Locale.ROOT, "%2d. %-30s %.12f%n", i + 1, featureNames[f], scores.get(i)[1]);
        }
        System.out.println("Wrote: " + outputPath);
    }

    private static double accuracy(int[] actual, double[] predicted) {
        int correct = 0;
        for (int i = 0; i < actual.length; i++) if ((int) Math.round(predicted[i]) == actual[i]) correct++;
        return actual.length == 0 ? 0.0 : (double) correct / actual.length;
    }

    private static double[][] copy(double[][] source) {
        double[][] result = new double[source.length][];
        for (int i = 0; i < source.length; i++) result[i] = Arrays.copyOf(source[i], source[i].length);
        return result;
    }
}
