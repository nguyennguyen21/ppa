package makko.dev.application.service.snippet;

import makko.dev.application.dto.response.SimilarityCalculationResponse;
import makko.dev.application.dto.response.SnippetProgressResponse;
import makko.dev.application.dto.response.SnippetProgressResponse.SnippetProgressItem;
import makko.dev.domain.entity.CodeSnippet;
import makko.dev.domain.entity.SimilarityResult;
import makko.dev.domain.enums.MethodType;
import makko.dev.domain.enums.SnippetStatus;
import makko.dev.domain.repository.CodeSnippetRepository;
import makko.dev.domain.repository.SimilarityResultRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Dung anh chup tien trinh xu ly snippet cua mot assignment.
 *
 * <p>Khac voi {@code CalculateSimilarityUseCase} (tinh lai toan bo cap, O(n^2)),
 * lop nay chi DOC nhung gi da tinh va luu san trong bang {@code similarity_results}.
 * Nho vay co the goi lai sau moi snippet ma khong ton CPU.</p>
 */
@Service
public class SnippetProgressService {

    private static final Logger log = LoggerFactory.getLogger(SnippetProgressService.class);

    private static final Pattern SEVERITY_PATTERN =
            Pattern.compile("\"severity\"\\s*:\\s*\"([^\"]+)\"");
    private static final Pattern MATCHES_PATTERN =
            Pattern.compile("\"matches\"\\s*:\\s*(-?\\d+)");
    private static final String METRIC_PATTERN_TEMPLATE =
            "\"%s\"\\s*:\\s*(-?\\d+(?:\\.\\d+)?)";

    private static final Pattern WINNOWING_PATTERN = metricPattern("winnowing");
    private static final Pattern TFIDF_PATTERN = metricPattern("tfidf");
    private static final Pattern STRUCTURAL_PATTERN = metricPattern("structural");
    private static final Pattern AST_PATTERN = metricPattern("ast");

    private static final Map<String, Integer> SEVERITY_RANK = Map.of(
            "NONE", 0,
            "LOW", 1,
            "MEDIUM", 2,
            "HIGH", 3,
            "CRITICAL", 4
    );

    private final CodeSnippetRepository snippetRepository;
    private final SimilarityResultRepository similarityResultRepository;
    private final SnippetProgressPublisher progressPublisher;
    private static final long SNAPSHOT_CACHE_TTL_MS = 300L;

    /**
     * Nguong dem "co dau hieu sao chep" tren UI. Phai cung key voi
     * {@code CalculateSimilarityUseCase} va {@code SnippetSimilarityAnalysisService}
     * de so lieu khong lech nhau.
     */
    @org.springframework.beans.factory.annotation.Value("${similarity.plagiarism-threshold:0.60}")
    private double plagiarismThreshold = 0.60;
    private final ConcurrentHashMap<String, CachedSnapshot> snapshotCache = new ConcurrentHashMap<>();

    private record CachedSnapshot(SnippetProgressResponse value, long expiresAt) {}

    public SnippetProgressService(CodeSnippetRepository snippetRepository,
                                  SimilarityResultRepository similarityResultRepository,
                                  SnippetProgressPublisher progressPublisher) {
        this.snippetRepository = snippetRepository;
        this.similarityResultRepository = similarityResultRepository;
        this.progressPublisher = progressPublisher;
    }
    /**
     * Anh chup tien trinh cua assignment.
     *
     * @param assignmentId ma assignment
     * @param allowDone    chi tra {@code done = true} khi caller da xu ly xong ca lo
     *                     (tranh dong SSE ngay sau snippet cuoi truoc khi hoan tat
     *                     cac buoc phu tro)
     */
    @Transactional(readOnly = true)
    public SnippetProgressResponse snapshot(String assignmentId, boolean allowDone) {
        String cacheKey = (assignmentId == null ? "" : assignmentId) + "|" + allowDone;
        CachedSnapshot cached = snapshotCache.get(cacheKey);
        if (cached != null && cached.expiresAt() > System.currentTimeMillis()) {
            return cached.value();
        }

        if (assignmentId == null || assignmentId.isBlank()) {
            SnippetProgressResponse empty = empty(null, allowDone);
            snapshotCache.put(cacheKey, new CachedSnapshot(empty, System.currentTimeMillis() + SNAPSHOT_CACHE_TTL_MS));
            return empty;
        }

        List<CodeSnippet> snippets = snippetRepository.findByAssignmentId(assignmentId);
        if (snippets.isEmpty()) {
            SnippetProgressResponse empty = empty(assignmentId, allowDone);
            snapshotCache.put(cacheKey, new CachedSnapshot(empty, System.currentTimeMillis() + SNAPSHOT_CACHE_TTL_MS));
            return empty;
        }

        Map<Integer, CodeSnippet> snippetById = new LinkedHashMap<>();
        for (CodeSnippet snippet : snippets) {
            if (snippet != null && snippet.getCodeId() != null) {
                snippetById.put(snippet.getCodeId(), snippet);
            }
        }

        Map<Integer, Double> maxSimilarity = new LinkedHashMap<>();
        Map<Integer, String> maxSeverity = new LinkedHashMap<>();

        List<SimilarityCalculationResponse.SimilarityPair> pairs = new ArrayList<>();
        Map<String, SimilarityResult> bestByPair = new LinkedHashMap<>();
        Map<String, Double> astByPair = new LinkedHashMap<>();

        List<SimilarityResult> results = similarityResultRepository.findByAssignmentId(assignmentId);
        for (SimilarityResult result : results) {
            if (result == null || result.getFirstSnippet() == null || result.getSecondSnippet() == null) {
                continue;
            }
            Integer firstId = result.getFirstSnippet().getCodeId();
            Integer secondId = result.getSecondSnippet().getCodeId();
            if (firstId == null || secondId == null || firstId.equals(secondId)) {
                continue;
            }
            if (!snippetById.containsKey(firstId) || !snippetById.containsKey(secondId)) {
                continue;
            }
            String key = Math.min(firstId, secondId) + "-" + Math.max(firstId, secondId);

            // AST-CC duoc luu rieng (MethodType.AST) boi job AST; gom lai de gan
            // vao cap COMPOSITE duoi dang mot cot rieng, khong tron vao diem tong.
            if (result.getMethodType() == MethodType.AST) {
                double astScore = result.getSimScore() != null
                        ? result.getSimScore().doubleValue()
                        : readNumber(AST_PATTERN, result.getDetailJson(), 0);
                astByPair.merge(key, astScore, Math::max);
                continue;
            }
            // Chi lay ket qua tong hop; cac ban ghi theo tung phuong phap (neu co)
            // khong dung de hien thi cap tuong dong.
            if (result.getMethodType() != null && result.getMethodType() != MethodType.COMPOSITE) {
                continue;
            }

            SimilarityResult current = bestByPair.get(key);
            if (current == null || compareScore(result, current) > 0) {
                bestByPair.put(key, result);
            }
        }

        for (SimilarityResult result : bestByPair.values()) {
            Integer firstId = result.getFirstSnippet().getCodeId();
            Integer secondId = result.getSecondSnippet().getCodeId();
            String detailJson = result.getDetailJson();
            String pairKey = Math.min(firstId, secondId) + "-" + Math.max(firstId, secondId);

            // Tinh truoc cac metric de tranh chay regex nhieu lan (giu nguyen logic).
            String severity = readText(SEVERITY_PATTERN, detailJson, "NONE");
            int matchingSegments = (int) readNumber(MATCHES_PATTERN, detailJson, 0);
            double winnowingScore = readNumber(WINNOWING_PATTERN, detailJson, 0);
            double tfidfScore = readNumber(TFIDF_PATTERN, detailJson, 0);
            double structuralScore = readNumber(STRUCTURAL_PATTERN, detailJson, 0);

            BigDecimal overall = result.getSimScore() == null ? BigDecimal.ZERO : result.getSimScore();
            Double astScore = astByPair.get(pairKey);
            pairs.add(new SimilarityCalculationResponse.SimilarityPair(
                    firstId,
                    secondId,
                    snippetById.get(firstId).getStudentName(),
                    snippetById.get(secondId).getStudentName(),
                    overall,
                    BigDecimal.valueOf(winnowingScore),
                    BigDecimal.valueOf(tfidfScore),
                    BigDecimal.valueOf(structuralScore),
                    severity,
                    matchingSegments,
                    astScore == null ? null : BigDecimal.valueOf(astScore)
            ));

            double score = overall.doubleValue();
            bumpSnippet(firstId, score, severity, maxSimilarity, maxSeverity);
            bumpSnippet(secondId, score, severity, maxSimilarity, maxSeverity);
        }

        int processed = 0;
        int failed = 0;
        int pending = 0;
        List<SnippetProgressItem> items = new ArrayList<>(snippetById.size());

        for (CodeSnippet snippet : snippetById.values()) {
            SnippetStatus status = snippet.getStatus();
            if (status == SnippetStatus.processed) {
                processed++;
            } else if (status == SnippetStatus.failed) {
                failed++;
            } else if (status == SnippetStatus.pending) {
                pending++;
            }

            Integer codeId = snippet.getCodeId();
            items.add(new SnippetProgressItem(
                    codeId,
                    snippet.getFileName(),
                    snippet.getStudentName(),
                    status == null ? SnippetStatus.pending.name() : status.name(),
                    snippet.getAlgorithmName(),
                    BigDecimal.valueOf(maxSimilarity.getOrDefault(codeId, 0.0)),
                    maxSeverity.getOrDefault(codeId, "NONE")
            ));
        }

        boolean done = allowDone && pending == 0;
        log.debug("Progress snapshot {}: {}/{} snippets processed ({} failed, {} pending)",
                assignmentId, processed, snippetById.size(), failed, pending);

        SnippetProgressResponse result = new SnippetProgressResponse(
                assignmentId,
                snippetById.size(),
                processed,
                failed,
                pending,
                done,
                items,
                pairs,
                LocalDateTime.now()
        );
        snapshotCache.put(cacheKey, new CachedSnapshot(result, System.currentTimeMillis() + SNAPSHOT_CACHE_TTL_MS));
        return result;
    }

    private static SnippetProgressResponse empty(String assignmentId, boolean allowDone) {
        return new SnippetProgressResponse(
                assignmentId, 0, 0, 0, 0, allowDone, List.of(), List.of(), LocalDateTime.now());
    }

    /**
     * Chuyen anh chup tien trinh thanh response cua endpoint
     * {@code GET /api/v1/similarity/results/{assignmentId}}.
     *
     * <p>Dung lai chinh cac cap da tinh va luu trong DB, khong tinh lai O(n^2).
     * Nho vay endpoint doc ket qua tra ve trong vai mili giay.</p>
     */
    public SimilarityCalculationResponse toComparisonResponse(SnippetProgressResponse progress) {
        if (progress == null || progress.total() == 0) {
            String assignmentId = progress == null ? null : progress.assignmentId();
            return new SimilarityCalculationResponse(
                    false,
                    "No snippets found for this assignment",
                    assignmentId,
                    0,
                    0,
                    List.of(),
                    LocalDateTime.now()
            );
        }

        List<SimilarityCalculationResponse.SimilarityPair> pairs =
                progress.pairs() == null ? List.of() : progress.pairs();

        int plagiarismDetected = 0;
        for (SimilarityCalculationResponse.SimilarityPair pair : pairs) {
            if (pair.overallSimilarity() != null
                    && pair.overallSimilarity().doubleValue() >= plagiarismThreshold) {
                plagiarismDetected++;
            }
        }

        return new SimilarityCalculationResponse(
                true,
                String.format("Calculated %d comparisons, detected %d potential plagiarism cases",
                        pairs.size(), plagiarismDetected),
                progress.assignmentId(),
                pairs.size(),
                plagiarismDetected,
                pairs,
                LocalDateTime.now()
        );
    }

    private static void bumpSnippet(Integer codeId,
                                    double score,
                                    String severity,
                                    Map<Integer, Double> maxSimilarity,
                                    Map<Integer, String> maxSeverity) {
        maxSimilarity.merge(codeId, score, Math::max);
        String current = maxSeverity.get(codeId);
        if (current == null || rank(severity) > rank(current)) {
            maxSeverity.put(codeId, severity);
        }
    }

    private static int rank(String severity) {
        return severity == null ? 0 : SEVERITY_RANK.getOrDefault(severity.toUpperCase(), 0);
    }

    private static int compareScore(SimilarityResult left, SimilarityResult right) {
        BigDecimal a = left.getSimScore() == null ? BigDecimal.ZERO : left.getSimScore();
        BigDecimal b = right.getSimScore() == null ? BigDecimal.ZERO : right.getSimScore();
        return a.compareTo(b);
    }

    private static Pattern metricPattern(String name) {
        return Pattern.compile(String.format(METRIC_PATTERN_TEMPLATE, name));
    }

    private static String readText(Pattern pattern, String json, String fallback) {
        if (json == null || json.isBlank()) {
            return fallback;
        }
        Matcher matcher = pattern.matcher(json);
        return matcher.find() ? matcher.group(1) : fallback;
    }

    private static double readNumber(Pattern pattern, String json, double fallback) {
        if (json == null || json.isBlank()) {
            return fallback;
        }
        Matcher matcher = pattern.matcher(json);
        if (!matcher.find()) {
            return fallback;
        }
        try {
            return Double.parseDouble(matcher.group(1));
        } catch (NumberFormatException e) {
            return fallback;
        }
    }
    public void publishProgress(String assignmentId, boolean allowDone) {
        if (assignmentId == null || assignmentId.isBlank()) {
            return;
        }
        if (progressPublisher == null || !progressPublisher.hasSubscribers(assignmentId)) {
            return;
        }
        try {
            SnippetProgressResponse snapshot = snapshot(assignmentId, allowDone);
            progressPublisher.publish(snapshot);
        } catch (Exception e) {
            log.warn("Cannot publish progress for assignment {}: {}", assignmentId, e.getMessage());
        }
    }
}
