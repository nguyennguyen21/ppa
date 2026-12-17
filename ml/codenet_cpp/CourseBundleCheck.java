import java.io.*;
import weka.classifiers.trees.RandomForest;
import weka.core.Instances;
import weka.core.SerializationHelper;

/**
 * Kiem tra bundle ung vien course C7 doc lai duoc va cho ra xac suat hop ly.
 * Dung: java CourseBundleCheck <bundle.weka> <features.jsonl>
 */
public class CourseBundleCheck {
    public static void main(String[] args) throws Exception {
        File bundle = new File(args[0]);
        Object[] o = (Object[]) SerializationHelper.read(bundle.getAbsolutePath());
        System.out.printf("bundle=%s size=%.1fMB fields=%d version=%s thr=%s low=%s%n",
                bundle.getName(), bundle.length() / 1048576.0, o.length, o[5], o[6], o[7]);

        TrainMonitor.Model m = new TrainMonitor.Model();
        m.baselineModel = (RandomForest) o[0];
        m.finalModel = (RandomForest) o[1];
        m.ensembleModel = (RandomForest) o[2];
        m.names = (String[]) o[3];
        m.header = (Instances) o[4];
        System.out.printf("features=%d%n", m.names.length);

        if (args.length < 2) return;
        int shown = 0;
        java.util.Map<String, Integer> perSource = new java.util.LinkedHashMap<>();
        try (BufferedReader br = new BufferedReader(new InputStreamReader(
                new FileInputStream(args[1]), java.nio.charset.StandardCharsets.UTF_8))) {
            String line;
            while ((line = br.readLine()) != null) {
                if (line.isBlank()) continue;
                TrainMonitor.Rec r = parse(line);
                if (r == null) continue;
                int c = perSource.getOrDefault(r.source, 0);
                if (c >= 3) continue;
                perSource.put(r.source, c + 1);
                double p = TrainMonitor.probAi(m, r);
                System.out.printf("  %-30s label=%d probAi=%.3f -> %s%n", r.source, r.label, p,
                        p >= 0.5 ? "AI" : "human");
                if (++shown >= 24) break;
            }
        }
    }

    static TrainMonitor.Rec parse(String line) throws IOException {
        com.fasterxml.jackson.databind.JsonNode n =
                new com.fasterxml.jackson.databind.ObjectMapper().readTree(line);
        TrainMonitor.Rec r = new TrainMonitor.Rec();
        r.id = n.path("id").asText();
        r.source = n.path("source").asText("?");
        r.label = n.path("label").asInt(0);
        var it = n.path("features").fields();
        while (it.hasNext()) {
            var e = it.next();
            r.f.put(e.getKey(), e.getValue().asDouble(0.0));
        }
        return r;
    }
}
