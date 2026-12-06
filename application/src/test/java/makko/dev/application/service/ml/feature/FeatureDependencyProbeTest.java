package makko.dev.application.service.ml.feature;

import makko.dev.application.service.ml.model.WekaClassificationService;
import makko.dev.application.service.snippet.analysis.FeatureEngineeringService;
import makko.dev.application.service.snippet.analysis.FeatureMetricsCalculationService;
import makko.dev.domain.entity.CodeFeatureMetrics;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Giai đoan 2 (phan tich phu thuoc, KHONG train lai):
 * dat ve 0 cac nhom feature de dang thao tung (comment / naming / formatting),
 * roi do do dich cua P(AI) tren cung mot doan code.
 *
 * <p>Khac voi AblationStudyService (huan luyen lai 4 model): o day model giu nguyen,
 * chi thay doi gia tri dau vao. Khong ghi DB, khong doi model.</p>
 */
class FeatureDependencyProbeTest {

    private static final Map<String, String[]> GROUPS = new LinkedHashMap<>();
    static {
        GROUPS.put("comment", new String[] {
                "commentRatio", "commentDensity", "commentPerFunction", "commentPerStatement",
                "commentNamingSynergy", "commentComplexityRatio", "hasAnyComment", "commentWordDensity"});
        GROUPS.put("naming", new String[] {
                "functionNamingConsistency", "variableNamingConsistency", "classNamingConsistency",
                "constantNamingConsistency", "functionNameLengthAvg", "variableNameLengthAvg",
                "namingLengthDiff", "namingLengthRatio", "perfectNaming", "perfectVarNaming",
                "shortVarNames", "shortFuncNames", "namingQualityScore"});
        GROUPS.put("formatting", new String[] {
                "averageLineLength", "blankLineRatio", "whitespaceRatio",
                "lineLengthStdDev", "maxLineLength", "indentationVariance"});
    }

    @Test
    void probeFeatureDependencyOnCurrentModel() throws Exception {
        FeatureMetricsCalculationService metricsService = new FeatureMetricsCalculationService();
        FeatureEngineeringService feService = new FeatureEngineeringService();
        WekaClassificationService model = new WekaClassificationService("ml/model_bundle.weka", 30);
        model.init();

        StringBuilder csv = new StringBuilder("sample,scenario,pAI,deltaP,result\n");
        for (Map.Entry<String, String> sample : samples().entrySet()) {
            CodeFeatureMetrics m = metricsService.calculateMetrics(sample.getValue(), "cpp");
            double[] base = MlFeatureVectorBuilder.toVector(m, feService);
            assertEquals(78, base.length);
            for (double v : base) assertTrue(Double.isFinite(v));
            double baseP = model.isTrained() ? probability(model, base) : -1;

            csv.append(sample.getKey()).append(",baseline,")
                    .append(fmt(baseP)).append(",0,").append(result(model, base)).append('\n');

            for (Map.Entry<String, String[]> group : GROUPS.entrySet()) {
                double[] ablated = zero(base, group.getValue());
                double p = model.isTrained() ? probability(model, ablated) : -1;
                csv.append(sample.getKey()).append(",without_").append(group.getKey()).append(',')
                        .append(fmt(p)).append(',').append(fmt(baseP - p)).append(',')
                        .append(result(model, ablated)).append('\n');
            }

            double[] all = base.clone();
            for (String[] group : GROUPS.values()) zeroInPlace(all, group);
            double p = model.isTrained() ? probability(model, all) : -1;
            csv.append(sample.getKey()).append(",without_all_three,")
                    .append(fmt(p)).append(',').append(fmt(baseP - p)).append(',')
                    .append(result(model, all)).append('\n');
        }

        Path out = Path.of("build", "reports", "feature_ablation");
        Files.createDirectories(out);
        Files.writeString(out.resolve("feature_dependency.csv"), csv.toString(), StandardCharsets.UTF_8);
        System.out.println("Feature dependency probe written to " + out.resolve("feature_dependency.csv"));
    }

    private static Map<String, String> samples() {
        Map<String, String> m = new LinkedHashMap<>();
        m.put("ai_commented", """
                // Calculate the sum of elements
                int calculateSum(int elements[], int count) {
                    int totalSum = 0;
                    for (int currentIndex = 0; currentIndex < count; currentIndex++) {
                        totalSum += elements[currentIndex];
                    }
                    return totalSum;
                }
                """);
        m.put("ai_no_comment", """
                int calculateSum(int elements[], int count) {
                    int totalSum = 0;
                    for (int currentIndex = 0; currentIndex < count; currentIndex++) {
                        totalSum += elements[currentIndex];
                    }
                    return totalSum;
                }
                """);
        m.put("ai_short_names", """
                int f(int a[], int n) {
                    int s = 0;
                    for (int i = 0; i < n; i++) { s += a[i]; }
                    return s;
                }
                """);
        m.put("ai_flat_format", """
                int calculateSum(int elements[], int count) {
                int totalSum = 0;
                for (int currentIndex = 0; currentIndex < count; currentIndex++) {
                totalSum += elements[currentIndex];
                }
                return totalSum;
                }
                """);
        m.put("human_clean", """
                #include <iostream>
                using namespace std;
                int main(){
                  int n; cin >> n;
                  int a[100];
                  for(int i=1;i<=n;i++) cin >> a[i];
                  int s=0;
                  for(int i=1;i<=n;i++) s=s+a[i];
                  cout << s;
                  return 0;
                }
                """);
        return m;
    }

    private static double[] zero(double[] base, String[] names) {
        double[] copy = base.clone();
        zeroInPlace(copy, names);
        return copy;
    }

    private static void zeroInPlace(double[] vector, String[] names) {
        for (String name : names) {
            int idx = MlFeatureVectorBuilder.indexOf(name);
            if (idx >= 0 && idx < vector.length) vector[idx] = 0.0;
        }
    }

    private static double probability(WekaClassificationService model, double[] vec) {
        WekaClassificationService.Prediction p = model.predictFull(vec);
        return p.isUnknown() ? -1 : p.probAi;
    }

    private static String result(WekaClassificationService model, double[] vec) {
        if (!model.isTrained()) return "MODEL_UNAVAILABLE";
        WekaClassificationService.Prediction p = model.predictFull(vec);
        if (p.isUnknown()) return "UNKNOWN";
        return p.isUncertain() ? "UNKNOWN" : p.label;
    }

    private static String fmt(double v) {
        return Double.compare(v, -1.0) == 0 ? "" : String.format("%.4f", v);
    }
}
