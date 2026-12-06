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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Giai doan 4/5 (additive): kiem tra tong quat hoa tren cac bai DSA moi / code AI da sua
 * vaquet nguong ma KHONG train lai, KHONG ghi model, KHONG ghi DB.
 *
 * <p>Ma mau tu duong, khong phai du lieu that; ket qua dung de thay xu huong FPR/Recall,
 * khong dung de ket luan chung ve he thong.</p>
 */
class GeneralizationThresholdProbeTest {

    private record Case(String id, String group, int label, String code) {}

    private static final double[] THRESHOLDS = {0.40, 0.45, 0.50, 0.55, 0.60};

    @Test
    void probeGeneralizationAndThresholdSweep() throws Exception {
        List<Case> cases = buildCases();
        assertEquals(20, cases.size());

        FeatureMetricsCalculationService metricsService = new FeatureMetricsCalculationService();
        FeatureEngineeringService feService = new FeatureEngineeringService();
        WekaClassificationService model = new WekaClassificationService("ml/model_bundle.weka", 30);
        model.init();
        assertTrue(model.isTrained());

        List<double[]> vectors = new ArrayList<>();
        for (Case c : cases) {
            CodeFeatureMetrics m = metricsService.calculateMetrics(c.code(), "cpp");
            double[] v = MlFeatureVectorBuilder.toVector(m, feService);
            assertEquals(78, v.length);
            for (double d : v) assertTrue(Double.isFinite(d));
            vectors.add(v);
        }

        StringBuilder caseCsv = new StringBuilder("id,group,label\n");
        for (Case c : cases) {
            caseCsv.append(c.id()).append(',').append(c.group()).append(',')
                    .append(c.label() == 1 ? "AI" : "Human").append('\n');
        }

        StringBuilder sweep = new StringBuilder(
                "threshold,aiRecall,humanFPR,f1AI,uncertainRate,accuracyStrict\n");
        for (double t : THRESHOLDS) {
            model.setThresholds(t, 0.40, t);
            int aiTotal = 0, aiFound = 0, humanTotal = 0, humanWrong = 0, uncertain = 0, correct = 0;
            for (int i = 0; i < cases.size(); i++) {
                Case c = cases.get(i);
                WekaClassificationService.Prediction p = model.predictFull(vectors.get(i));
                if (p.isUnknown() || p.isUncertain()) {
                    uncertain++;
                    continue;
                }
                boolean predictedAi = "ai".equalsIgnoreCase(p.label);
                boolean actualAi = c.label() == 1;
                if (predictedAi == actualAi) correct++;
                if (actualAi) {
                    aiTotal++;
                    if (predictedAi) aiFound++;
                } else {
                    humanTotal++;
                    if (predictedAi) humanWrong++;
                }
            }
            double recall = aiTotal == 0 ? 0 : aiFound / (double) aiTotal;
            double precision = (aiFound + humanWrong) == 0 ? 0 : aiFound / (double) (aiFound + humanWrong);
            double f1 = (precision + recall) == 0 ? 0 : 2 * precision * recall / (precision + recall);
            sweep.append(String.format("%.2f,%.4f,%.4f,%.4f,%.4f,%.4f%n",
                    t, recall,
                    humanTotal == 0 ? 0 : humanWrong / (double) humanTotal,
                    f1, uncertain / (double) cases.size(), correct / (double) cases.size()));
        }

        Path out = Path.of("build", "reports", "generalization");
        Files.createDirectories(out);
        Files.writeString(out.resolve("cases.csv"), caseCsv.toString(), StandardCharsets.UTF_8);
        Files.writeString(out.resolve("threshold_sweep.csv"), sweep.toString(), StandardCharsets.UTF_8);
        System.out.println(sweep);
    }

    private static List<Case> buildCases() {
        List<Case> out = new ArrayList<>();
        // AI - bai DSA khac / model khac (8)
        out.add(new Case("G1", "AI_DSA", 1, """
                // Bubble sort implementation
                void bubbleSort(int values[], int size) {
                    for (int i = 0; i < size - 1; i++) {
                        for (int j = 0; j < size - i - 1; j++) {
                            if (values[j] > values[j + 1]) {
                                int temp = values[j];
                                values[j] = values[j + 1];
                                values[j + 1] = temp;
                            }
                        }
                    }
                }
                """));
        out.add(new Case("G2", "AI_DSA", 1, """
                // Binary search in sorted array
                int binarySearch(int values[], int size, int target) {
                    int left = 0;
                    int right = size - 1;
                    while (left <= right) {
                        int middle = left + (right - left) / 2;
                        if (values[middle] == target) { return middle; }
                        if (values[middle] < target) { left = middle + 1; }
                        else { right = middle - 1; }
                    }
                    return -1;
                }
                """));
        out.add(new Case("G3", "AI_DSA", 1, """
                // Factorial using recursion
                int factorial(int n) {
                    if (n <= 1) { return 1; }
                    return n * factorial(n - 1);
                }
                """));
        out.add(new Case("G4", "AI_DSA", 1, """
                // Fibonacci with dynamic programming
                int fibonacci(int n) {
                    if (n <= 1) { return n; }
                    int previous = 0;
                    int current = 1;
                    for (int index = 2; index <= n; index++) {
                        int next = previous + current;
                        previous = current;
                        current = next;
                    }
                    return current;
                }
                """));
        out.add(new Case("G5", "AI_DSA", 1, """
                // Sum all elements in a matrix
                int matrixSum(int matrix[][], int rows, int columns) {
                    int totalSum = 0;
                    for (int row = 0; row < rows; row++) {
                        for (int column = 0; column < columns; column++) {
                            totalSum += matrix[row][column];
                        }
                    }
                    return totalSum;
                }
                """));
        out.add(new Case("G6", "AI_DSA", 1, """
                // Greatest common divisor
                int gcd(int a, int b) {
                    while (b != 0) {
                        int remainder = a % b;
                        a = b;
                        b = remainder;
                    }
                    return a;
                }
                """));
        out.add(new Case("G7", "AI_DSA", 1, """
                // Count prime numbers up to n
                int countPrimes(int n) {
                    int count = 0;
                    for (int value = 2; value <= n; value++) {
                        bool isPrime = true;
                        for (int divisor = 2; divisor * divisor <= value; divisor++) {
                            if (value % divisor == 0) { isPrime = false; break; }
                        }
                        if (isPrime) { count++; }
                    }
                    return count;
                }
                """));
        out.add(new Case("G8", "AI_DSA", 1, """
                // Reverse a string using STL
                std::string reverseString(const std::string& text) {
                    std::string result = text;
                    std::reverse(result.begin(), result.end());
                    return result;
                }
                """));

        // AI da duoc nguoi chinh sua (6)
        out.add(new Case("H1", "AI_EDITED", 1, """
                void sort(int a[], int n) {
                  int s=0;
                  for(int i=0;i<n;i++){for(int j=0;j<n-1;j++){if(a[j]>a[j+1]){int t=a[j];a[j]=a[j+1];a[j+1]=t;}}}
                }
                """));
        out.add(new Case("H2", "AI_EDITED", 1, """
                int search(int a[], int n, int x){
                  int l=0,r=n-1;
                  while(l<=r){int m=(l+r)/2;if(a[m]==x)return m;if(a[m]<x)l=m+1;else r=m-1;}
                  return -1;
                }
                """));
        out.add(new Case("H3", "AI_EDITED", 1, """
                int fact(int n){
                        if(n<=1)return 1;
                                return n*fact(n-1);
                }
                """));
        out.add(new Case("H4", "AI_EDITED", 1, """
                int fib(int n){if(n<=1)return n;int a=0,b=1;for(int i=2;i<=n;i++){int c=a+b;a=b;b=c;}return b;}
                """));
        out.add(new Case("H5", "AI_EDITED", 1, """
                int tongMaTran(int a[][10], int m, int n){
                  // tinh tong
                  int s=0;
                  for(int i=0;i<m;i++) for(int j=0;j<n;j++) s+=a[i][j];
                  return s;
                }
                """));
        out.add(new Case("H6", "AI_EDITED", 1, """
                int gcd(int a,int b){
                  // tim uoc chung lon nhat
                  while(b){int r=a%b;a=b;b=r;}return a;
                }
                """));

        // Nguoi viet (6)
        out.add(new Case("U1", "HUMAN", 0, """
                #include <stdio.h>
                int main(){int n;scanf("%d",&n);int s=0;for(int i=0;i<n;i++)s+=i;printf("%d",s);return 0;}
                """));
        out.add(new Case("U2", "HUMAN", 0, """
                // tinh tong cac so tu 1 den n
                int tinhTong(int n){
                  int s=0;
                  for(int i=1;i<=n;i++) s=s+i;
                  return s;
                }
                """));
        out.add(new Case("U3", "HUMAN", 0, """
                int sapXep(int a[],int n){int i,j,t;for(i=0;i<n;i++)for(j=i+1;j<n;j++)if(a[i]>a[j]){t=a[i];a[i]=a[j];a[j]=t;}}
                """));
        out.add(new Case("U4", "HUMAN", 0, """
                #include <iostream>
                using namespace std;
                int main(){
                  int n; cin>>n;
                  int a[100];
                  for(int i=0;i<n;i++) cin>>a[i];
                  cout<<a[n/2];
                  return 0;
                }
                """));
        out.add(new Case("U5", "HUMAN", 0, """
                #include <vector>
                #include <algorithm>
                int main(){
                  std::vector<int> v; int x;
                  while(std::cin>>x) v.push_back(x);
                  std::sort(v.begin(), v.end());
                  std::cout << v[0];
                }
                """));
        out.add(new Case("U6", "HUMAN", 0, """
                int timKiem(int a[],int n,int x){
                  for(int i=0;i<n;i++)
                    if(a[i]==x) return i;
                  return -1;
                }
                """));
        return out;
    }
}
