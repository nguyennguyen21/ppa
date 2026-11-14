package makko.dev.application.service.similarity;

import makko.dev.application.dto.response.SimilarityCalculationResponse;
import makko.dev.application.service.cache.TtlCache;
import makko.dev.application.usecase.plagiarism.CalculateSimilarityUseCase;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/**
 * Lop doc ket qua tuong dong co cache cho endpoint GET.
 *
 * <p>Truoc day {@code GET /api/v1/similarity/results/{assignmentId}} tinh lai
 * toan bo moi lan goi (O(n^2) cap snippet). Voi assignment lon, moi lan mo
 * trang lai dot CPU. Lop nay giu nguyen logic tinh toan cua
 * {@link CalculateSimilarityUseCase} nhung them cache TTL ngan va chu dong
 * cap nhat cache sau khi POST calculate.</p>
 */
@Service
public class SimilarityResultsQueryService {

    private static final Logger log = LoggerFactory.getLogger(SimilarityResultsQueryService.class);

    /** Tien to khoa cache ket qua tuong dong. */
    public static final String CACHE_PREFIX = "similarity:";

    private final CalculateSimilarityUseCase calculateSimilarityUseCase;
    private final TtlCache cache;
    private final long cacheTtlSeconds;

    public SimilarityResultsQueryService(CalculateSimilarityUseCase calculateSimilarityUseCase,
                                         TtlCache cache,
                                         @Value("${ppa.cache.similarity-ttl-seconds:15}") long cacheTtlSeconds) {
        this.calculateSimilarityUseCase = calculateSimilarityUseCase;
        this.cache = cache;
        this.cacheTtlSeconds = cacheTtlSeconds;
    }

    /**
     * Doc ket qua tuong dong: tra cache neu con han, nguoc lai tinh toan nhu cu.
     */
    public SimilarityCalculationResponse getResults(String assignmentId) {
        return cache.get(CACHE_PREFIX + assignmentId, cacheTtlSeconds,
                () -> calculateSimilarityUseCase.execute(assignmentId));
    }

    /** Cap nhat cache ngay sau khi tinh toan lai (POST calculate). */
    public void put(String assignmentId, SimilarityCalculationResponse response) {
        if (response != null && response.success()) {
            cache.put(CACHE_PREFIX + assignmentId, response, cacheTtlSeconds);
            log.debug("Cached similarity results for assignment {}", assignmentId);
        } else {
            cache.invalidate(CACHE_PREFIX + assignmentId);
        }
    }

    /** Xoa cache cua mot assignment (khi du lieu snippet thay doi). */
    public void invalidate(String assignmentId) {
        cache.invalidate(CACHE_PREFIX + assignmentId);
    }

    /** Xoa toan bo cache tuong dong. */
    public void invalidateAll() {
        cache.invalidatePrefix(CACHE_PREFIX);
    }
}
