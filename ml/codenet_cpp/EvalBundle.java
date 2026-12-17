import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import makko.dev.application.service.ml.feature.MlFeatureVectorBuilder;
import makko.dev.application.service.ml.model.WekaClassificationService;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

/**
 * Danh gia mot bundle .weka bang chinh WekaClassificationService cua he thong
 * (nap bundle + predictFull theo ten feature), tren cac file feature jsonl.
 *
 * Dung: java EvalBundle <bundle.weka> <features.jsonl> [<features.jsonl> ...]
 */
public class EvalBundle {

    public static void main(String[] args) throws Exception {
        File bundle = new File(args[0]);
        WekaClassificationService svc = new WekaClassificationService(bundle.getAbsolutePath(), 30);
        svc.load(bundle);
        System.out.printf("bundle=%s version=%s features=%d thr=%.2f%n",
                bundle.getName(), svc.getModelVersion(), svc.getFeatureNames().length,
                svc.getAiThreshold());

        for (int a = 1; a < args.length; a++) {
            Map<String, List<double[]>> bySource = new LinkedHashMap<>();
            ObjectMapper om = new ObjectMapper();
            try (BufferedReader br = new BufferedReader(new InputStreamReader(
                    new FileInputStream(args[a]), StandardCharsets.UTF_8))) {
                String line;
                while ((line = br.readLine()) != null) {
                    if (line.isBlank()) continue;
                    JsonNode n = om.readTree(line);
                    String src = n.path("source").asText("?");
                    int label = n.path("label").asInt();
                    Map<String, Double> f = new LinkedHashMap<>();
                    var it = n.path("features").fields();
                    while (it.hasNext()) {
                        var e = it.next();
                        f.put(e.getKey(), e.getValue().asDouble(0.0));
                    }
                    double[] full = new double[MlFeatureVectorBuilder.FULL_FEATURE_NAMES.length];
                    for (int i = 0; i < full.length; i++) {
                        full[i] = f.getOrDefault(MlFeatureVectorBuilder.FULL_FEATURE_NAMES[i], 0.0);
                    }
                    double p = svc.predictFull(full).probAi;
                    bySource.computeIfAbsent(src, k -> new ArrayList<>()).add(new double[]{label, p});
                }
            }
            String file = new File(args[a]).getName();
            for (var e : bySource.entrySet()) {
                report(file, e.getKey(), e.getValue());
            }
        }
    }

    static void report(String file, String source, List<double[]> rows) {
        int ai = 0, human = 0, tp = 0, fp = 0;
        double[] probs = new double[rows.size()];
        int[] labels = new int[rows.size()];
        for (int i = 0; i < rows.size(); i++) {
            double[] r = rows.get(i);
            int y = (int) r[0];
            probs[i] = r[1];
            labels[i] = y;
            if (y == 1) {
                ai++;
                if (r[1] >= 0.5) tp++;
            } else {
                human++;
                if (r[1] >= 0.5) fp++;
            }
        }
        System.out.printf("  %-24s %-22s n=%5d ai=%4d human=%4d  recall=%-6s fpr=%-6s auc=%.3f%n",
                file, source, rows.size(), ai, human,
                ai == 0 ? "-" : String.format("%.3f", 1.0 * tp / ai),
                human == 0 ? "-" : String.format("%.3f", 1.0 * fp / human),
                auc(probs, labels));
    }

    static double auc(double[] p, int[] y) {
        int pos = 0, neg = 0;
        for (int v : y) {
            if (v == 1) pos++; else neg++;
        }
        if (pos == 0 || neg == 0) return 0.5;
        Integer[] idx = new Integer[p.length];
        for (int i = 0; i < idx.length; i++) idx[i] = i;
        Arrays.sort(idx, (a, b) -> Double.compare(p[a], p[b]));
        double rankSum = 0;
        int i = 0;
        while (i < idx.length) {
            int j = i;
            while (j + 1 < idx.length && p[idx[j + 1]] == p[idx[i]]) j++;
            double avgRank = (i + j) / 2.0 + 1;
            for (int k = i; k <= j; k++) {
                if (y[idx[k]] == 1) rankSum += avgRank;
            }
            i = j + 1;
        }
        return (rankSum - pos * (pos + 1) / 2.0) / ((double) pos * neg);
    }
}
