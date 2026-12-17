import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;

import makko.dev.application.service.ml.feature.MlFeatureVectorBuilder;
import makko.dev.application.service.snippet.analysis.FeatureEngineeringService;
import makko.dev.application.service.snippet.analysis.FeatureMetricsCalculationService;
import makko.dev.domain.entity.CodeFeatureMetrics;

/**
 * Trich xuat 78 dac trung bang CHINH ma nguon cua he thong PPA.
 *
 * Input : JSONL moi dong {id, code, language, label, group, source, ...}
 * Output: JSONL moi dong {id, ..., features: {ten: gia tri}} theo dung thu tu
 *         MlFeatureVectorBuilder.FEATURE_NAMES.
 */
public class FeatureDump {

    public static void main(String[] args) throws Exception {
        if (args.length < 2) {
            System.err.println("Usage: FeatureDump <input.jsonl> <output.jsonl>");
            System.exit(2);
        }
        FeatureMetricsCalculationService metricsService = new FeatureMetricsCalculationService();
        FeatureEngineeringService engineering = new FeatureEngineeringService();
        ObjectMapper mapper = new ObjectMapper();

        int ok = 0, fail = 0;
        try (BufferedReader in = new BufferedReader(new InputStreamReader(
                new FileInputStream(args[0]), StandardCharsets.UTF_8));
             BufferedWriter out = new BufferedWriter(new OutputStreamWriter(
                     new FileOutputStream(args[1]), StandardCharsets.UTF_8))) {
            String line;
            while ((line = in.readLine()) != null) {
                if (line.isBlank()) continue;
                JsonNode node = mapper.readTree(line);
                String code = node.path("code").asText("");
                String language = node.path("language").asText("cpp");
                try {
                    CodeFeatureMetrics m = metricsService.calculateMetrics(code, language);
                    double[] v = MlFeatureVectorBuilder.toVector(m, engineering);
                    ObjectNode rec = mapper.createObjectNode();
                    for (String f : new String[]{"id", "codeId", "language", "label", "group", "source", "year", "split", "short", "prefilter"}) {
                        if (node.has(f)) rec.set(f, node.get(f));
                    }
                    ObjectNode feats = mapper.createObjectNode();
                    String[] names = MlFeatureVectorBuilder.FEATURE_NAMES;
                    for (int i = 0; i < names.length; i++) {
                        double x = v[i];
                        feats.put(names[i], (Double.isNaN(x) || Double.isInfinite(x)) ? 0.0 : x);
                    }
                    rec.set("features", feats);
                    rec.put("functionCount", m.getFunctionCountFeat());
                    rec.put("variableCount", m.getVariableCountFeat());
                    out.write(mapper.writeValueAsString(rec));
                    out.newLine();
                    ok++;
                } catch (Throwable e) {
                    fail++;
                    String msg = e.getClass().getSimpleName() + ": " + String.valueOf(e.getMessage());
                    System.err.println("FAIL id=" + node.path("id").asText("?") + " len=" + code.length() + " " + msg);
                }
            }
        }
        System.out.println("FeatureDump done: ok=" + ok + " fail=" + fail);
    }
}
