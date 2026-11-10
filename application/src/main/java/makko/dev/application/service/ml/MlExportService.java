package makko.dev.application.service.ml;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import makko.dev.application.service.snippet.analysis.FeatureEngineeringService;
import makko.dev.domain.entity.CodeFeatureMetrics;
import makko.dev.domain.entity.CodeSnippet;
import makko.dev.domain.repository.CodeFeatureMetricsRepository;
import makko.dev.domain.repository.CodeSnippetRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.*;

@Service
public class MlExportService {

    private static final Logger log = LoggerFactory.getLogger(MlExportService.class);
    private static final String DATA_DIR = "Data";

    private final CodeSnippetRepository snippetRepo;
    private final CodeFeatureMetricsRepository metricsRepo;
    private final FeatureEngineeringService feService;
    private final ObjectMapper mapper;

    public MlExportService(CodeSnippetRepository snippetRepo,
                           CodeFeatureMetricsRepository metricsRepo,
                           FeatureEngineeringService feService) {
        this.snippetRepo = snippetRepo;
        this.metricsRepo = metricsRepo;
        this.feService = feService;
        this.mapper = new ObjectMapper().enable(SerializationFeature.INDENT_OUTPUT);
    }

    /**
     * Xuat 3 file JSON: Data/train.json, Data/test.json, Data/data.json (full).
     * Tra ve duong dan thu muc Data.
     */
    public String exportAll(double testRatio) throws Exception {
        Path dataDir = Paths.get(DATA_DIR);
        Files.createDirectories(dataDir);

        List<Map<String, Object>> records = buildRecords();
        // shuffle deterministically
        List<Map<String, Object>> shuffled = new ArrayList<>(records);
        Collections.shuffle(shuffled, new Random(42));

        int testSize = (int) Math.round(shuffled.size() * testRatio);
        List<Map<String, Object>> test = new ArrayList<>(shuffled.subList(0, testSize));
        List<Map<String, Object>> train = new ArrayList<>(shuffled.subList(testSize, shuffled.size()));

        writeJson(dataDir.resolve("train.json"), train);
        writeJson(dataDir.resolve("test.json"), test);
        writeJson(dataDir.resolve("data.json"), records);

        log.info("Exported {} records -> train={}, test={}, full={}", records.size(), train.size(), test.size(), records.size());
        return dataDir.toAbsolutePath().toString();
    }

    private List<Map<String, Object>> buildRecords() {
        List<Map<String, Object>> out = new ArrayList<>();
        List<CodeSnippet> snippets;
        try {
            snippets = snippetRepo.findAll();
        } catch (Exception e) {
            log.warn("snippetRepo.findAll failed: {}", e.getMessage());
            snippets = List.of();
        }
        for (CodeSnippet sn : snippets) {
            if (sn == null || sn.getCodeId() == null) continue;
            if (sn.getStatus() == null || !"processed".equalsIgnoreCase(sn.getStatus().name())) continue;

            CodeFeatureMetrics m = metricsRepo.findByCodeSnippetId(sn.getCodeId()).orElse(null);
            if (m == null) continue;

            Map<String, Object> rec = new LinkedHashMap<>();
            rec.put("codeId", sn.getCodeId());
            rec.put("language", sn.getLanguage());
            rec.put("assignmentId", sn.getAssignmentId());
            rec.put("actorType", (sn.getActor() == null || sn.getActor().getActorType() == null) ? null : sn.getActor().getActorType().name());
            rec.put("label", labelOf(sn));
            rec.put("features", featuresToMap(m));
            out.add(rec);
        }
        return out;
    }

    private Map<String, Double> featuresToMap(CodeFeatureMetrics m) {
        Map<String, Double> map = new LinkedHashMap<>();
        double[] vec = MlFeatureVectorBuilder.toVector(m, feService);
        String[] names = MlFeatureVectorBuilder.FEATURE_NAMES;
        for (int i = 0; i < names.length; i++) {
            map.put(names[i], vec[i]);
        }
        return map;
    }

    private Integer labelOf(CodeSnippet sn) {
        if (sn.getActor() == null || sn.getActor().getActorType() == null) return null;
        String n = sn.getActor().getActorType().name().toLowerCase();
        if (n.equals("human")) return 0;
        if (n.equals("ai")) return 1;
        return null;
    }

    private void writeJson(Path p, Object obj) throws Exception {
        mapper.writeValue(p.toFile(), obj);
        log.info("Wrote {}", p);
    }
}
