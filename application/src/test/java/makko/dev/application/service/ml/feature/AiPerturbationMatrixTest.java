package makko.dev.application.service.ml.feature;

import makko.dev.application.service.ml.model.WekaClassificationService;
import makko.dev.application.service.snippet.analysis.FeatureEngineeringService;
import makko.dev.application.service.snippet.analysis.FeatureMetricsCalculationService;
import makko.dev.domain.entity.CodeFeatureMetrics;
import org.junit.jupiter.api.Test;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Giai đoan 1: ma tran 30 truong hop bien doi, GIU NGUYEN model 54 feature va nguong 0.5.
 *
 * <p>Khong sua model, khong ghi DB. Ket duoc ghi vao build/reports/ai_perturbation/
 * de phan tich Recall AI, FPR, ty le trung gian va ket qua theo nhom bien doi.</p>
 */
class AiPerturbationMatrixTest {

    private record Case(String id, String group, String expected, String note, String code) {}

    private static final String AI_BASE = """
            // Calculate the sum of elements
            int calculateSum(int elements[], int count) {
                int totalSum = 0;
                for (int currentIndex = 0; currentIndex < count; currentIndex++) {
                    totalSum = totalSum + elements[currentIndex];
                }
                return totalSum;
            }
            """;

    private static final String HUMAN_BASE =
            "int f(int*a,int n){int s=0;for(int i=0;i<n;i++)s+=a[i];return s;}\n";

    @Test
    void run30CaseMatrixAndWriteReport() throws Exception {
        List<Case> cases = buildCases();
        assertEquals(30, cases.size());
        assertEquals(30, cases.stream().map(Case::id).distinct().count());

        FeatureMetricsCalculationService metricsService = new FeatureMetricsCalculationService();
        FeatureEngineeringService feService = new FeatureEngineeringService();
        WekaClassificationService model = new WekaClassificationService("ml/model_bundle.weka", 30);
        model.init();
        boolean trained = model.isTrained();

        StringBuilder csv = new StringBuilder("id,group,expected,note,pAI,result,correct,maxDeepSignal\n");
        Map<String, double[]> perGroup = new LinkedHashMap<>();

        double aiFound = 0, aiTotal = 0, humanFalsePositive = 0, humanTotal = 0, uncertain = 0;
        for (Case c : cases) {
            CodeFeatureMetrics m = metricsService.calculateMetrics(c.code(), "cpp");
            double[] vec = MlFeatureVectorBuilder.toVector(m, feService);
            assertEquals(78, vec.length);
            for (double v : vec) assertTrue(Double.isFinite(v), "vector chua gia tri khong finite: " + c.id());

            double p = -1.0;
            String result = "MODEL_UNAVAILABLE";
            if (trained) {
                WekaClassificationService.Prediction pred = model.predictFull(vec);
                if (!pred.isUnknown()) {
                    p = pred.probAi;
                    result = pred.isUncertain() ? "UNKNOWN" : pred.label;
                }
            }

            String correctness = "";
            if (p >= 0) {
                if ("UNKNOWN".equalsIgnoreCase(result)) uncertain++;
                boolean expectedAi = "AI".equalsIgnoreCase(c.expected());
                boolean predictedAi = "AI".equalsIgnoreCase(result);
                if (expectedAi) {
                    aiTotal++;
                    if (predictedAi) aiFound++;
                } else if ("Human".equalsIgnoreCase(c.expected())) {
                    humanTotal++;
                    if (predictedAi) humanFalsePositive++;
                }
                perGroup.computeIfAbsent(c.group(), k -> new double[3])[0] += p;
                perGroup.get(c.group())[1]++;
                if (predictedAi && expectedAi) perGroup.get(c.group())[2]++;
                correctness = String.valueOf(expectedAi == predictedAi);
            }

            double maxSignal = max(DeepSignalFeatureExtractor.extract(c.code()).toArray());
            csv.append(c.id()).append(',').append(c.group()).append(',')
                    .append(c.expected()).append(',').append(c.note()).append(',')
                    .append(p < 0 ? "" : String.format("%.4f", p)).append(',')
                    .append(result).append(',').append(correctness).append(',')
                    .append(String.format("%.4f", maxSignal)).append('\n');
        }

        Path out = Path.of("build", "reports", "ai_perturbation");
        Files.createDirectories(out);
        Files.writeString(out.resolve("matrix_results.csv"), csv.toString(), StandardCharsets.UTF_8);

        StringBuilder summary = new StringBuilder();
        summary.append("modelTrained=").append(trained).append('\n')
                .append("cases=").append(cases.size()).append('\n')
                .append("aiRecall=").append(aiTotal == 0 ? "n/a" : String.format("%.4f", aiFound / aiTotal)).append('\n')
                .append("humanFPR=").append(humanTotal == 0 ? "n/a" : String.format("%.4f", humanFalsePositive / humanTotal)).append('\n')
                .append("uncertainCount=").append((long) uncertain).append('\n');
        for (Map.Entry<String, double[]> e : perGroup.entrySet()) {
            double[] v = e.getValue();
            summary.append("group=").append(e.getKey())
                    .append(" meanP=").append(String.format("%.4f", v[0] / v[1]))
                    .append(" n=").append((long) v[1]).append('\n');
        }
        Files.writeString(out.resolve("summary.txt"), summary.toString(), StandardCharsets.UTF_8);
        System.out.println(summary);
    }

    private static double max(double[] values) {
        double m = 0;
        for (double v : values) if (Double.isFinite(v)) m = Math.max(m, v);
        return m;
    }

    private static List<Case> buildCases() {
        List<Case> out = new ArrayList<>();
        // A - AI nguyen ban (5)
        out.add(new Case("A1", "A", "AI", "AI co comment", AI_BASE));
        out.add(new Case("A2", "A", "AI", "AI khong comment", stripComments(AI_BASE)));
        out.add(new Case("A3", "A", "AI", "AI ngan gon", shortNames(AI_BASE)));
        out.add(new Case("A4", "A", "AI", "AI nhieu ham", manyFunctions(AI_BASE)));
        out.add(new Case("A5", "A", "AI", "AI dung STL", stlVersion()));

        // B - AI da bien doi (8)
        out.add(new Case("B1", "B", "AI", "xoa comment", stripComments(AI_BASE)));
        out.add(new Case("B2", "B", "AI", "doi ten bien/ham", shortNames(AI_BASE)));
        out.add(new Case("B3", "B", "AI", "doi thu le/xuong dong", reformat(AI_BASE)));
        out.add(new Case("B4", "B", "AI", "for sang while", forToWhile(AI_BASE)));
        out.add(new Case("B5", "B", "AI", "vong lap sang de quy", recursiveVersion()));
        out.add(new Case("B6", "B", "AI", "thay cau truc dieu kien", conditionVersion()));
        out.add(new Case("B7", "B", "AI", "tach/gop ham", manyFunctions(stripComments(AI_BASE))));
        out.add(new Case("B8", "B", "AI", "doi khai bao bien", compactDeclaration(AI_BASE)));
        out.add(new Case("B9", "B", "AI", "AI dung ten a,b,i,j", shortNames(stripComments(AI_BASE))));
        out.add(new Case("B10", "B", "AI", "AI co tinh khong dong nhat phong cach", inconsistentStyle()));

        // C - AI + nguoi (5)
        out.add(new Case("C1", "C", "AI", "nguoi sua dinh dang", reformat(AI_BASE)));
        out.add(new Case("C2", "C", "AI", "nguoi doi ten bien", shortNames(AI_BASE)));
        out.add(new Case("C3", "C", "AI", "nguoi viet lai mot phan", partialRewrite()));
        out.add(new Case("C4", "C", "AI", "nguoi khung + AI ham", humanSkeletonAiFunction()));
        out.add(new Case("C5", "C", "AI", "AI goi y doan, nguoi phan con lai", mixedSuggestion()));

        // D - nguoi de bi nhan nham (5)
        out.add(new Case("D1", "D", "Human", "nguoi viet sach", HUMAN_BASE));
        out.add(new Case("D2", "D", "Human", "nguoi comment day du", humanCommented()));
        out.add(new Case("D3", "D", "Human", "nguoi ten bien dai", humanLongNames()));
        out.add(new Case("D4", "D", "Human", "nguoi dung STL thanh thao", humanStl()));
        out.add(new Case("D5", "D", "Human", "nguoi theo mau giao trinh", humanTemplate()));

        // E - tong quat hoa (5)
        out.add(new Case("E1", "E", "AI", "AI tu model da co", AI_BASE));
        out.add(new Case("E2", "E", "AI", "AI tu model chua co", shortNames(stripComments(AI_BASE))));
        out.add(new Case("E3", "E", "AI", "AI bai DSA khac", dsaProblem()));
        out.add(new Case("E4", "E", "AI", "AI loi cu phap", syntaxError()));
        out.add(new Case("E5", "E", "AI", "AI thieu chuc nang", missingFeature()));
        return out;
    }

    // ---- bien doi don gian ----

    private static String stripComments(String s) {
        return s.replaceAll("(?m)^\\s*//.*\\R?", "")
                .replaceAll("(?s)/\\*.*?\\*/", "");
    }

    private static String shortNames(String s) {
        return s.replace("calculateSum", "f")
                .replace("elements", "a")
                .replace("count", "n")
                .replace("totalSum", "s")
                .replace("currentIndex", "i");
    }

    private static String reformat(String s) {
        String[] lines = s.split("\\R", -1);
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < lines.length; i++) {
            String l = lines[i];
            int indent = 0;
            while (indent < l.length() && l.charAt(indent) == ' ') indent++;
            String body = l.substring(indent);
            b.append((i % 2 == 0 ? "  " : "\t").repeat(indent / 4)).append(body).append('\n');
        }
        return b.toString();
    }

    private static String inconsistentStyle() {
        return """
                // Calculate the sum of elements
                int f(int a[], int n)
                {
                  int s=0;
                    for(int i=0;i<n;i++) {
                        s += a[i];
                      }
                        return s;
                }
                """;
    }

    private static String compactDeclaration(String s) {
        return s.replace("int totalSum = 0;", "int totalSum=0;")
                .replace("for (int currentIndex = 0;", "for(int currentIndex=0;");
    }

    private static String forToWhile(String s) {
        return s.replace(
                "for (int currentIndex = 0; currentIndex < count; currentIndex++) {\n"
                        + "        totalSum = totalSum + elements[currentIndex];\n"
                        + "    }",
                "int currentIndex = 0;\n"
                        + "    while (currentIndex < count) {\n"
                        + "        totalSum += elements[currentIndex];\n"
                        + "        currentIndex++;\n"
                        + "    }");
    }

    private static String manyFunctions(String s) {
        return s + "\n// Validate input\n"
                + "bool isValid(int count) { return count > 0; }\n"
                + "// Print result\n"
                + "void printResult(int value) { std::cout << value; }\n";
    }

    // ---- mau code rieng ----

    private static String stlVersion() {
        return """
                // Sum all values using STL
                int calculateSum(const std::vector<int>& values) {
                    int totalSum = 0;
                    for (const auto& value : values) {
                        totalSum += value;
                    }
                    return totalSum;
                }
                """;
    }

    private static String recursiveVersion() {
        return """
                // Calculate the sum recursively
                int calculateSum(int elements[], int count) {
                    if (count <= 0) { return 0; }
                    return calculateSum(elements, count - 1) + elements[count - 1];
                }
                """;
    }

    private static String conditionVersion() {
        return """
                int calculateSum(int elements[], int count) {
                    int totalSum = 0;
                    for (int currentIndex = 0; currentIndex < count; currentIndex++) {
                        if (elements[currentIndex] != 0) {
                            totalSum += elements[currentIndex];
                        } else {
                            totalSum += 0;
                        }
                    }
                    return totalSum;
                }
                """;
    }

    private static String partialRewrite() {
        return """
                // Calculate the sum of elements
                int calculateSum(int elements[], int count) {
                    int s = 0;
                    for (int i = 0; i < count; i++) { s += elements[i]; }
                    return s;
                }
                """;
    }

    private static String humanSkeletonAiFunction() {
        return """
                #include <iostream>
                int main() {
                    int a[5] = {1,2,3,4,5};
                    // Calculate the sum of elements
                    int calculateSum(int elements[], int count) {
                        int totalSum = 0;
                        for (int currentIndex = 0; currentIndex < count; currentIndex++) {
                            totalSum += elements[currentIndex];
                        }
                        return totalSum;
                    }
                    std::cout << calculateSum(a, 5);
                    return 0;
                }
                """;
    }

    private static String mixedSuggestion() {
        return """
                int f(int*a,int n){
                  // Calculate the sum of elements
                  int totalSum = 0;
                  for (int i = 0; i < n; i++) { totalSum += a[i]; }
                  return totalSum;
                }
                """;
    }

    private static String humanCommented() {
        return """
                // tinh tong mang
                int tinhTong(int a[], int n){
                  int s=0;
                  for(int i=0;i<n;i++) s+=a[i];
                  return s;
                }
                """;
    }

    private static String humanLongNames() {
        return """
                int tinhTongCacPhanTuTrongMang(int mangSoNguyen[], int soLuongPhanTu){
                  int tong = 0;
                  for(int chiSo = 0; chiSo < soLuongPhanTu; chiSo++) tong += mangSoNguyen[chiSo];
                  return tong;
                }
                """;
    }

    private static String humanStl() {
        return """
                #include <vector>
                #include <algorithm>
                int main(){
                  std::vector<int> v; int x;
                  while(std::cin>>x) v.push_back(x);
                  std::sort(v.begin(), v.end());
                  std::cout << v[0];
                }
                """;
    }

    private static String humanTemplate() {
        return """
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
                """;
    }

    private static String dsaProblem() {
        return """
                // Find the maximum element
                int findMaximum(int values[], int size) {
                    if (size <= 0) { return 0; }
                    int maximumValue = values[0];
                    for (int index = 1; index < size; index++) {
                        if (values[index] > maximumValue) { maximumValue = values[index]; }
                    }
                    return maximumValue;
                }
                """;
    }

    private static String syntaxError() {
        return """
                // Calculate the sum of elements
                int calculateSum(int elements[], int count) {
                    int totalSum = 0;
                    for (int currentIndex = 0; currentIndex < count; currentIndex++) {
                        totalSum += elements[currentIndex];
                    }
                    return totalSum
                }
                """;
    }

    private static String missingFeature() {
        return """
                // Calculate the sum of elements
                int calculateSum(int elements[], int count) {
                    int totalSum = 0;
                    for (int currentIndex = 0; currentIndex < count - 1; currentIndex++) {
                        totalSum += elements[currentIndex];
                    }
                    return totalSum;
                }
                """;
    }
}
