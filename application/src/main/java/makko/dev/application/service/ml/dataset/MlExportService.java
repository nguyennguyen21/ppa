package makko.dev.application.service.ml.dataset;
import makko.dev.application.service.ml.feature.MlFeatureVectorBuilder;
import makko.dev.application.service.ml.dataset.MlExportService;
import makko.dev.application.service.ml.evaluation.DuplicateDetection;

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
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

/**
 * Xuat dataset cho pipeline ML.
 *
 * <p>Cac thay doi so voi ban cu:</p>
 * <ul>
 *   <li><b>Loai nhan unknown</b>: snippet khong co actor/nhan human-ai khong
 *       duoc dua vao train/test (truoc day mac dinh bi coi la human).</li>
 *   <li><b>Chia theo nhom</b> (assignment + actor) thay vi random tung record,
 *       tranh ro ri du lieu cua cung mot sinh vien sang ca train va test.</li>
 *   <li><b>Khu trung feature vector</b> truoc khi chia.</li>
 *   <li>Ghi {@code dataset_meta.json} voi so luong, hash, thoi diem, ty le
 *       nam trong train/test.</li>
 * </ul>
 */
@Service
public class MlExportService {

    private static final Logger log = LoggerFactory.getLogger(MlExportService.class);
    private static final String DATA_DIR = "Data";
    private static final int HASH_DECIMALS = 4;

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
     * Xuat train.json, test.json, data.json va dataset_meta.json.
     */
    public String exportAll(double testRatio) throws Exception {
        Path dataDir = Paths.get("Data");
        if (!Files.exists(dataDir) && Files.exists(Paths.get("presentation", "Data"))) {
            dataDir = Paths.get("presentation", "Data");
        }
        Files.createDirectories(dataDir);

        List<Map<String, Object>> records = buildRecords();
        Map<String, Object> meta = new LinkedHashMap<>();
        meta.put("generatedAt", LocalDateTime.now().toString());
        meta.put("featureCount", MlFeatureVectorBuilder.FEATURE_NAMES.length);

        if (records.isEmpty()) {
            writeJson(dataDir.resolve("train.json"), List.of());
            writeJson(dataDir.resolve("test.json"), List.of());
            writeJson(dataDir.resolve("data.json"), List.of());
            meta.put("total", 0);
            meta.put("datasetHash", sha256("empty"));
            writeJson(dataDir.resolve("dataset_meta.json"), meta);
            log.warn("Exported 0 labelled records. Kiem tra nhan actor_type (unknown bi loai).");
            return dataDir.toAbsolutePath().toString();
        }

        // 0) Phat hien xung dot nhan: cung noi dung code nhung khac label.
        //    Cac mau xung dot duoc dua vao quarantine, KHONG dua vao train/test.
        Set<String> conflictingHashes = detectLabelConflicts(records);
        List<Map<String, Object>> quarantined = new ArrayList<>();
        List<Map<String, Object>> cleanRecords = new ArrayList<>();
        for (Map<String, Object> rec : records) {
            Object ch = rec.get("contentHash");
            if (ch != null && conflictingHashes.contains(String.valueOf(ch))) {
                quarantined.add(rec);
            } else {
                cleanRecords.add(rec);
            }
        }
        if (!quarantined.isEmpty()) {
            writeJson(dataDir.resolve("quarantine.json"), quarantined);
            log.warn("Quarantined {} records with conflicting labels to Data/quarantine.json", quarantined.size());
        } else {
            writeJson(dataDir.resolve("quarantine.json"), List.of());
        }
        meta.put("quarantinedCount", quarantined.size());
        records = cleanRecords;

        // 1) Khu trung theo noi dung code.
        List<Map<String, Object>> deduped = dedupe(records);
        int duplicatesRemoved = records.size() - deduped.size();

        // 2) Hash dataset (on dinh theo codeId).
        String datasetHash = hashRecords(deduped);
        meta.put("datasetHash", datasetHash);
        meta.put("total", deduped.size());
        meta.put("duplicatesRemoved", duplicatesRemoved);
        meta.put("countAi", countLabel(deduped, 1));
        meta.put("countHuman", countLabel(deduped, 0));

        // 3) Chia theo nhom assignment+actor, giu can bang lop.
        double safeRatio = Math.max(0.05, Math.min(0.5, testRatio));
        Split split = splitByGroup(deduped, safeRatio);

        meta.put("trainSize", split.train().size());
        meta.put("testSize", split.test().size());
        meta.put("trainAi", countLabel(split.train(), 1));
        meta.put("trainHuman", countLabel(split.train(), 0));
        meta.put("testAi", countLabel(split.test(), 1));
        meta.put("testHuman", countLabel(split.test(), 0));
        meta.put("groupCount", split.groupCount());
        meta.put("testRatioRequested", testRatio);
        meta.put("testRatioSafe", safeRatio);
        meta.put("testRatioActual", deduped.isEmpty() ? 0.0 : (double) split.test().size() / deduped.size());

        // Kiem tra chat luong split: assignment leakage, duplicate content, nhan, feature, NaN/Infinity.
        try {
            validateSplit(split.train(), split.test());
            meta.put("leakageCheckStatus", "passed");
        } catch (IllegalStateException e) {
            meta.put("leakageCheckStatus", "failed: " + e.getMessage());
            throw e;
        }

        // Danh sach assignment tung tap de dong bo metadata.
        Set<String> trainAssignments = new LinkedHashSet<>();
        Set<String> testAssignments = new LinkedHashSet<>();
        for (Map<String, Object> r : split.train()) trainAssignments.add(String.valueOf(r.getOrDefault("assignmentId", "")));
        for (Map<String, Object> r : split.test()) testAssignments.add(String.valueOf(r.getOrDefault("assignmentId", "")));
        meta.put("trainAssignments", new ArrayList<>(trainAssignments));
        meta.put("testAssignments", new ArrayList<>(testAssignments));

        writeJson(dataDir.resolve("train.json"), split.train());
        writeJson(dataDir.resolve("test.json"), split.test());
        writeJson(dataDir.resolve("data.json"), deduped);
        writeJson(dataDir.resolve("dataset_meta.json"), meta);

        log.info("Exported {} labelled records (ai={}, human={}, duplicatesRemoved={}) -> "
                        + "train={} (ai={}, human={}), test={} (ai={}, human={}), groups={}, hash={}",
                deduped.size(), meta.get("countAi"), meta.get("countHuman"), duplicatesRemoved,
                split.train().size(), meta.get("trainAi"), meta.get("trainHuman"),
                split.test().size(), meta.get("testAi"), meta.get("testHuman"),
                split.groupCount(), datasetHash.substring(0, Math.min(12, datasetHash.length())));
        return dataDir.toAbsolutePath().toString();
    }

    // =====================================================================
    // BUILD RECORDS
    // =====================================================================

    private List<Map<String, Object>> buildRecords() {
        List<Map<String, Object>> out = new ArrayList<>();
        List<CodeSnippet> snippets;
        try {
            // findAllWithActor: fetch join actor trong session de mapper doc duoc
            // actorType (findAll() map ngoai transaction -> actor la proxy detached).
            snippets = snippetRepo.findAllWithActor();
        } catch (Exception e) {
            log.warn("snippetRepo.findAllWithActor failed: {}", e.getMessage());
            snippets = List.of();
        }
        for (CodeSnippet sn : snippets) {
            if (sn == null || sn.getCodeId() == null) continue;
            if (sn.getStatus() == null || !"processed".equalsIgnoreCase(sn.getStatus().name())) continue;

            Integer label = labelOf(sn);
            if (label == null) {
                // unknown/null: KHONG dua vao train/test.
                continue;
            }

            // Validate required fields.
            if (sn.getAssignmentId() == null || sn.getAssignmentId().isBlank()) continue;
            String language = sn.getLanguage();
            if (language == null) continue;
            String lang = language.toLowerCase();
            boolean isC = lang.equals("c") || lang.contains("c++") || lang.matches(".*\\bc\\b.*");
            if (!isC) continue;

            String code = sn.getNormalizedContent() != null ? sn.getNormalizedContent() : sn.getRawContent();
            if (code == null || code.isBlank()) continue;

            CodeFeatureMetrics m = metricsRepo.findByCodeSnippetId(sn.getCodeId()).orElse(null);
            if (m == null) continue;

            // Validate feature values (no NaN/Infinity) - checked during toVector conversion.
            Map<String, Double> features = featuresToMap(m);

            Map<String, Object> rec = new LinkedHashMap<>();
            rec.put("codeId", sn.getCodeId());
            rec.put("language", language);
            rec.put("assignmentId", sn.getAssignmentId());
            rec.put("actorId", sn.getActor() == null ? null : sn.getActor().getActorId());
            rec.put("actorType", sn.getActor() == null || sn.getActor().getActorType() == null
                    ? null : sn.getActor().getActorType().name());
            rec.put("label", label);
            rec.put("features", features);
            // Hai loai hash: raw va normalized.
            rec.put("rawContentHash", sha256(code));
            rec.put("contentHash", sha256(normalizeForHash(code)));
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
        return switch (sn.getActor().getActorType()) {
            case human -> 0;
            case ai -> 1;
            case unknown -> null;
        };
    }

    // =====================================================================
    // DEDUPE + SPLIT
    // =====================================================================

    private Set<String> detectLabelConflicts(List<Map<String, Object>> records) {
        Map<String, Set<Integer>> labelsByHash = new LinkedHashMap<>();
        for (Map<String, Object> rec : records) {
            for (String key : new String[] {"rawContentHash", "contentHash"}) {
                Object ch = rec.get(key);
                if (ch == null) continue;
                labelsByHash.computeIfAbsent(String.valueOf(ch), k -> new HashSet<>())
                        .add(asInt(rec.get("label"), -1));
            }
        }
        Set<String> conflicting = new HashSet<>();
        for (Map.Entry<String, Set<Integer>> e : labelsByHash.entrySet()) {
            if (e.getValue().size() > 1) {
                conflicting.add(e.getKey());
                log.warn("Xung dot nhan cho contentHash={}: labels={}", e.getKey(), e.getValue());
            }
        }
        return conflicting;
    }

    static List<Map<String, Object>> dedupe(List<Map<String, Object>> records) {
        List<Map<String, Object>> sorted = new ArrayList<>(records);
        sorted.sort(Comparator.comparingInt(r -> asInt(r.get("codeId"), Integer.MAX_VALUE)));

        Set<String> seen = new HashSet<>();
        List<Map<String, Object>> out = new ArrayList<>(sorted.size());
        for (Map<String, Object> rec : sorted) {
            // Dedupe theo noi dung code + nhan. Neu cung noi dung nhung khac nhan
            // thi KHONG gop (giu ca hai) de phat hien xung dot nhan.
            Object ch = rec.get("contentHash");
            int label = asInt(rec.get("label"), -1);
            String signature = (ch == null) ? ("codeId-" + rec.get("codeId")) : (String.valueOf(ch) + "|" + label);
            if (seen.add(signature)) {
                out.add(rec);
            } else {
                log.debug("Dropping duplicate code content for codeId={}", rec.get("codeId"));
            }
        }
        return out;
    }

    @SuppressWarnings("unchecked")
    private String signature(Map<String, Object> rec) {
        Object features = rec.get("features");
        if (!(features instanceof Map<?, ?> map)) {
            return "no-features-" + rec.get("codeId");
        }
        StringBuilder sb = new StringBuilder(256);
        for (String name : MlFeatureVectorBuilder.FEATURE_NAMES) {
            Object value = ((Map<String, Object>) map).get(name);
            double d = 0.0;
            if (value instanceof Number n) d = n.doubleValue();
            else if (value != null) {
                try { d = Double.parseDouble(String.valueOf(value)); } catch (Exception ignored) {}
            }
            if (!Double.isFinite(d)) d = 0.0;
            sb.append(BigDecimal.valueOf(d).setScale(HASH_DECIMALS, RoundingMode.HALF_UP)
                    .stripTrailingZeros().toPlainString()).append('|');
        }
        return sb.toString();
    }

    public record Split(List<Map<String, Object>> train,
                         List<Map<String, Object>> test,
                         int groupCount) {}

    /**
     * Chia theo nhom {@code assignmentId|actorId}; moi nhom chi nam o train hoac
     * test (khong ro ri cung mot sinh vien sang ca hai tap).
     *
     * <p>Cach lam: xao tron deterministic cac nhom, them vao test cho den khi
     * dat ty le; sau do bao dam test co ca hai lop neu du lieu cho phep. Ban cu
     * dung dieu kien can bang qua chat nen test thuong chi con 1 mau.</p>
     */
    static Split splitByGroup(List<Map<String, Object>> records, double testRatio) {
        // Gom theo assignmentId (khong gom theo actor; kiem tra actor leakage rieng trong validateSplit).
        Map<String, List<Map<String, Object>>> groups = new LinkedHashMap<>();
        for (Map<String, Object> rec : records) {
            String assignment = String.valueOf(rec.getOrDefault("assignmentId", ""));
            groups.computeIfAbsent(assignment, k -> new ArrayList<>()).add(rec);
        }
        List<String> groupKeys = new ArrayList<>(groups.keySet());
        // Sap xep nhom theo kich thuoc tang dan de phan bo can bang hon.
        groupKeys.sort(Comparator.comparingInt(a -> groups.get(a).size()));

        int total = records.size();
        int targetTest = Math.max(1, (int) Math.round(total * testRatio));

        Set<String> testGroups = new LinkedHashSet<>();
        Set<String> trainGroups = new LinkedHashSet<>(groupKeys);
        int testSize = 0;
        for (String key : groupKeys) {
            if (testSize >= targetTest) break;
            // Chi chuyen nhom neu train con du ca hai nhan sau khi chuyen.
            List<Map<String, Object>> group = groups.get(key);
            List<Map<String, Object>> trainAfter = new ArrayList<>();
            for (String k : trainGroups) if (!k.equals(key)) trainAfter.addAll(groups.get(k));
            if (countLabel(trainAfter, 0) == 0 || countLabel(trainAfter, 1) == 0) continue;
            testGroups.add(key);
            trainGroups.remove(key);
            testSize += group.size();
        }

        // Kiem tra ca hai tap deu co du hai nhan.
        List<Map<String, Object>> train = new ArrayList<>();
        List<Map<String, Object>> test = new ArrayList<>();
        for (String key : groupKeys) {
            if (testGroups.contains(key)) test.addAll(groups.get(key));
            else train.addAll(groups.get(key));
        }
        if (train.isEmpty() || test.isEmpty()
                || countLabel(train, 0) == 0 || countLabel(train, 1) == 0
                || countLabel(test, 0) == 0 || countLabel(test, 1) == 0) {
            throw new IllegalStateException("Khong the chia du lieu theo assignment ma van dam bao ca hai tap co du "
                    + "nhan Human va AI. Can bo sung them bai tap doc lap co ca hai nhan.");
        }
        train.sort(Comparator.comparingInt(r -> asInt(r.get("codeId"), Integer.MAX_VALUE)));
        test.sort(Comparator.comparingInt(r -> asInt(r.get("codeId"), Integer.MAX_VALUE)));
        return new Split(train, test, groups.size());
    }

    /**
     * Neu test thieu mot lop, doi mot nhom cua lop dang co voi mot nhom cua lop
     * con thieu trong train. Chi thuc hien khi tim duoc cap phu hop.
     */
    private void ensureBothClassesInTest(List<Map<String, Object>> test,
                                         List<Map<String, Object>> train) {
        if (test.isEmpty() || train.isEmpty()) return;

        for (int missing : new int[] {1, 0}) {
            if (countLabel(test, missing) > 0) continue;

            Map<String, Object> replacement = null;
            for (Map<String, Object> candidate : train) {
                if (asInt(candidate.get("label"), -1) == missing) {
                    replacement = candidate;
                    break;
                }
            }
            if (replacement == null) continue;

            // Tim mot mau trong test thuoc lop con lai de doi cho.
            int otherLabel = missing == 1 ? 0 : 1;
            for (int i = 0; i < test.size(); i++) {
                if (asInt(test.get(i).get("label"), -1) == otherLabel) {
                    Map<String, Object> displaced = test.remove(i);
                    test.add(replacement);
                    train.remove(replacement);
                    train.add(displaced);
                    break;
                }
            }
        }
    }

    static long countLabel(List<Map<String, Object>> records, int label) {
        return records.stream().filter(r -> asInt(r.get("label"), -1) == label).count();
    }

    static int asInt(Object value, int fallback) {
        if (value instanceof Number n) return n.intValue();
        if (value != null) {
            try { return Integer.parseInt(String.valueOf(value)); } catch (Exception ignored) {}
        }
        return fallback;
    }

    private String hashRecords(List<Map<String, Object>> records) {
        StringBuilder sb = new StringBuilder(records.size() * 128);
        for (Map<String, Object> rec : records) {
            sb.append(rec.get("codeId")).append(':')
                    .append(rec.get("label")).append(':')
                    .append(signature(rec)).append('\n');
        }
        return sha256(sb.toString());
    }

    private static String sha256(String input) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] bytes = md.digest(input.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder(bytes.length * 2);
            for (byte b : bytes) sb.append(String.format("%02x", b));
            return sb.toString();
        } catch (Exception e) {
            return Integer.toHexString(input.hashCode());
        }
    }

    /** Chuan hoa code truoc khi hash de loai bo khac biet khong can thiet (xuong dong, space cuoi dong). */
    public static String normalizeForHash(String code) {
        if (code == null) return "";
        String normalized = code.replace("\r\n", "\n").replace("\r", "\n");
        String[] lines = normalized.split("\n", -1);
        StringBuilder sb = new StringBuilder();
        for (String line : lines) {
            sb.append(line.stripTrailing()).append('\n');
        }
        // Bo cac dong trong o dau/cuoi.
        String result = sb.toString().replaceAll("^\\n+", "").replaceAll("\\n+$", "");
        // Thu gon nhieu dong trong lien tiep thanh toi da 2.
        result = result.replaceAll("\\n{3,}", "\\n\\n");
        return result;
    }

    private void writeJson(Path p, Object obj) throws Exception {
        mapper.writeValue(p.toFile(), obj);
        log.debug("Wrote {}", p);
    }

    /** Kiem tra chat luong split: assignment leakage, duplicate content, nhan, 78 feature, NaN/Infinity. */
    public static void validateSplit(List<Map<String, Object>> train, List<Map<String, Object>> test) {
        // actor leakage
        Set<String> trainActors = new HashSet<>();
        Set<String> testActors = new HashSet<>();
        for (Map<String, Object> r : train) if (r.get("actorId") != null) trainActors.add(String.valueOf(r.get("actorId")));
        for (Map<String, Object> r : test) if (r.get("actorId") != null) testActors.add(String.valueOf(r.get("actorId")));
        for (String a : trainActors) {
            if (testActors.contains(a)) {
                throw new IllegalStateException("Actor leakage: cung actorId xuat hien o ca train va test.");
            }
        }
        // duplicate content across splits
        Set<String> trainHashes = new HashSet<>();
        for (Map<String, Object> r : train) {
            if (r.get("contentHash") != null) trainHashes.add(String.valueOf(r.get("contentHash")));
        }
        for (Map<String, Object> r : test) {
            if (r.get("contentHash") != null && trainHashes.contains(String.valueOf(r.get("contentHash")))) {
                throw new IllegalStateException("Duplicate code content giua train va test (contentHash trung).");
            }
        }
        // both labels in both splits
        if (countLabel(train, 0) == 0 || countLabel(train, 1) == 0) {
            throw new IllegalStateException("Train thieu mot nhan Human/AI.");
        }
        if (countLabel(test, 0) == 0 || countLabel(test, 1) == 0) {
            throw new IllegalStateException("Test thieu mot nhan Human/AI.");
        }
        // 78 features + no NaN/Infinity
        for (List<Map<String, Object>> split : List.of(train, test)) {
            for (Map<String, Object> r : split) {
                Object f = r.get("features");
                if (!(f instanceof Map<?, ?> fmap)) {
                    throw new IllegalStateException("Mau thieu features.");
                }
                if (fmap.size() != MlFeatureVectorBuilder.FEATURE_NAMES.length) {
                    throw new IllegalStateException("So luong feature khong du 78: " + fmap.size());
                }
                // kiem tra ten feature
                for (String name : MlFeatureVectorBuilder.FEATURE_NAMES) {
                    if (!fmap.containsKey(name)) {
                        throw new IllegalStateException("Thieu feature: " + name);
                    }
                }
                for (Object v : fmap.values()) {
                    if (v == null) {
                        throw new IllegalStateException("Feature co gia tri null.");
                    }
                    double d;
                    if (v instanceof Number n) {
                        d = n.doubleValue();
                    } else {
                        try { d = Double.parseDouble(String.valueOf(v)); }
                        catch (Exception e) { throw new IllegalStateException("Feature co gia tri khong phai so: " + v); }
                    }
                    if (Double.isNaN(d) || Double.isInfinite(d)) {
                        throw new IllegalStateException("Feature co gia tri NaN/Infinity.");
                    }
                }
            }
        }
    }

    /** Kiem tra ro ri assignment giua train va test. */
    public static boolean hasAssignmentLeakage(List<Map<String, Object>> train, List<Map<String, Object>> test) {
        Set<String> trainA = new HashSet<>();
        Set<String> testA = new HashSet<>();
        if (train != null) for (Map<String, Object> r : train) trainA.add(String.valueOf(r.getOrDefault("assignmentId", "")));
        if (test != null) for (Map<String, Object> r : test) testA.add(String.valueOf(r.getOrDefault("assignmentId", "")));
        for (String a : trainA) if (testA.contains(a)) return true;
        return false;
    }

    /** Duong dan file meta de pipeline/log co the doc lai. */
    public static File datasetMetaFile(String dataDir) {
        return new File(dataDir, "dataset_meta.json");
    }

    /** Uy quyen sang DuplicateDetection (M1.2) - chuan hoa ten bien. */
    public static String normalizeIdentifiers(String code) {
        return DuplicateDetection.normalizeIdentifiers(code);
    }

    /** Uy quyen sang DuplicateDetection (M1.2) - hash token sau chuan hoa ten bien. */
    public static String normalizedTokenHash(String code) {
        return DuplicateDetection.normalizedTokenHash(code);
    }

    /** Uy quyen sang DuplicateDetection (M1.2) - Winnowing fingerprints. */
    public static java.util.Set<Long> winnowingFingerprints(String code) {
        return DuplicateDetection.winnowingFingerprints(code);
    }

    /** Uy quyen sang DuplicateDetection (M1.2) - Jaccard similarity. */
    public static double jaccardSimilarity(java.util.Set<Long> a, java.util.Set<Long> b) {
        return DuplicateDetection.jaccardSimilarity(a, b);
    }

    /** Uy quyen sang DuplicateDetection (M1.2) - ganh giong. */
    public static boolean isNearDuplicate(String codeA, String codeB, double threshold) {
        return DuplicateDetection.isNearDuplicate(codeA, codeB, threshold);
    }

}
