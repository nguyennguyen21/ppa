package makko.dev.application.service.classification;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class AiLineDetectionServiceTest {

    private final AiLineDetectionService service =
            new AiLineDetectionService(new LineLevelClassifierService("ml/nonexistent-line-model.weka"));

    private static final String CODE = String.join("\n",
            "int main() {",
            "    // TODO: optimize",
            "    return 0;",
            "",
            "}");

    @Test
    void heuristicOnlyReportsHeuristicSource() {
        List<AiLineDetectionService.LineSuspicion> lines =
                service.detectSuspiciousLines(CODE, "cpp", 0.0, 0.0);

        // 4 dong khong trong (dong trong bi loai).
        assertThat(lines).hasSize(4);
        assertThat(lines).extracting(AiLineDetectionService.LineSuspicion::scoreSource)
                .containsOnly("heuristic");
    }

    @Test
    void filePriorIsReflectedInSourceAndScore() {
        List<AiLineDetectionService.LineSuspicion> withoutPrior =
                service.detectSuspiciousLines(CODE, "cpp", 0.0, 0.0);
        List<AiLineDetectionService.LineSuspicion> withPrior =
                service.detectSuspiciousLines(CODE, "cpp", 0.0, 1.0);

        assertThat(withPrior).extracting(AiLineDetectionService.LineSuspicion::scoreSource)
                .containsOnly("file+heuristic");
        // File prior lam diem moi dong khong giam.
        for (int i = 0; i < withoutPrior.size(); i++) {
            assertThat(withPrior.get(i).score())
                    .isGreaterThanOrEqualTo(withoutPrior.get(i).score());
        }
    }

    @Test
    void nonFiniteFilePriorFallsBackToHeuristicWithoutNaN() {
        List<AiLineDetectionService.LineSuspicion> withoutPrior =
                service.detectSuspiciousLines(CODE, "cpp", 0.0, 0.0);
        List<AiLineDetectionService.LineSuspicion> withInvalidPrior =
                service.detectSuspiciousLines(CODE, "cpp", 0.0, Double.NaN);

        assertThat(withInvalidPrior).hasSameSizeAs(withoutPrior);
        assertThat(withInvalidPrior).extracting(AiLineDetectionService.LineSuspicion::scoreSource)
                .containsOnly("heuristic");
        assertThat(withInvalidPrior).extracting(AiLineDetectionService.LineSuspicion::score)
                .containsExactlyElementsOf(withoutPrior.stream()
                        .map(AiLineDetectionService.LineSuspicion::score).toList());
    }

    @Test
    void filePriorAboveOneIsClampedToOne() {
        List<AiLineDetectionService.LineSuspicion> atOne =
                service.detectSuspiciousLines(CODE, "cpp", 0.0, 1.0);
        List<AiLineDetectionService.LineSuspicion> aboveOne =
                service.detectSuspiciousLines(CODE, "cpp", 0.0, 5.0);

        assertThat(aboveOne).hasSameSizeAs(atOne);
        assertThat(aboveOne).extracting(AiLineDetectionService.LineSuspicion::score)
                .containsExactlyElementsOf(atOne.stream()
                        .map(AiLineDetectionService.LineSuspicion::score).toList());
    }

    @Test
    void negativeThresholdIsClampedSoEveryNonBlankLineIsReturned() {
        List<AiLineDetectionService.LineSuspicion> lines =
                service.detectSuspiciousLines(CODE, "cpp", -5.0, 0.0);

        assertThat(lines).hasSize(4);
        assertThat(lines).extracting(AiLineDetectionService.LineSuspicion::lineNumber)
                .containsExactly(1, 2, 3, 5);
    }

    @Test
    void nonFiniteThresholdFallsBackToDefaultInsteadOfDroppingEverything() {
        List<AiLineDetectionService.LineSuspicion> lines =
                service.detectSuspiciousLines(CODE, "cpp", Double.NaN, 0.0);

        // Khong nem loi; nguong NaN duoc thay bang DEFAULT_THRESHOLD (0.5).
        assertThat(lines).isNotNull();
        assertThat(lines).allSatisfy(l -> assertThat(l.score()).isGreaterThanOrEqualTo(0.5));
    }
}
