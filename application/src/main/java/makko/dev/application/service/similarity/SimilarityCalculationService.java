package makko.dev.application.service.similarity;

import makko.dev.domain.entity.CodeFeatureMetrics;
import makko.dev.domain.entity.CodeSnippet;
import makko.dev.domain.entity.KgramIndex;
import makko.dev.domain.repository.KgramIndexRepository;
import makko.dev.domain.repository.SimilarityResultRepository;
import makko.dev.domain.enums.MethodType; // <-- THÊM IMPORT
import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime; // <-- THÊM IMPORT
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
public class SimilarityCalculationService {

    private static final Logger log = LoggerFactory.getLogger(SimilarityCalculationService.class);

    private final WinnowingService winnowingService;
    private final KgramIndexRepository kgramIndexRepository;
    private final SimilarityResultRepository similarityResultRepository;
    private final makko.dev.application.service.lexer.CodeLexerService codeLexer;

    /**
     * Khoa theo dai (stripe) cho cap snippet+method, tranh race condition khi
     * chay song song. Dung mang co dinh thay vi map tang dan: map se giu mot
     * Object cho moi cap da tung xu ly -> ro ri bo nho khi chay lau.
     */
    private static final Object[] PAIR_LOCKS = new Object[128];

    static {
        for (int i = 0; i < PAIR_LOCKS.length; i++) {
            PAIR_LOCKS[i] = new Object();
        }
    }

    @org.springframework.beans.factory.annotation.Value("${similarity.weights.winnowing:0.60}")
    private double wWinnowing = 0.60;
    @org.springframework.beans.factory.annotation.Value("${similarity.weights.tfidf:0.25}")
    private double wTfidf = 0.25;
    @org.springframework.beans.factory.annotation.Value("${similarity.weights.structural:0.15}")
    private double wStructural = 0.15;

    /**
     * Cong toi thieu de mot cap duoc coi la sao chep. Diem tong hop van duoc
     * tinh nhu cu, nhung neu khong co du doan khop thuc su (winnowing) va
     * khong du doan khop lien tiep thi severity bi ha ve NONE.
     *
     * <p>Mac dinh 0 trong ma de khong doi hanh vi unit test / standalone; cau
     * hinh san xuat dat {@code similarity.gate.*} trong application.yaml.</p>
     */
    @org.springframework.beans.factory.annotation.Value("${similarity.gate.min-winnowing:0.0}")
    private double minWinnowingSimilarity = 0.0;

    @org.springframework.beans.factory.annotation.Value("${similarity.gate.min-matching-segments:0}")
    private int minMatchingSegments = 0;

    public SimilarityCalculationService(WinnowingService winnowingService,
                                        KgramIndexRepository kgramIndexRepository,
                                        SimilarityResultRepository similarityResultRepository,
                                        @org.springframework.beans.factory.annotation.Qualifier("CLexerParse")
                                        makko.dev.application.service.lexer.CodeLexerService codeLexer) {
        this.winnowingService = winnowingService;
        this.kgramIndexRepository = kgramIndexRepository;
        this.similarityResultRepository = similarityResultRepository;
        this.codeLexer = codeLexer;
    }

    /**
     * Kiem tra trong so khi khoi dong: khong am, tong duong. Neu tong khac 1 thi
     * chuan hoa de diem tong hop van nam trong [0,1] va khong bi lech thang do.
     */
    @PostConstruct
    void validateWeights() {
        if (wWinnowing < 0 || wTfidf < 0 || wStructural < 0) {
            log.warn("Similarity weights must be non-negative (winnowing={}, tfidf={}, structural={}); "
                            + "negative values are clamped to 0.",
                    wWinnowing, wTfidf, wStructural);
            wWinnowing = Math.max(0.0, wWinnowing);
            wTfidf = Math.max(0.0, wTfidf);
            wStructural = Math.max(0.0, wStructural);
        }
        double sum = wWinnowing + wTfidf + wStructural;
        if (sum <= 0.0) {
            log.warn("Similarity weights sum to 0; falling back to defaults 0.60/0.25/0.15.");
            wWinnowing = 0.60;
            wTfidf = 0.25;
            wStructural = 0.15;
            sum = 1.0;
        }
        if (Math.abs(sum - 1.0) > 1e-6) {
            log.warn("Similarity weights sum to {} (expected 1.0); normalizing.", sum);
            wWinnowing /= sum;
            wTfidf /= sum;
            wStructural /= sum;
        }
    }

    /**
     * Calculate similarity between 2 snippets.
     * Fingerprints are loaded from DB (much faster than recalculating).
     */
    public SimilarityResult calculateSimilarity(CodeSnippet snippet1, CodeFeatureMetrics metrics1,
                                                CodeSnippet snippet2, CodeFeatureMetrics metrics2) {
        return calculateSimilarity(snippet1, metrics1, snippet2, metrics2, true);
    }

    /**
     * Nhu {@link #calculateSimilarity(CodeSnippet, CodeFeatureMetrics, CodeSnippet, CodeFeatureMetrics)}
     * nhung cho phep tat log INFO.
     *
     * <p>Dung khi so mot snippet voi ca thu vien tham chieu (vai chuc cap):
     * log INFO tung cap se lam ngap log, trong khi day chi la thao tac doc.</p>
     */
    public SimilarityResult calculateSimilarity(CodeSnippet snippet1, CodeFeatureMetrics metrics1,
                                                CodeSnippet snippet2, CodeFeatureMetrics metrics2,
                                                boolean verboseLog) {

        log.debug("Calculating similarity between snippet {} and {}",
                snippet1.getCodeId(), snippet2.getCodeId());

        long startTime = System.currentTimeMillis();

        // Load fingerprints from DB
        List<KgramIndex> kgramIndices1 = kgramIndexRepository.findByCodeSnippetId(snippet1.getCodeId());
        List<KgramIndex> kgramIndices2 = kgramIndexRepository.findByCodeSnippetId(snippet2.getCodeId());

        // Convert to WinnowingService.Fingerprint (rebuild from persisted format)
        List<WinnowingService.Fingerprint> fingerprints1 = convertToWinnowingFingerprints(kgramIndices1);
        List<WinnowingService.Fingerprint> fingerprints2 = convertToWinnowingFingerprints(kgramIndices2);

        // Winnowing similarity (Jaccard)
        BigDecimal winnowingSimilarity = winnowingService.calculateSimilarity(fingerprints1, fingerprints2);

        // TF-IDF cosine similarity
        BigDecimal tfidfSimilarity = calculateTfidfSimilarity(
                snippet1.getNormalizedContent(),
                snippet2.getNormalizedContent()
        );

        // Structural similarity
        BigDecimal structuralSimilarity = calculateStructuralSimilarity(metrics1, metrics2);

        // Weighted average: weights configurable via application.yaml (similarity.weights.*)
        BigDecimal overallSimilarity = winnowingSimilarity.multiply(BigDecimal.valueOf(wWinnowing))
                .add(tfidfSimilarity.multiply(BigDecimal.valueOf(wTfidf)))
                .add(structuralSimilarity.multiply(BigDecimal.valueOf(wStructural)))
                .setScale(4, RoundingMode.HALF_UP);

        // Matching segments
        List<WinnowingService.MatchSegment> matchingSegments =
                winnowingService.findMatchingSegments(fingerprints1, fingerprints2);

        // Cong toi thieu: khong the ket luan sao chep chi dua vao diem tong
        // hop (TF-IDF/structural co the cao do cung bai toan, khong phai copy).
        boolean gatePassed = passesPlagiarismGate(
                winnowingSimilarity.doubleValue(), matchingSegments.size());
        String severity = gatePassed ? determineSeverity(overallSimilarity) : "NONE";
        if (!gatePassed) {
            log.debug("Similarity gate failed for {} vs {}: winnowing={}, segments={} "
                            + "(min winnowing={}, min segments={})",
                    snippet1.getCodeId(), snippet2.getCodeId(), winnowingSimilarity,
                    matchingSegments.size(), minWinnowingSimilarity, minMatchingSegments);
        }

        long endTime = System.currentTimeMillis();

        if (verboseLog) {
            log.info("Similarity: {} vs {} = {} ({}) in {} ms",
                    snippet1.getCodeId(), snippet2.getCodeId(),
                    overallSimilarity, severity, (endTime - startTime));
        } else {
            log.debug("Similarity: {} vs {} = {} ({}) in {} ms",
                    snippet1.getCodeId(), snippet2.getCodeId(),
                    overallSimilarity, severity, (endTime - startTime));
        }

        return new SimilarityResult(
                snippet1.getCodeId(),
                snippet2.getCodeId(),
                overallSimilarity,
                winnowingSimilarity,
                tfidfSimilarity,
                structuralSimilarity,
                severity,
                matchingSegments.size(),
                fingerprints1.size(),
                fingerprints2.size()
        );
    }

    // 🆕 THÊM METHOD MỚI ĐỂ TÍNH TOÁN VÀ LƯU XUỐNG DATABASE
    public makko.dev.domain.entity.SimilarityResult calculateAndSave(CodeSnippet snippet1, CodeFeatureMetrics metrics1,
                                                                     CodeSnippet snippet2, CodeFeatureMetrics metrics2,
                                                                     MethodType methodType, BigDecimal threshold) {
        long startTime = System.currentTimeMillis();

        // Gọi lại hàm calculateSimilarity (log tắt để không spam trong hot-loop)
        SimilarityResult calcResult = calculateSimilarity(snippet1, metrics1, snippet2, metrics2, false);

        long endTime = System.currentTimeMillis();

        // Map sang Entity (Dùng Fully Qualified Name để tránh trùng tên với record SimilarityResult ở cuối file)
        // Chuan hoa thu tu cap: luon luu (id nho, id lon). Similarity la doi
        // xung, nhung neu luu theo chieu "snippet dang xu ly truoc" thi khi
        // reprocess se sinh them mot ban ghi (2,1) ben canh (1,2) va khong bi
        // rang buoc UNIQUE (first, second, method) chan lai.
        Integer id1 = snippet1.getCodeId();
        Integer id2 = snippet2.getCodeId();
        CodeSnippet firstSnippet = snippet1;
        CodeSnippet secondSnippet = snippet2;
        if (id1 != null && id2 != null && id1 > id2) {
            firstSnippet = snippet2;
            secondSnippet = snippet1;
        }

        makko.dev.domain.entity.SimilarityResult entity = new makko.dev.domain.entity.SimilarityResult();
        entity.setFirstSnippet(firstSnippet);
        entity.setSecondSnippet(secondSnippet);
        entity.setMethodType(methodType != null ? methodType : MethodType.COMPOSITE);
        entity.setSimScore(calcResult.overallSimilarity());
        // Chi vuot nguong khi diem tong hop dat VA cong winnowing/matching
        // segment dat. Severity = NONE la dau hieu cong da truot.
        boolean gatePassed = !"NONE".equalsIgnoreCase(calcResult.severity());
        entity.setThresholdPassed(calcResult.overallSimilarity().compareTo(threshold) >= 0
                && gatePassed);
        entity.setThresholdValue(threshold);
        entity.setWeightConfig(String.format("{\"winnowing\":%.2f,\"tfidf\":%.2f,\"structural\":%.2f}", wWinnowing, wTfidf, wStructural));
        entity.setExecutionTimeMs(BigDecimal.valueOf(endTime - startTime));

        // Đóng gói chi tiết vào JSON
        String detailJson = String.format(
                "{\"winnowing\":%s,\"tfidf\":%s,\"structural\":%s,\"severity\":\"%s\",\"matches\":%d,"
                        + "\"gatePassed\":%s,\"minWinnowing\":%s,\"minMatchingSegments\":%d,"
                        + "\"fp1\":%d,\"fp2\":%d}",
                calcResult.winnowingSimilarity(), calcResult.tfidfSimilarity(), calcResult.structuralSimilarity(),
                calcResult.severity(), calcResult.matchingSegmentsCount(), gatePassed,
                minWinnowingSimilarity, minMatchingSegments,
                calcResult.fingerprintCount1(), calcResult.fingerprintCount2()
        );
        entity.setDetailJson(detailJson);
        entity.setCreatedAt(LocalDateTime.now());

        // Lưu vào DB thông qua Repository
        // [FIX REPROCESS] Trước đây luôn INSERT => snippet bị reprocess sẽ vi phạm
        // UNIQUE uq_sim_pair_method (snippet_first_id, snippet_second_id, method_type)
        // => lỗi "Duplicate entry" độc hại transaction chứa nó (rollback-only).
        // Giờ: nếu cặp + method đã tồn tại thì UPDATE kết quả (tính lại, không mất logic).
        MethodType effectiveMethod = methodType != null ? methodType : MethodType.COMPOSITE;
        int lockKey = 31 * (31 * Math.min(snippet1.getCodeId(), snippet2.getCodeId())
                + Math.max(snippet1.getCodeId(), snippet2.getCodeId()))
                + effectiveMethod.ordinal();
        Object lock = PAIR_LOCKS[Math.floorMod(lockKey, PAIR_LOCKS.length)];

        makko.dev.domain.entity.SimilarityResult savedEntity;
        synchronized (lock) {
            makko.dev.domain.entity.SimilarityResult existingResult = similarityResultRepository
                    .findBySnippetPairAndMethod(firstSnippet.getCodeId(), secondSnippet.getCodeId(), effectiveMethod)
                    .orElse(null);
            if (existingResult == null) {
                // Du lieu cu co the luu cap theo thu tu nguoc (2,1). Tai su dung ban
                // ghi do thay vi chen them (1,2): tranh 2 dong cho cung mot cap.
                existingResult = similarityResultRepository
                        .findBySnippetPairAndMethod(secondSnippet.getCodeId(), firstSnippet.getCodeId(), effectiveMethod)
                        .orElse(null);
            }
            if (existingResult != null && existingResult.getResultId() != null) {
                entity.setResultId(existingResult.getResultId());
            }
            savedEntity = existingResult != null && existingResult.getResultId() != null
                    ? similarityResultRepository.update(entity)
                    : similarityResultRepository.save(entity);
            log.debug("Đã lưu kết quả so sánh ID: {} giữa snippet {} và {} vào DB.",
                    savedEntity.getResultId(), snippet1.getCodeId(), snippet2.getCodeId());
        }

        return savedEntity;
    }

    /**
     * Rebuilds Fingerprint list from persisted KgramIndex rows.
     * Each row may contain multiple positions (e.g. "5,7,12") -> one Fingerprint per position.
     * Note: Fingerprint doesn't carry raw value, so we use hash as identifier.
     */
    private List<WinnowingService.Fingerprint> convertToWinnowingFingerprints(List<KgramIndex> kgramIndices) {
        List<WinnowingService.Fingerprint> fingerprints = new ArrayList<>();

        for (KgramIndex index : kgramIndices) {
            long hash;
            try {
                hash = Long.parseUnsignedLong(index.getKgramHash(), 16);
            } catch (NumberFormatException e) {
                log.warn("Invalid kgram hash format: {}", index.getKgramHash());
                continue;
            }

            if (index.getPositions() != null && !index.getPositions().isBlank()) {
                for (String pos : index.getPositions().split("[^0-9]+")) {
                    String trimmed = pos.trim();
                    if (!trimmed.isEmpty()) {
                        try {
                            fingerprints.add(new WinnowingService.Fingerprint(hash, Integer.parseInt(trimmed)));
                        } catch (NumberFormatException e) {
                            log.warn("Invalid position format: {}", trimmed);
                        }
                    }
                }
            } else {
                fingerprints.add(new WinnowingService.Fingerprint(hash, 0));
            }
        }

        return fingerprints;
    }

    private BigDecimal calculateTfidfSimilarity(String code1, String code2) {
        if (code1 == null || code2 == null) {
            return BigDecimal.ZERO;
        }

        // Use the C lexer (CLexerParse) for proper tokenization instead of split("\\W+")
        List<String> tokens1 = tokenizeForTfidf(code1);
        List<String> tokens2 = tokenizeForTfidf(code2);

        Map<String, Integer> tf1 = calculateTermFrequency(tokens1);
        Map<String, Integer> tf2 = calculateTermFrequency(tokens2);

        Set<String> vocabulary = new HashSet<>();
        vocabulary.addAll(tf1.keySet());
        vocabulary.addAll(tf2.keySet());

        if (vocabulary.isEmpty()) {
            return BigDecimal.ZERO;
        }

        // IDF thuc su tren 2 van ban: term xuat hien o ca hai van ban co IDF thap
        // hon term chi xuat hien o mot van ban. Dung cong thuc lam tron
        // log((N+1)/(df+1)) + 1 de tranh chia cho 0.
        Map<String, Integer> documentFrequency = new HashMap<>();
        for (String term : tf1.keySet()) {
            documentFrequency.merge(term, 1, Integer::sum);
        }
        for (String term : tf2.keySet()) {
            documentFrequency.merge(term, 1, Integer::sum);
        }
        final int documentCount = 2;

        double[] vector1 = new double[vocabulary.size()];
        double[] vector2 = new double[vocabulary.size()];

        int idx = 0;
        for (String term : vocabulary) {
            int df = documentFrequency.getOrDefault(term, 1);
            double idf = Math.log((documentCount + 1.0) / (df + 1.0)) + 1.0;
            vector1[idx] = tf1.getOrDefault(term, 0) * idf;
            vector2[idx] = tf2.getOrDefault(term, 0) * idf;
            idx++;
        }

        double dotProduct = 0.0;
        double norm1 = 0.0;
        double norm2 = 0.0;

        for (int i = 0; i < vector1.length; i++) {
            dotProduct += vector1[i] * vector2[i];
            norm1 += vector1[i] * vector1[i];
            norm2 += vector2[i] * vector2[i];
        }

        if (norm1 == 0 || norm2 == 0) {
            return BigDecimal.ZERO;
        }

        double similarity = dotProduct / (Math.sqrt(norm1) * Math.sqrt(norm2));
        return BigDecimal.valueOf(similarity).setScale(4, RoundingMode.HALF_UP);
    }

    /**
     * Tokenize code via CLexerParse into a list of lowercase terms for TF-IDF.
     * Skips comments, whitespace, preprocessor directives and EOF markers.
     */
    private List<String> tokenizeForTfidf(String code) {
        List<String> terms = new ArrayList<>();
        if (code == null || code.isBlank()) {
            return terms;
        }
        if (codeLexer == null) {
            // Fallback to simple split if lexer unavailable
            for (String t : code.toLowerCase().split("\\W+")) {
                if (!t.isEmpty()) terms.add(t);
            }
            return terms;
        }
        try {
            List<makko.dev.domain.entity.CodeSnippetToken> raw = codeLexer.tokenize(code);
            for (makko.dev.domain.entity.CodeSnippetToken tok : raw) {
                if (tok == null) continue;
                String type = tok.getTokenType();
                if (type == null) continue;
                if ("COMMENT".equalsIgnoreCase(type)) continue;
                if ("TOKEN_EOF".equalsIgnoreCase(type)) continue;
                if ("PREPROCESSOR".equalsIgnoreCase(type)) continue;
                if ("WHITESPACE".equalsIgnoreCase(type)) continue;
                String data = tok.getTokenData();
                if (data == null) continue;
                String trimmed = data.trim();
                if (trimmed.isEmpty()) continue;
                terms.add(trimmed.toLowerCase());
            }
        } catch (Exception e) {
            log.warn("Lexer tokenize failed for TF-IDF, falling back to split: {}", e.getMessage());
            for (String t : code.toLowerCase().split("\\W+")) {
                if (!t.isEmpty()) terms.add(t);
            }
        }
        return terms;
    }

    private Map<String, Integer> calculateTermFrequency(List<String> tokens) {
        Map<String, Integer> tf = new HashMap<>();
        for (String token : tokens) {
            if (!token.isEmpty()) {
                tf.put(token, tf.getOrDefault(token, 0) + 1);
            }
        }
        return tf;
    }

    private BigDecimal calculateStructuralSimilarity(CodeFeatureMetrics metrics1, CodeFeatureMetrics metrics2) {
        if (metrics1 == null || metrics2 == null) {
            return BigDecimal.ZERO;
        }

        double totalSimilarity = 0.0;
        int metricCount = 0;

        totalSimilarity += calculateMetricSimilarity(metrics1.getLineCount(), metrics2.getLineCount());
        metricCount++;

        totalSimilarity += calculateMetricSimilarity(metrics1.getFunctionCountFeat(), metrics2.getFunctionCountFeat());
        metricCount++;

        totalSimilarity += calculateMetricSimilarity(metrics1.getLoopCountFeat(), metrics2.getLoopCountFeat());
        metricCount++;

        totalSimilarity += calculateMetricSimilarity(metrics1.getConditionalCount(), metrics2.getConditionalCount());
        metricCount++;

        totalSimilarity += calculateMetricSimilarity(
                metrics1.getCyclomaticComplexityFeat(),
                metrics2.getCyclomaticComplexityFeat()
        );
        metricCount++;

        totalSimilarity += calculateMetricSimilarity(
                metrics1.getUniqueIdentifierCount(),
                metrics2.getUniqueIdentifierCount()
        );
        metricCount++;

        double avgSimilarity = totalSimilarity / metricCount;
        return BigDecimal.valueOf(avgSimilarity).setScale(4, RoundingMode.HALF_UP);
    }

    private double calculateMetricSimilarity(Integer value1, Integer value2) {
        if (value1 == null || value2 == null) {
            return 0.0;
        }
        if (value1 == 0 && value2 == 0) {
            return 1.0;
        }
        if (value1 == 0 || value2 == 0) {
            return 0.0;
        }

        double max = Math.max(value1, value2);
        double min = Math.min(value1, value2);
        return min / max;
    }

    /**
     * Cong toi thieu de coi mot cap la sao chep: phai co ca doan khop
     * (winnowing) va so doan khop lien tiep toi thieu. Mac dinh 0/0 = tat
     * (dung cho test); cau hinh san xuat bat bang {@code similarity.gate.*}.
     */
    public boolean passesPlagiarismGate(double winnowingSimilarity, int matchingSegments) {
        return winnowingSimilarity + 1e-9 >= Math.max(0.0, minWinnowingSimilarity)
                && matchingSegments >= Math.max(0, minMatchingSegments);
    }

    private String determineSeverity(BigDecimal similarity) {
        double sim = similarity.doubleValue();
        if (sim >= 0.90) return "CRITICAL";
        if (sim >= 0.75) return "HIGH";
        if (sim >= 0.60) return "MEDIUM";
        if (sim >= 0.40) return "LOW";
        return "NONE";
    }

    public record SimilarityResult(
            Integer snippetId1,
            Integer snippetId2,
            BigDecimal overallSimilarity,
            BigDecimal winnowingSimilarity,
            BigDecimal tfidfSimilarity,
            BigDecimal structuralSimilarity,
            String severity,
            int matchingSegmentsCount,
            int fingerprintCount1,
            int fingerprintCount2
    ) {}
}
