import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import makko.dev.application.service.ml.feature.MlFeatureVectorBuilder;
import makko.dev.application.service.ml.model.WekaClassificationService;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Kiem tra bundle bang chinh WekaClassificationService cua he thong
 * (nap + predictFull tren vector day du theo ten feature).
 *
 * Dung: java DeployCheck <bundle.weka> <features.jsonl> [so mau]
 */
public class DeployCheck {

    public static void main(String[] args) throws Exception {
        File bundle = new File(args[0]);
        WekaClassificationService svc = new WekaClassificationService(bundle.getAbsolutePath(), 30);
        svc.load(bundle);

        System.out.printf("loaded=%s trained=%s version=%s%n",
                svc.getModelPath(), svc.isTrained(), svc.getModelVersion());
        System.out.printf("features=%d threshold=%.2f uncertainLow=%.2f sha=%s%n",
                svc.getFeatureNames().length, svc.getAiThreshold(), svc.getUncertainLow(),
                abbreviate(svc.getModelHash()));

        if (args.length < 2) return;
        int limit = args.length > 2 ? Integer.parseInt(args[2]) : 12;
        ObjectMapper om = new ObjectMapper();
        Map<String, Integer> perSource = new LinkedHashMap<>();
        int shown = 0, ai = 0, human = 0, unknown = 0;

        try (BufferedReader br = new BufferedReader(new InputStreamReader(
                new FileInputStream(args[1]), StandardCharsets.UTF_8))) {
            String line;
            while ((line = br.readLine()) != null && shown < limit) {
                if (line.isBlank()) continue;
                JsonNode n = om.readTree(line);
                String source = n.path("source").asText("?");
                if (perSource.getOrDefault(source, 0) >= 3) continue;
                perSource.put(source, perSource.getOrDefault(source, 0) + 1);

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
                WekaClassificationService.Prediction p = svc.predictFull(full);
                System.out.printf("  %-26s label=%s probAi=%.3f -> %s%n",
                        source, n.path("label").asInt(), p.probAi, p.label);
                switch (p.label) {
                    case "ai", "AI" -> ai++;
                    case "human", "HUMAN" -> human++;
                    default -> unknown++;
                }
                shown++;
            }
        }
        System.out.printf("%n  tong mau in=%d  ai=%d human=%d khac=%d%n", shown, ai, human, unknown);
    }

    static String abbreviate(String s) {
        return s == null ? "null" : (s.length() <= 12 ? s : s.substring(0, 12));
    }
}
