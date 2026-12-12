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

    @Test
    void clampsInvalidThresholdSoMidScoresAreNotLabeledAi() {
        PseudoLabelingService svc = new PseudoLabelingService();
        List<double[]> unlabeled = List.of(
                new double[]{0.90},
                new double[]{0.10},
                new double[]{0.40}
        );
        // Nguong 0.3 (< 0.5) tung khien diem 0.4 bi gan nhan AI voi do tin cay
        // 0.4. Sau khi clamp nguong thuc te la 0.5, 0.4 khong con la AI.
        var res = svc.pseudoLabel(x -> x[0], unlabeled, 0.3);
        assertThat(res.accepted).hasSize(3);
        int labelFor04 = res.accepted.stream()
                .filter(s -> s.features[0] == 0.40)
                .findFirst().orElseThrow().label;
        assertThat(labelFor04).isEqualTo(0);
    }
}
