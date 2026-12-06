package makko.dev.application.service.ml.semisupervised;

import makko.dev.application.service.ml.model.WekaClassificationService;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class PseudoLabelingServiceTest {

    @Test
    void acceptsHighConfidenceAndRejectsUncertain() {
        PseudoLabelingService svc = new PseudoLabelingService();
        List<double[]> unlabeled = List.of(
                new double[]{0.95},
                new double[]{0.05},
                new double[]{0.50}
        );
        var res = svc.pseudoLabel(x -> x[0], unlabeled, 0.9);
        assertThat(res.accepted).hasSize(2);
        assertThat(res.rejected).isEqualTo(1);
        assertThat(res.confidences).hasSize(2);
    }

    @Test
    void handlesNullAndEmpty() {
        PseudoLabelingService svc = new PseudoLabelingService();
        var res = svc.pseudoLabel(x -> 0.5, null, 0.9);
        assertThat(res.accepted).isEmpty();
        assertThat(res.rejected).isEqualTo(0);
    }
}
