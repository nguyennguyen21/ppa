package makko.dev.application.usecase.similarity;

import makko.dev.application.dto.response.AiReferenceMatchResponse;
import makko.dev.application.service.similarity.SimilarityCalculationService;
import makko.dev.domain.entity.CodeFeatureMetrics;
import makko.dev.domain.entity.CodeSnippet;
import makko.dev.domain.enums.SnippetStatus;
import makko.dev.domain.repository.CodeFeatureMetricsRepository;
import makko.dev.domain.repository.CodeSnippetRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Tim snippet code AI giong nhat voi mot bai nop.
 *
 * <p>Thu vien tham chieu la cac snippet da xu ly co ten file bat dau bang
 * {@code ppa.ai-reference.file-prefix} (mac dinh {@code AI_}, vi du
 * {@code AI_01_count_distinct.cpp}). Ket qua chi de hien them mot khung doi
 * chieu tren UI, <b>khong</b> ghi vao {@code similarity_results} nen khong lam
 * thay doi diem tuong dong giua cac bai nop.</p>
 */
@Service
public class FindAiReferenceMatchUseCase {

    private static final Logger log = LoggerFactory.getLogger(FindAiReferenceMatchUseCase.class);

    /** Ket qua duoc giu lai ngan han de bam qua lai giua cac bai khong phai tinh lai. */
    private static final long CACHE_TTL_MS = 120_000L;
    private static final int CACHE_MAX_ENTRIES = 500;

    private final CodeSnippetRepository snippetRepository;
    private final CodeFeatureMetricsRepository metricsRepository;
    private final SimilarityCalculationService similarityService;

    private final Map<Integer, CacheEntry> cache = new ConcurrentHashMap<>();
    private volatile List<CodeSnippet> referenceCache;
    private volatile long referenceCacheAt;

    @Value("${ppa.ai-reference.file-prefix:AI_}")
    private String referenceFilePrefix = "AI_";

    @Value("${ppa.ai-reference.threshold:0.60}")
    private double threshold = 0.60;

    public FindAiReferenceMatchUseCase(CodeSnippetRepository snippetRepository,
                                       CodeFeatureMetricsRepository metricsRepository,
                                       SimilarityCalculationService similarityService) {
        this.snippetRepository = snippetRepository;
        this.metricsRepository = metricsRepository;
        this.similarityService = similarityService;
    }

    /**
     * So snippet voi toan bo thu vien AI va tra ve cap giong nhat.
     */
    @Transactional(readOnly = true)
    public AiReferenceMatchResponse findBestMatch(Integer codeId) {
        if (codeId == null) {
            return AiReferenceMatchResponse.notFound(null, threshold);
        }

        CacheEntry cached = cache.get(codeId);
        if (cached != null && cached.expiresAt > System.currentTimeMillis()) {
            return cached.value;
        }

        AiReferenceMatchResponse response = computeBestMatch(codeId);

        if (cache.size() >= CACHE_MAX_ENTRIES) {
            cache.clear();
        }
        cache.put(codeId, new CacheEntry(response, System.currentTimeMillis() + CACHE_TTL_MS));
        return response;
    }

    private AiReferenceMatchResponse computeBestMatch(Integer codeId) {
        CodeSnippet target = snippetRepository.findById(codeId).orElse(null);
        if (target == null || target.getCodeId() == null) {
            return AiReferenceMatchResponse.notFound(codeId, threshold);
        }

        // Ban than la file AI thi khong so voi thu vien AI nua.
        String targetName = target.getFileName() == null ? "" : target.getFileName();
        if (targetName.startsWith(referenceFilePrefix)) {
            return AiReferenceMatchResponse.notFound(codeId, threshold);
        }

        Optional<CodeFeatureMetrics> targetMetrics = metricsRepository.findByCodeSnippetId(codeId);
        if (targetMetrics.isEmpty()) {
            return AiReferenceMatchResponse.notFound(codeId, threshold);
        }

        String targetLanguage = languageOf(target);
        List<CodeSnippet> references = aiReferences();
        if (references.isEmpty()) {
            return AiReferenceMatchResponse.notFound(codeId, threshold);
        }

        CodeSnippet bestSnippet = null;
        SimilarityCalculationService.SimilarityResult bestResult = null;

        for (CodeSnippet reference : references) {
            if (reference.getCodeId() == null || reference.getCodeId().equals(codeId)) {
                continue;
            }
            if (!isSameLanguage(targetLanguage, languageOf(reference))) {
                continue;
            }
            if (reference.getAssignmentId() != null
                    && reference.getAssignmentId().equals(target.getAssignmentId())) {
                // Khong so voi snippet AI nam trong chinh assignment dang xet.
                continue;
            }

            Optional<CodeFeatureMetrics> referenceMetrics =
                    metricsRepository.findByCodeSnippetId(reference.getCodeId());
            if (referenceMetrics.isEmpty()) {
                continue;
            }

            try {
                var result = similarityService.calculateSimilarity(
                        target, targetMetrics.get(), reference, referenceMetrics.get(), false);
                if (bestResult == null
                        || result.overallSimilarity().compareTo(bestResult.overallSimilarity()) > 0) {
                    bestResult = result;
                    bestSnippet = reference;
                }
            } catch (Exception e) {
                log.debug("Khong so duoc snippet {} voi AI {}: {}",
                        codeId, reference.getCodeId(), e.getMessage());
            }
        }

        if (bestResult == null || bestSnippet == null) {
            return AiReferenceMatchResponse.notFound(codeId, threshold);
        }

        BigDecimal overall = bestResult.overallSimilarity() == null
                ? BigDecimal.ZERO : bestResult.overallSimilarity();

        log.info("AI reference match for snippet {}: {} ({}) score={}",
                codeId, bestSnippet.getFileName(), bestSnippet.getCodeId(), overall);

        return new AiReferenceMatchResponse(
                true,
                codeId,
                bestSnippet.getCodeId(),
                bestSnippet.getFileName(),
                bestSnippet.getStudentName(),
                overall,
                bestResult.winnowingSimilarity(),
                bestResult.tfidfSimilarity(),
                bestResult.structuralSimilarity(),
                bestResult.severity(),
                bestResult.matchingSegmentsCount(),
                overall.doubleValue() >= threshold
                        && (bestResult.severity() == null
                        || !"NONE".equalsIgnoreCase(bestResult.severity())),
                threshold
        );
    }

    /** Danh sach snippet AI da xu ly, cache ngan han vi hau nhu khong doi. */
    private List<CodeSnippet> aiReferences() {
        List<CodeSnippet> cached = referenceCache;
        if (cached != null && System.currentTimeMillis() - referenceCacheAt < CACHE_TTL_MS) {
            return cached;
        }

        List<CodeSnippet> loaded = snippetRepository.findByFileNameStartingWithAndStatus(
                referenceFilePrefix, SnippetStatus.processed);
        List<CodeSnippet> usable = new ArrayList<>();
        for (CodeSnippet snippet : loaded) {
            if (snippet.getCodeId() != null
                    && snippet.getNormalizedContent() != null
                    && !snippet.getNormalizedContent().isBlank()) {
                usable.add(snippet);
            }
        }

        referenceCache = usable;
        referenceCacheAt = System.currentTimeMillis();
        log.info("AI reference library loaded: {} snippets (prefix '{}')",
                usable.size(), referenceFilePrefix);
        return usable;
    }

    private static String languageOf(CodeSnippet snippet) {
        String language = snippet.getDetectedLanguage();
        if (language == null || language.isBlank()) {
            language = snippet.getLanguage();
        }
        return language == null ? "" : language.toLowerCase();
    }

    /** C va C++ dung chung lexer nen coi la tuong thich, giong token-clone detection. */
    private static boolean isSameLanguage(String left, String right) {
        if (left.equals(right)) {
            return true;
        }
        return isCFamily(left) && isCFamily(right);
    }

    private static boolean isCFamily(String language) {
        return language.equals("c") || language.equals("cpp") || language.equals("c++");
    }

    private record CacheEntry(AiReferenceMatchResponse value, long expiresAt) {
    }
}
