package makko.dev.application.service.classification;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import weka.classifiers.functions.Logistic;
import weka.core.SerializationHelper;

import java.io.File;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class LineLevelClassifierServiceTest {

    @Test
    void loadFailureDoesNotLeaveServiceHalfTrained(@TempDir Path dir) throws Exception {
        File bundle = dir.resolve("bad-line.weka").toFile();
        // Classifier hop le nhung header null -> validate that bai.
        SerializationHelper.write(bundle.getAbsolutePath(),
                new Object[]{new Logistic(), new String[]{"f1"}, null});

        LineLevelClassifierService service = new LineLevelClassifierService("ml/unused.weka");
        assertThat(service.isTrained()).isFalse();

        assertThatThrownBy(() -> service.load(bundle))
                .isInstanceOf(IllegalStateException.class);

        // Truoc khi sua, classifier da bi gan truoc validate nen isTrained() == true
        // va AiLineDetectionService se tuong model san sang.
        assertThat(service.isTrained()).isFalse();
        assertThat(service.getFeatureNames()).isEmpty();
    }
}
