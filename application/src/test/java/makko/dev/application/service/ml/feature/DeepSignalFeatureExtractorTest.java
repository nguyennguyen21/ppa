package makko.dev.application.service.ml.feature;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Kiem tra 6 dac trung nghiên cuu moi (doc lap voi vector 78 chieu). */
class DeepSignalFeatureExtractorTest {

    @Test
    void featureNamesAndDescriptionsAreAligned() {
        assertEquals(6, DeepSignalFeatureExtractor.FEATURE_NAMES.length);
        assertEquals(6, DeepSignalFeatureExtractor.FEATURE_DESCRIPTIONS.length);
    }

    @Test
    void emptyCodeReturnsZeros() {
        DeepSignalFeatureExtractor.DeepSignals s = DeepSignalFeatureExtractor.extract(null);
        for (double v : s.toArray()) assertEquals(0.0, v, 1e-12);
        s = DeepSignalFeatureExtractor.extract("");
        for (double v : s.toArray()) assertEquals(0.0, v, 1e-12);
    }

    @Test
    void redundantCommentScoresHigherThanAbstractComment() {
        String redundant = "// sum equals sum plus value\nint sum = sum + value;\n";
        String abstractComment = "// accumulate total\nint sum = sum + value;\n";
        DeepSignalFeatureExtractor.DeepSignals a = DeepSignalFeatureExtractor.extract(redundant);
        DeepSignalFeatureExtractor.DeepSignals b = DeepSignalFeatureExtractor.extract(abstractComment);
        assertTrue(a.commentCodeRedundancy >= b.commentCodeRedundancy,
                "comment lap lai code phai co diem cao hon");
    }

    @Test
    void redundantExpressionsAreDetected() {
        String clean = "int f(int x) { return x; }\n";
        String redundant = "int f(int x) { if (x == true) return 1; else return 0; }\n";
        DeepSignalFeatureExtractor.DeepSignals a = DeepSignalFeatureExtractor.extract(clean);
        DeepSignalFeatureExtractor.DeepSignals b = DeepSignalFeatureExtractor.extract(redundant);
        assertTrue(b.redundantExpressionRatio > a.redundantExpressionRatio);
    }

    @Test
    void edgeCasesAndPatternSignalsStayInUnitRange() {
        String code = "int f(int *a, int n) {\n"
                + "  if (a == nullptr || n <= 0) return 0;\n"
                + "  if (n == 1) return a[0];\n"
                + "  return f(a, n - 1) + a[n - 1];\n"
                + "}\n";
        DeepSignalFeatureExtractor.DeepSignals s = DeepSignalFeatureExtractor.extract(code);
        assertTrue(s.edgeCaseHandlingScore > 0.0);
        for (double v : s.toArray()) {
            assertTrue(!Double.isNaN(v) && !Double.isInfinite(v));
            assertTrue(v >= 0.0 && v <= 1.0, "gia tri phai nam trong [0,1]: " + v);
        }
    }

    @Test
    void toMapMatchesFeatureNames() {
        String code = "int main() { int x = 0; return x; }\n";
        DeepSignalFeatureExtractor.DeepSignals s = DeepSignalFeatureExtractor.extract(code);
        assertEquals(6, s.toMap().size());
        double[] values = s.toArray();
        for (int i = 0; i < values.length; i++) {
            assertEquals(values[i], s.toMap().get(DeepSignalFeatureExtractor.FEATURE_NAMES[i]), 1e-12);
        }
    }
}
