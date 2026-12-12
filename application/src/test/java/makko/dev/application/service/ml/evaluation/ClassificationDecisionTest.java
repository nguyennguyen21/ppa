package makko.dev.application.service.ml.evaluation;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class ClassificationDecisionTest {

    @Test
    void boundaryBelongsToUncertainAndAiThresholdDrivesAi() {
        // [0, 0.40) = human, [0.40, 0.50) = trung gian, [0.50, 1] = ai.
        assertThat(ClassificationDecision.decide(0.39, 0.40, 0.50))
                .isEqualTo(ClassificationDecision.HUMAN);
        assertThat(ClassificationDecision.decide(0.40, 0.40, 0.50))
                .isEqualTo(ClassificationDecision.UNCERTAIN);
        assertThat(ClassificationDecision.decide(0.49, 0.40, 0.50))
                .isEqualTo(ClassificationDecision.UNCERTAIN);
        assertThat(ClassificationDecision.decide(0.50, 0.40, 0.50))
                .isEqualTo(ClassificationDecision.AI);
    }

    @Test
    void sixArgOverloadUsesAiThresholdAsSourceOfTruth() {
        // uncertainHigh lech nhung aiThreshold van la nguong quyet dinh AI.
        assertThat(ClassificationDecision.decide(0.55, 0.55, 0.40, 0.90, true, true))
                .isEqualTo(ClassificationDecision.AI);
        assertThat(ClassificationDecision.decide(0.54, 0.55, 0.40, 0.90, true, true))
                .isEqualTo(ClassificationDecision.UNCERTAIN);
    }

    @Test
    void missingModelOrInvalidDataReturnsExplicitState() {
        assertThat(ClassificationDecision.decide(0.90, 0.50, 0.40, 0.50, false, true))
                .isEqualTo(ClassificationDecision.UNKNOWN);
        assertThat(ClassificationDecision.decide(0.90, 0.50, 0.40, 0.50, true, false))
                .isEqualTo(ClassificationDecision.INSUFFICIENT_DATA);
    }

    @Test
    void invalidProbabilityOrThresholdReturnsInsufficientData() {
        assertThat(ClassificationDecision.decide(Double.NaN, 0.50, 0.40))
                .isEqualTo(ClassificationDecision.INSUFFICIENT_DATA);
        assertThat(ClassificationDecision.decide(1.01, 0.40, 0.50))
                .isEqualTo(ClassificationDecision.INSUFFICIENT_DATA);
        assertThat(ClassificationDecision.decide(0.50, Double.NaN, 0.40, Double.NaN, true, true))
                .isEqualTo(ClassificationDecision.INSUFFICIENT_DATA);
    }

    @Test
    void lowBoundaryAboveAiBoundaryDoesNotChangeAiThreshold() {
        assertThat(ClassificationDecision.decide(0.49, 0.50, 0.80))
                .isEqualTo(ClassificationDecision.HUMAN);
    }
}
