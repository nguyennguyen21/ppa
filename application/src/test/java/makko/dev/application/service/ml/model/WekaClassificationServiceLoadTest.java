package makko.dev.application.service.ml.model;

import makko.dev.application.service.ml.feature.MlFeatureVectorBuilder;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import weka.classifiers.trees.RandomForest;
import weka.core.SerializationHelper;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class WekaClassificationServiceLoadTest {

    @Test
    void loadFailureDoesNotMarkModelTrained(@TempDir Path dir) throws Exception {
        File bundle = dir.resolve("bad-classifier.weka").toFile();
        // finalModel hop le nhung thieu featureNames/header -> validate that bai.
        SerializationHelper.write(bundle.getAbsolutePath(),
                new Object[]{null, new RandomForest(), null, null, null});

        WekaClassificationService service = new WekaClassificationService("ml/unused.weka", 30);
        assertThat(service.isTrained()).isFalse();

        assertThatThrownBy(() -> service.load(bundle))
                .isInstanceOf(IllegalStateException.class);

        // Truoc khi sua, finalModel da bi gan truoc validate nen isTrained() == true.
        assertThat(service.isTrained()).isFalse();
    }

    @Test
    void invalidUncertainLowDoesNotMoveAiThreshold() {
        WekaClassificationService service = new WekaClassificationService("ml/unused.weka", 30);

        service.setThresholds(0.50, 0.80, 0.90);

        assertThat(service.getAiThreshold()).isEqualTo(0.50);
        assertThat(service.getUncertainHigh()).isEqualTo(0.50);
        assertThat(service.getUncertainLow()).isEqualTo(0.50);
    }

    @Test
    void failedTrainDoesNotReplaceLiveModel() throws Exception {
        WekaClassificationService service = new WekaClassificationService("ml/unused.weka", 30);
        List<WekaClassificationService.TrainingSample> good = new ArrayList<>();
        for (int i = 0; i < 20; i++) {
            good.add(new WekaClassificationService.TrainingSample(
                    i % 2, new double[]{i % 2, 1.0 - (i % 2)}));
        }
        service.train(good, new String[]{"a", "b"});
        assertThat(service.isTrained()).isTrue();
        assertThat(service.getFeatureNames()).containsExactly("a", "b");
        String versionBefore = service.getModelVersion();

        // label = 2 khong hop le -> buildInstances nem loi sau khi (ban cu) da
        // ghi de featureNames/header/modelVersion. Sau khi sua, model dang chay
        // phai duoc giu nguyen.
        List<WekaClassificationService.TrainingSample> bad = new ArrayList<>(good);
        bad.add(new WekaClassificationService.TrainingSample(2, new double[]{0.0, 1.0}));
        assertThatThrownBy(() -> service.train(bad, new String[]{"x", "y", "z"}))
                .isInstanceOf(ArrayIndexOutOfBoundsException.class);

        assertThat(service.isTrained()).isTrue();
        assertThat(service.getFeatureNames()).containsExactly("a", "b");
        assertThat(service.getModelVersion()).isEqualTo(versionBefore);
        assertThat(service.predict(new double[]{1.0, 0.0}).isUnknown()).isFalse();
    }

    @Test
    void saveReplacesExistingBundleAndReloadsTheNewModel(@TempDir Path dir) throws Exception {
        File bundle = dir.resolve("model.weka").toFile();
        Files.writeString(bundle.toPath(), "old-model-placeholder");

        WekaClassificationService service = new WekaClassificationService(bundle.getAbsolutePath(), 30);
        List<WekaClassificationService.TrainingSample> samples = new ArrayList<>();
        for (int i = 0; i < 30; i++) {
            int label = i % 2;
            samples.add(new WekaClassificationService.TrainingSample(
                    label, new double[]{label, 1.0 - label, i / 30.0}));
        }
        String[] featureNames = java.util.Arrays.copyOf(MlFeatureVectorBuilder.FEATURE_NAMES, 3);
        service.train(samples, featureNames);
        service.save(bundle);

        assertThat(bundle).isFile();
        assertThat(bundle.length()).isGreaterThan(1000L);
        assertThat(dir.toFile().listFiles((parent, name) -> name.startsWith("model.weka.bak.")))
                .hasSize(1);

        WekaClassificationService reloaded = new WekaClassificationService(bundle.getAbsolutePath(), 30);
        reloaded.load(bundle);
        assertThat(reloaded.isTrained()).isTrue();
        assertThat(reloaded.getFeatureNames()).containsExactly(featureNames);
        assertThat(reloaded.predict(new double[]{1.0, 0.0, 0.5}).isUnknown()).isFalse();
    }
}
