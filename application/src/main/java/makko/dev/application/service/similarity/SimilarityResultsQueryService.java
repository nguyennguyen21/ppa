package makko.dev.application.service.similarity;

import makko.dev.application.dto.response.SimilarityCalculationResponse;
import makko.dev.application.dto.response.SnippetProgressResponse;
import makko.dev.application.service.cache.TtlCache;
import makko.dev.application.service.snippet.SnippetProgressService;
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
 * trang lai dot CPU.</p>
 *
 * <p>Hien tai duong di chinh chi DOC cac cap da tinh san trong bang
 * {@code similarity_results} (qua {@link SnippetProgressService}) nen tra ve
 * trong vai mili giay. Chi khi du lieu cu chua co cap nao duoc luu (assignment
 * da xu ly xong nhung bang ket qua trong) moi tinh lai bang
 * {@link CalculateSimilarityUseCase} de giu tuong thich nguoc.</p>
 */
@Service
public class SimilarityResultsQueryService {

    private static final Logger log = LoggerFactory.getLogger(SimilarityResultsQueryService.class);

    /** Tien to khoa cache ket qua tuong dong. */
    public static final String CACHE_PREFIX = "similarity:";

    private final CalculateSimilarityUseCase calculateSimilarityUseCase;
    private final SnippetProgressService snippetProgressService;
    private final TtlCache cache;
    private final long cacheTtlSeconds;

    public SimilarityResultsQueryService(CalculateSimilarityUseCase calculateSimilarityUseCase,
                                         SnippetProgressService snippetProgressService,
                                         TtlCache cache,
                                         @Value("${ppa.cache.similarity-ttl-seconds:15}") long cacheTtlSeconds) {
        this.calculateSimilarityUseCase = calculateSimilarityUseCase;
        this.snippetProgressService = snippetProgressService;
        this.cache = cache;
        this.cacheTtlSeconds = cacheTtlSeconds;
    }

    /**
     * Doc ket qua tuong dong: doc nhanh tu du lieu da luu, chi cache khi
     * assignment da xu ly xong de khong tra ve ban ghi chua day du.
     */
    public SimilarityCalculationResponse getResults(String assignmentId) {
        return getResults(assignmentId, 0, 0);
    }

    /**
     * Phien ban co phan trang: {@code size <= 0} tra toan bo (tuong thich nguoc).
     */
    public SimilarityCalculationResponse getResults(String assignmentId, int page, int size) {
        SnippetProgressResponse progress = snippetProgressService.snapshot(assignmentId, true);

        // Dang xu ly: luon tra ban moi nhat va khong cache ban chua day du.
        if (progress.pending() > 0) {
            SimilarityCalculationResponse inProgress = snippetProgressService.toComparisonResponse(progress);
            return slicePairs(inProgress, page, size);
        }

        SimilarityCalculationResponse resolved = cache.get(CACHE_PREFIX + assignmentId, cacheTtlSeconds,
                () -> resolveResults(assignmentId, progress));
        return slicePairs(resolved, page, size);
    }

    private SimilarityCalculationResponse slicePairs(SimilarityCalculationResponse response, int page, int size) {
        if (response == null || size <= 0 || response.pairs() == null || response.pairs().size() <= size) {
            return response;
        }
        int from = Math.max(0, page) * size;
        if (from >= response.pairs().size()) {
            from = Math.max(0, response.pairs().size() - size);
        }
        int to = Math.min(from + size, response.pairs().size());
        java.util.List<SimilarityCalculationResponse.SimilarityPair> sliced = new java.util.ArrayList<>(response.pairs().subList(from, to));
        return new SimilarityCalculationResponse(
                response.success(),
                response.message(),
                response.assignmentId(),
                sliced.size(),
                response.plagiarismDetected(),
                sliced,
                response.executedAt()
        );
    }

    /**
     * Doc ket qua nhanh tu du lieu da luu. Chi tinh lai toan bo khi assignment
     * da xu ly xong ma khong co cap nao trong DB (du lieu cu truoc khi pipeline
     * luu san ket qua).
     */
    private SimilarityCalculationResponse resolveResults(String assignmentId,
                                                         SnippetProgressResponse progress) {
        boolean hasPairs = progress.pairs() != null && !progress.pairs().isEmpty();
        if (!hasPairs && progress.total() > 0) {
            log.debug("No stored similarity pairs for assignment {} (legacy data), recomputing.",
                    assignmentId);
            SimilarityCalculationResponse legacy = calculateSimilarityUseCase.execute(assignmentId);
            if (legacy != null && legacy.pairs() != null && !legacy.pairs().isEmpty()) {
                return legacy;
            }
        }

        return snippetProgressService.toComparisonResponse(progress);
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
