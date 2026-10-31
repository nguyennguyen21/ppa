package makko.dev.application.service;

import makko.dev.domain.entity.CodeFeatureMetrics;
import makko.dev.domain.entity.CodeSnippet;
import makko.dev.domain.entity.KgramIndex;
import makko.dev.domain.repository.KgramIndexRepository;
import makko.dev.domain.repository.SimilarityResultRepository;
import makko.dev.domain.enums.MethodType; // <-- THÊM IMPORT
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


    public SimilarityCalculationService(WinnowingService winnowingService,
                                        KgramIndexRepository kgramIndexRepository , SimilarityResultRepository similarityResultRepository) {
        this.winnowingService = winnowingService;
        this.kgramIndexRepository = kgramIndexRepository;
        this.similarityResultRepository = similarityResultRepository; // <-- THÊM DÒNG NÀY ĐỂ FIX LỖI "might not have been initialized"
    }

    /**
     * Calculate similarity between 2 snippets.
     * Fingerprints are loaded from DB (much faster than recalculating).
     */
    public SimilarityResult calculateSimilarity(CodeSnippet snippet1, CodeFeatureMetrics metrics1,
                                                CodeSnippet snippet2, CodeFeatureMetrics metrics2) {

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

        // Weighted average: Winnowing 60%, TF-IDF 25%, Structural 15%
        BigDecimal overallSimilarity = winnowingSimilarity.multiply(new BigDecimal("0.60"))
                .add(tfidfSimilarity.multiply(new BigDecimal("0.25")))
                .add(structuralSimilarity.multiply(new BigDecimal("0.15")))
                .setScale(4, RoundingMode.HALF_UP);

        // Matching segments
        List<WinnowingService.MatchSegment> matchingSegments =
                winnowingService.findMatchingSegments(fingerprints1, fingerprints2);

        String severity = determineSeverity(overallSimilarity);

        long endTime = System.currentTimeMillis();

        log.info("Similarity: {} vs {} = {} ({}) in {} ms",
                snippet1.getCodeId(), snippet2.getCodeId(),
                overallSimilarity, severity, (endTime - startTime));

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

        // Gọi lại hàm calculateSimilarity cũ (trả về record)
        SimilarityResult calcResult = calculateSimilarity(snippet1, metrics1, snippet2, metrics2);

        long endTime = System.currentTimeMillis();

        // Map sang Entity (Dùng Fully Qualified Name để tránh trùng tên với record SimilarityResult ở cuối file)
        makko.dev.domain.entity.SimilarityResult entity = new makko.dev.domain.entity.SimilarityResult();
        entity.setFirstSnippet(snippet1);
        entity.setSecondSnippet(snippet2);
        entity.setMethodType(methodType != null ? methodType : MethodType.COMPOSITE);
        entity.setSimScore(calcResult.overallSimilarity());
        entity.setThresholdPassed(calcResult.overallSimilarity().compareTo(threshold) >= 0);
        entity.setThresholdValue(threshold);
        entity.setWeightConfig("{\"winnowing\":0.60,\"tfidf\":0.25,\"structural\":0.15}");
        entity.setExecutionTimeMs(BigDecimal.valueOf(endTime - startTime));

        // Đóng gói chi tiết vào JSON
        String detailJson = String.format(
                "{\"winnowing\":%s,\"tfidf\":%s,\"structural\":%s,\"severity\":\"%s\",\"matches\":%d,\"fp1\":%d,\"fp2\":%d}",
                calcResult.winnowingSimilarity(), calcResult.tfidfSimilarity(), calcResult.structuralSimilarity(),
                calcResult.severity(), calcResult.matchingSegmentsCount(), calcResult.fingerprintCount1(), calcResult.fingerprintCount2()
        );
        entity.setDetailJson(detailJson);
        entity.setCreatedAt(LocalDateTime.now());

        // Lưu vào DB thông qua Repository
        makko.dev.domain.entity.SimilarityResult savedEntity = similarityResultRepository.save(entity);
        log.info("✅ Đã lưu kết quả so sánh ID: {} giữa snippet {} và {} vào DB.",
                savedEntity.getResultId(), snippet1.getCodeId(), snippet2.getCodeId());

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
                hash = Long.parseLong(index.getKgramHash(), 16);
            } catch (NumberFormatException e) {
                log.warn("Invalid kgram hash format: {}", index.getKgramHash());
                continue;
            }

            if (index.getPositions() != null && !index.getPositions().isBlank()) {
                for (String pos : index.getPositions().split(",")) {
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

        String[] tokens1 = code1.toLowerCase().split("\\W+");
        String[] tokens2 = code2.toLowerCase().split("\\W+");

        Map<String, Integer> tf1 = calculateTermFrequency(tokens1);
        Map<String, Integer> tf2 = calculateTermFrequency(tokens2);

        Set<String> vocabulary = new HashSet<>();
        vocabulary.addAll(tf1.keySet());
        vocabulary.addAll(tf2.keySet());

        double[] vector1 = new double[vocabulary.size()];
        double[] vector2 = new double[vocabulary.size()];

        int idx = 0;
        for (String term : vocabulary) {
            vector1[idx] = tf1.getOrDefault(term, 0);
            vector2[idx] = tf2.getOrDefault(term, 0);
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

    private Map<String, Integer> calculateTermFrequency(String[] tokens) {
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