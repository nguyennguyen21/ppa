package makko.dev.infrastructure.ml;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import makko.dev.application.service.ml.feature.DeepSignalFeatureExtractor;
import makko.dev.application.service.ml.feature.MlFeatureVectorBuilder;
import makko.dev.application.service.ml.feature.ResearchFeatureVectorBuilder;
import makko.dev.application.service.ml.model.WekaClassificationService;
import makko.dev.application.dto.result.ParseResult;
import makko.dev.infrastructure.parser.AstParserDispatcher;
import makko.dev.infrastructure.parser.CLexerParse;
import makko.dev.infrastructure.parser.CParser;
import makko.dev.infrastructure.parser.ControlledAstParserService;
import makko.dev.infrastructure.parser.CppParser;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Danh gia THAT tren dataset 239 mau: chi DOC DB de lay ma nguon, khong ghi DB,
 * khong ghi de model san pham. So sanh model 54 feature hien tai voi model research 99.
 *
 * <p>Neu DB khong san sang, test duoc skip (assumption) thay vi fail.</p>
 */
class RealDatasetResearchTrialTest {

    private record Rec(int codeId, int label, Map<String, Double> features) {}

    private static final String DB_URL =
            System.getenv().getOrDefault("PPA_TEST_DB_URL",
                    "jdbc:mysql://localhost:3306/code_plagiarism_db?useSSL=false&serverTimezone=Asia/Ho_Chi_Minh&allowPublicKeyRetrieval=true&connectTimeout=3000&socketTimeout=5000");
    private static final String DB_USER = System.getenv().getOrDefault("DB_USERNAME", "root");
    private static final String DB_PASS = System.getenv().getOrDefault("DB_PASSWORD", "");

    @Test
    void compareBaselineAndResearchModelsOnRealDataset() throws Exception {
        Path root = findRoot();
        ObjectMapper mapper = new ObjectMapper();

        JsonNode meta = mapper.readTree(root.resolve("ml/model_metadata.json").toFile());
        List<String> selected = new ArrayList<>();
        for (JsonNode n : meta.path("selectedFeatures")) selected.add(n.asText());
        // So feature co the doi khi thay model (54 -> 58 sau khi deploy K3 2026-12-15).
        assertEquals(meta.path("featureCount").asInt(), selected.size());

        List<Rec> train = readRecords(mapper, root.resolve("presentation/Data/train.json"));
        List<Rec> test = readRecords(mapper, root.resolve("presentation/Data/test.json"));
        assertTrue(train.size() > 50 && test.size() > 5);

        Map<Integer, String> codeById = new HashMap<>();
        Map<Integer, String> langById = new HashMap<>();
        try (Connection c = DriverManager.getConnection(DB_URL, DB_USER, DB_PASS)) {
            String sql = "SELECT code_id, language, COALESCE(normalized_content, raw_content) "
                    + "FROM code_snippets WHERE code_id = ?";
            try (PreparedStatement ps = c.prepareStatement(sql)) {
                for (Rec r : train) loadCode(ps, r.codeId(), codeById, langById);
                for (Rec r : test) loadCode(ps, r.codeId(), codeById, langById);
            }
        } catch (Exception e) {
            Assumptions.assumeTrue(false, "MySQL khong san sang: " + e.getMessage());
        }
        Assumptions.assumeTrue(!codeById.isEmpty(), "Khong doc duoc ma nguon tu DB");

        ControlledAstParserService parser = new ControlledAstParserService(
                new AstParserDispatcher(List.of(new CParser(), new CppParser())),
                new CLexerParse());

        List<WekaClassificationService.TrainingSample> bTrain = new ArrayList<>();
        List<WekaClassificationService.TrainingSample> rTrain = new ArrayList<>();
        List<WekaClassificationService.TrainingSample> bTest = new ArrayList<>();
        List<WekaClassificationService.TrainingSample> rTest = new ArrayList<>();
        int astAvailable = 0;

        for (Rec r : train) {
            String code = codeById.get(r.codeId());
            double[] base54 = ByName.vector(r.features(), selected);
            double[] research = ResearchVector.of(r.features(), astOf(parser, code,
                    langById.get(r.codeId()), codeById), code);
            if (research[MlFeatureVectorBuilder.FEATURE_NAMES.length] != 0.0) astAvailable++;
            bTrain.add(new WekaClassificationService.TrainingSample(r.label(), base54));
            rTrain.add(new WekaClassificationService.TrainingSample(r.label(), research));
        }
        for (Rec r : test) {
            String code = codeById.get(r.codeId());
            bTest.add(new WekaClassificationService.TrainingSample(r.label(),
                    ByName.vector(r.features(), selected)));
            rTest.add(new WekaClassificationService.TrainingSample(r.label(),
                    ResearchVector.of(r.features(), astOf(parser, code,
                            langById.get(r.codeId()), codeById), code)));
        }

        WekaClassificationService baseModel = new WekaClassificationService("nonexistent.weka", 30);
        baseModel.train(bTrain, selected.toArray(new String[0]));
        WekaClassificationService researchModel = new WekaClassificationService("nonexistent.weka", 30);
        researchModel.train(rTrain, ResearchFeatureVectorBuilder.FEATURE_NAMES);
        assertTrue(baseModel.isTrained() && researchModel.isTrained());

        Metrics bm = evaluate(baseModel, bTest);
        Metrics rm = evaluate(researchModel, rTest);

        StringBuilder report = new StringBuilder();
        report.append("trainSamples,").append(train.size()).append('\n')
                .append("testSamples,").append(test.size()).append('\n')
                .append("astAvailableTrain,").append(astAvailable).append('\n')
                .append("baselineFeatures,").append(selected.size()).append('\n')
                .append("researchFeatures,").append(ResearchFeatureVectorBuilder.FEATURE_NAMES.length).append('\n')
                .append("baselineRecallAI,").append(String.format("%.4f", bm.recallAi)).append('\n')
                .append("baselineFPR,").append(String.format("%.4f", bm.fpr)).append('\n')
                .append("baselineF1AI,").append(String.format("%.4f", bm.f1)).append('\n')
                .append("baselineUncertain,").append(String.format("%.4f", bm.uncertain)).append('\n')
                .append("researchRecallAI,").append(String.format("%.4f", rm.recallAi)).append('\n')
                .append("researchFPR,").append(String.format("%.4f", rm.fpr)).append('\n')
                .append("researchF1AI,").append(String.format("%.4f", rm.f1)).append('\n')
                .append("researchUncertain,").append(String.format("%.4f", rm.uncertain)).append('\n');

        Path out = Path.of("build", "reports", "real_dataset_trial");
        Files.createDirectories(out);
        Files.writeString(out.resolve("comparison.csv"), report.toString(), StandardCharsets.UTF_8);
        System.out.println(report);
    }

    private static double[] astOf(ControlledAstParserService parser, String code, String language,
                                  Map<Integer, String> unused) {
        if (code == null || code.isBlank()) return null;
        try {
            ParseResult result = parser.parse(code, language == null ? "cpp" : language);
            if (result == null || !result.isValid() || result.getAst() == null) return null;
            return MlFeatureVectorBuilder.extractAstFeatures(result.getAst(), true);
        } catch (Exception ignored) {
            return null;
        }
    }

    private static void loadCode(PreparedStatement ps, int codeId, Map<Integer, String> codes,
                                 Map<Integer, String> langs) throws Exception {
        if (codes.containsKey(codeId)) return;
        ps.setInt(1, codeId);
        try (ResultSet rs = ps.executeQuery()) {
            if (rs.next()) {
                langs.put(codeId, rs.getString("language"));
                codes.put(codeId, rs.getString(3));
            } else {
                codes.put(codeId, null);
            }
        }
    }

    private static List<Rec> readRecords(ObjectMapper mapper, Path file) throws Exception {
        JsonNode root = mapper.readTree(file.toFile());
        List<Rec> out = new ArrayList<>();
        for (JsonNode n : root) {
            Map<String, Double> features = new LinkedHashMap<>();
            JsonNode f = n.path("features");
            f.fieldNames().forEachRemaining(name -> features.put(name, f.get(name).asDouble()));
            out.add(new Rec(n.path("codeId").asInt(), n.path("label").asInt(), features));
        }
        return out;
    }

    private static Path findRoot() {
        Path p = Path.of("").toAbsolutePath();
        for (int i = 0; i < 6; i++) {
            if (Files.exists(p.resolve("presentation/Data/train.json"))) return p;
            p = p.getParent();
            if (p == null) break;
        }
        return Path.of("").toAbsolutePath();
    }

    private record Metrics(double recallAi, double fpr, double f1, double uncertain) {}

    private static Metrics evaluate(WekaClassificationService model,
                                    List<WekaClassificationService.TrainingSample> test) {
        int aiTotal = 0, aiFound = 0, humanTotal = 0, humanWrong = 0, uncertain = 0;
        for (WekaClassificationService.TrainingSample s : test) {
            WekaClassificationService.Prediction p = model.predictFull(s.features);
            if (p.isUnknown() || p.isUncertain()) {
                uncertain++;
                continue;
            }
            boolean ai = "ai".equalsIgnoreCase(p.label);
            if (s.label == 1) {
                aiTotal++;
                if (ai) aiFound++;
            } else {
                humanTotal++;
                if (ai) humanWrong++;
            }
        }
        double recall = aiTotal == 0 ? 0 : aiFound / (double) aiTotal;
        double precision = (aiFound + humanWrong) == 0 ? 0 : aiFound / (double) (aiFound + humanWrong);
        return new Metrics(recall, humanTotal == 0 ? 0 : humanWrong / (double) humanTotal,
                (precision + recall) == 0 ? 0 : 2 * precision * recall / (precision + recall),
                test.isEmpty() ? 0 : uncertain / (double) test.size());
    }

    /** Tra cac vector tu ten feature co san. */
    private static final class ByName {
        static double[] vector(Map<String, Double> features, List<String> names) {
            double[] out = new double[names.size()];
            for (int i = 0; i < names.size(); i++) {
                Double v = features.get(names.get(i));
                out[i] = v == null || !Double.isFinite(v) ? 0.0 : v;
            }
            return out;
        }
    }

    /** 78 goc + 15 AST + 6 deep signal, lay theo ten tu JSON features. */
    private static final class ResearchVector {
        static double[] of(Map<String, Double> features, double[] ast, String code) {
            double[] out = new double[ResearchFeatureVectorBuilder.FEATURE_NAMES.length];
            String[] names = ResearchFeatureVectorBuilder.FEATURE_NAMES;
            for (int i = 0; i < MlFeatureVectorBuilder.FEATURE_NAMES.length; i++) {
                Double v = features.get(names[i]);
                out[i] = v == null || !Double.isFinite(v) ? 0.0 : v;
            }
            if (ast != null) {
                for (int i = 0; i < ast.length && i < MlFeatureVectorBuilder.AST_FEATURE_NAMES.length; i++) {
                    out[MlFeatureVectorBuilder.FEATURE_NAMES.length + i] = ast[i];
                }
            }
            double[] deep = DeepSignalFeatureExtractor.extract(code).toArray();
            int offset = MlFeatureVectorBuilder.FEATURE_NAMES.length
                    + MlFeatureVectorBuilder.AST_FEATURE_NAMES.length;
            for (int i = 0; i < deep.length; i++) out[offset + i] = deep[i];
            return out;
        }
    }
}
