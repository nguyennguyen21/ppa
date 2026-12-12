package makko.dev.application.service.snippet;

import makko.dev.domain.entity.CodeFeatureMetrics;
import makko.dev.domain.entity.CodeSnippet;
import makko.dev.domain.enums.MethodType;
import makko.dev.domain.enums.SnippetStatus;
import makko.dev.domain.repository.CodeFeatureMetricsRepository;
import makko.dev.domain.repository.CodeSnippetRepository;
import makko.dev.application.service.similarity.SimilarityCalculationService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class SnippetSimilarityAnalysisService {
    private static final Logger log = LoggerFactory.getLogger(SnippetSimilarityAnalysisService.class);
    private static final long ASSIGNMENT_CACHE_TTL_MS = 2000L;

    /**
     * Nguong coi la "co dau hieu sao chep" khi luu {@code thresholdPassed}.
     *
     * <p>Dung chung key cau hinh voi {@link makko.dev.application.usecase.similarity.CalculateSimilarityUseCase}
     * va {@link SnippetProgressService} de co cung mot ket luan: truoc day noi
     * nay hard-code 0.70 trong khi cac noi khac dung 0.60, nen cung mot cap
     * snippet co the bi danh dau khong vuot nguong trong DB nhung van duoc dem
     * la sao chep tren UI.</p>
     */
    @org.springframework.beans.factory.annotation.Value("${similarity.plagiarism-threshold:0.60}")
    private java.math.BigDecimal similarityThreshold = new java.math.BigDecimal("0.60");
    private final java.util.concurrent.ConcurrentHashMap<String, CachedAssignmentSnippets> assignmentCache = new java.util.concurrent.ConcurrentHashMap<>();
    private record CachedAssignmentSnippets(java.util.List<CodeSnippet> value, long expiresAt) {}


    private final CodeSnippetRepository snippetRepo;
    private final CodeFeatureMetricsRepository metricsRepo;
    private final SimilarityCalculationService similarityCalculationService;

    public SnippetSimilarityAnalysisService(CodeSnippetRepository snippetRepo,
                                           CodeFeatureMetricsRepository metricsRepo,
                                           SimilarityCalculationService similarityCalculationService) {
        this.snippetRepo = snippetRepo;
        this.metricsRepo = metricsRepo;
        this.similarityCalculationService = similarityCalculationService;
    }

    public void runPostProcessingAnalysis(CodeSnippet snippet, CodeFeatureMetrics metrics) {
        String assignmentId = snippet.getAssignmentId();
        if (assignmentId == null) {
            log.debug("Snippet {} has no assignmentId, skipping similarity comparison.", snippet.getCodeId());
            return;
        }
        List<CodeSnippet> assignmentSnippets = cachedFindByAssignmentId(assignmentId);
        compareWithOtherSnippetsInAssignment(snippet, metrics, assignmentSnippets);
    }
    public void compareWithOtherSnippetsInAssignment(CodeSnippet currentSnippet,
                                                      CodeFeatureMetrics currentMetrics,
                                                      List<CodeSnippet> assignmentSnippets) {
        if (currentSnippet == null || currentSnippet.getAssignmentId() == null) {
            return;
        }
        if (assignmentSnippets == null || assignmentSnippets.isEmpty()) {
            return;
        }

        // 1) Loc snippet hop le
        List<CodeSnippet> candidates = new ArrayList<>();
        for (CodeSnippet otherSnippet : assignmentSnippets) {
            if (otherSnippet == null) continue;
            if (Objects.equals(otherSnippet.getCodeId(), currentSnippet.getCodeId())) continue;
            if (!Objects.equals(currentSnippet.getAssignmentId(), otherSnippet.getAssignmentId())) continue;
            if (otherSnippet.getStatus() != SnippetStatus.processed) continue;
            candidates.add(otherSnippet);
        }
        if (candidates.isEmpty()) return;

        // 2) Gioi han top-K de tranh O(n^2) qua lon
        int maxCompare = 20;
        if (candidates.size() > maxCompare) {
            candidates = new ArrayList<>(candidates.subList(candidates.size() - maxCompare, candidates.size()));
        }

        // 3) Batch fetch metrics (1 query thay vi N query)
        List<Integer> ids = new ArrayList<>();
        for (CodeSnippet s : candidates) ids.add(s.getCodeId());
        Map<Integer, CodeFeatureMetrics> metricsMap = new HashMap<>();
        try {
            for (CodeFeatureMetrics m : metricsRepo.findAllByCodeSnippetIdIn(ids)) {
                if (m != null && m.getCodeSnippet() != null && m.getCodeSnippet().getCodeId() != null) {
                    metricsMap.put(m.getCodeSnippet().getCodeId(), m);
                }
            }
        } catch (Exception ignored) {
            // fallback ben duoi
        }
        for (CodeSnippet s : candidates) {
            if (!metricsMap.containsKey(s.getCodeId())) {
                CodeFeatureMetrics mm = getMetricsForSnippet(s.getCodeId());
                if (mm != null) metricsMap.put(s.getCodeId(), mm);
            }
        }

        // 4) So sanh (fingerprint cache giam query lap lai).
        // NOTE: phai chay TUAN TU (khong parallelStream) vi Spring transaction la
        // thread-bound: cac worker thread cua common pool khong co session Hibernate
        // -> "Could not initialize proxy ... no session" va khong luu duoc cap
        // tuong dong. Lock per-cap van duoc giu trong calculateAndSave.
        candidates.forEach(otherSnippet -> {
            try {
                CodeFeatureMetrics otherMetrics = metricsMap.get(otherSnippet.getCodeId());
                if (otherMetrics == null) {
                    log.warn("Metrics not found for snippet {}, skipping comparison.", otherSnippet.getCodeId());
                    return;
                }

                similarityCalculationService.calculateAndSave(
                        currentSnippet, currentMetrics,
                        otherSnippet, otherMetrics,
                        MethodType.COMPOSITE,
                        similarityThreshold
                );
            } catch (Exception e) {
                log.error("Error comparing snippet {} with {}: {}",
                        currentSnippet.getCodeId(), otherSnippet.getCodeId(), e.getMessage(), e);
            }
        });
    }
    public List<CodeSnippet> cachedFindByAssignmentId(String assignmentId) {
        if (assignmentId == null || assignmentId.isBlank()) {
            return snippetRepo.findByAssignmentId(assignmentId);
        }
        CachedAssignmentSnippets cached = assignmentCache.get(assignmentId);
        if (cached != null && cached.expiresAt() > System.currentTimeMillis()) {
            return cached.value();
        }
        List<CodeSnippet> loaded = snippetRepo.findByAssignmentId(assignmentId);
        assignmentCache.put(assignmentId, new CachedAssignmentSnippets(loaded, System.currentTimeMillis() + ASSIGNMENT_CACHE_TTL_MS));
        return loaded;
    }
    public CodeFeatureMetrics getMetricsForSnippet(Integer codeId) {
        if (codeId == null) {
            return null;
        }

        try {
            return metricsRepo.findByCodeSnippetId(codeId).orElse(null);
        } catch (Exception e) {
            log.warn("Failed to get metrics for snippet {}: {}", codeId, e.getMessage());
            return null;
        }
    }
}
