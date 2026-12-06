package makko.dev.application.service.ml.feature;

import makko.dev.application.service.ml.model.WekaClassificationService;
import makko.dev.application.service.snippet.analysis.FeatureEngineeringService;
import makko.dev.application.service.snippet.analysis.FeatureMetricsCalculationService;
import makko.dev.domain.entity.CodeFeatureMetrics;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Giai doan 3 - smoke test: huan luyen model THU NGHIEM 99 chieu (78 + 15 AST + 6 deep)
 * va so sanh voi baseline 78 chieu tren cung mot mau.
 *
 * <p>Khong ghi de model san pham, khong ghi DB. AST trong smoke test = 0 (khong co code/parser
 * cho tap mau nay), nen ket qua CHI kiem tra duong ong chay duoc, KHONG ket luan hieu qua
 * cua 15 feature AST. Muon danh gia that can chay tren dataset co ma nguon that.</p>
 */
class ResearchModelTrialTest {

    private record Sample(int label, String code) {}

    @Test
    void trainResearchModelAndCompareWithBaseline() throws Exception {
        List<Sample> samples = buildSamples();
        assertTrue(samples.size() >= 24);

        FeatureMetricsCalculationService metricsService = new FeatureMetricsCalculationService();
        FeatureEngineeringService feService = new FeatureEngineeringService();

        List<WekaClassificationService.TrainingSample> baseline = new ArrayList<>();
        List<WekaClassificationService.TrainingSample> research = new ArrayList<>();
        for (Sample s : samples) {
            CodeFeatureMetrics m = metricsService.calculateMetrics(s.code(), "cpp");
            baseline.add(new WekaClassificationService.TrainingSample(
                    s.label(), MlFeatureVectorBuilder.toVector(m, feService)));
            research.add(new WekaClassificationService.TrainingSample(
                    s.label(), ResearchFeatureVectorBuilder.build(m, feService, null, s.code())));
        }
        assertEquals(78, baseline.get(0).features.length);
        assertEquals(99, research.get(0).features.length);

        List<Integer> order = new ArrayList<>();
        for (int i = 0; i < samples.size(); i++) order.add(i);
        Collections.shuffle(order, new Random(42));
        int trainSize = (int) (order.size() * 0.75);
        List<WekaClassificationService.TrainingSample> bTrain = new ArrayList<>();
        List<WekaClassificationService.TrainingSample> rTrain = new ArrayList<>();
        List<WekaClassificationService.TrainingSample> bTest = new ArrayList<>();
        List<WekaClassificationService.TrainingSample> rTest = new ArrayList<>();
        for (int i = 0; i < order.size(); i++) {
            int idx = order.get(i);
            if (i < trainSize) {
                bTrain.add(baseline.get(idx));
                rTrain.add(research.get(idx));
            } else {
                bTest.add(baseline.get(idx));
                rTest.add(research.get(idx));
            }
        }

        WekaClassificationService baseModel = new WekaClassificationService("nonexistent.weka", 30);
        baseModel.train(bTrain, MlFeatureVectorBuilder.FEATURE_NAMES);
        WekaClassificationService researchModel = new WekaClassificationService("nonexistent.weka", 30);
        researchModel.train(rTrain, ResearchFeatureVectorBuilder.FEATURE_NAMES);
        assertTrue(baseModel.isTrained());
        assertTrue(researchModel.isTrained());

        Metrics bm = evaluate(baseModel, bTest);
        Metrics rm = evaluate(researchModel, rTest);

        StringBuilder report = new StringBuilder();
        report.append("note,AST values are zero in this smoke test; not an effectiveness result\n")
                .append("baselineFeatureCount,78\n")
                .append("researchFeatureCount,99\n")
                .append("trainSamples,").append(trainSize).append('\n')
                .append("testSamples,").append(bTest.size()).append('\n')
                .append("baselineAccuracy,").append(String.format("%.4f", bm.accuracy)).append('\n')
                .append("baselineRecallAI,").append(String.format("%.4f", bm.recallAi)).append('\n')
                .append("baselineFPR,").append(String.format("%.4f", bm.fpr)).append('\n')
                .append("researchAccuracy,").append(String.format("%.4f", rm.accuracy)).append('\n')
                .append("researchRecallAI,").append(String.format("%.4f", rm.recallAi)).append('\n')
                .append("researchFPR,").append(String.format("%.4f", rm.fpr)).append('\n');

        Path out = Path.of("build", "reports", "research_model");
        Files.createDirectories(out);
        Files.writeString(out.resolve("trial_summary.csv"), report.toString(), StandardCharsets.UTF_8);
        System.out.println(report);
    }

    private record Metrics(double accuracy, double recallAi, double fpr) {}

    private static Metrics evaluate(WekaClassificationService model,
                                    List<WekaClassificationService.TrainingSample> test) {
        int correct = 0, aiTotal = 0, aiFound = 0, humanTotal = 0, humanWrong = 0;
        for (WekaClassificationService.TrainingSample s : test) {
            WekaClassificationService.Prediction p = model.predictFull(s.features);
            if (p.isUnknown() || p.isUncertain()) continue;
            boolean ai = "ai".equalsIgnoreCase(p.label);
            boolean actualAi = s.label == 1;
            if (ai == actualAi) correct++;
            if (actualAi) {
                aiTotal++;
                if (ai) aiFound++;
            } else {
                humanTotal++;
                if (ai) humanWrong++;
            }
        }
        int n = test.size();
        return new Metrics(n == 0 ? 0 : correct / (double) n,
                aiTotal == 0 ? 0 : aiFound / (double) aiTotal,
                humanTotal == 0 ? 0 : humanWrong / (double) humanTotal);
    }

    private static List<Sample> buildSamples() {
        List<Sample> out = new ArrayList<>();
        String ai = """
                // Calculate the sum of elements
                int calculateSum(int elements[], int count) {
                    int totalSum = 0;
                    for (int currentIndex = 0; currentIndex < count; currentIndex++) {
                        totalSum += elements[currentIndex];
                    }
                    return totalSum;
                }
                """;
        String aiShort = """
                int f(int a[], int n) {
                    int s = 0;
                    for (int i = 0; i < n; i++) { s += a[i]; }
                    return s;
                }
                """;
        String aiRec = """
                // Calculate the sum recursively
                int calculateSum(int elements[], int count) {
                    if (count <= 0) { return 0; }
                    return calculateSum(elements, count - 1) + elements[count - 1];
                }
                """;
        String aiStl = """
                // Sum all values using STL
                int calculateSum(const std::vector<int>& values) {
                    int totalSum = 0;
                    for (const auto& value : values) { totalSum += value; }
                    return totalSum;
                }
                """;
        String aiMax = """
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
        String aiFlat = ai.replace("    ", "");

        for (String code : new String[] {ai, aiShort, aiRec, aiStl, aiMax, aiFlat}) {
            out.add(new Sample(1, code));
            out.add(new Sample(1, code.replace("//", "/*") .replaceAll("\\R", " ")));
        }

        String human = "int f(int*a,int n){int s=0;for(int i=0;i<n;i++)s+=a[i];return s;}\n";
        String humanCommented = """
                // tinh tong mang
                int tinhTong(int a[], int n){
                  int s=0;
                  for(int i=0;i<n;i++) s+=a[i];
                  return s;
                }
                """;
        String humanLong = """
                int tinhTongCacPhanTuTrongMang(int mangSoNguyen[], int soLuongPhanTu){
                  int tong = 0;
                  for(int chiSo = 0; chiSo < soLuongPhanTu; chiSo++) tong += mangSoNguyen[chiSo];
                  return tong;
                }
                """;
        String humanTemplate = """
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
        String humanStl = """
                #include <vector>
                #include <algorithm>
                int main(){
                  std::vector<int> v; int x;
                  while(std::cin>>x) v.push_back(x);
                  std::sort(v.begin(), v.end());
                  std::cout << v[0];
                }
                """;
        for (String code : new String[] {
                human, humanCommented, humanLong, humanTemplate, humanStl,
                human.replace("int f", "int sumArray")}) {
            out.add(new Sample(0, code));
            out.add(new Sample(0, code.replace(";", ";\n")));
        }
        return out;
    }
}
