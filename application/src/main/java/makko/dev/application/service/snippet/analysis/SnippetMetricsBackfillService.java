package makko.dev.application.service.snippet.analysis;

import makko.dev.domain.entity.CodeAdvancedMetrics;
import makko.dev.domain.entity.CodeFeatureMetrics;
import makko.dev.domain.entity.CodeSnippet;
import makko.dev.domain.enums.SnippetStatus;
import makko.dev.domain.repository.CodeAdvancedMetricsRepository;
import makko.dev.domain.repository.CodeFeatureMetricsRepository;
import makko.dev.domain.repository.CodeSnippetRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Backfill/recompute feature & advanced metrics cho du lieu cu.
 *
 * <p>Duoc tach tu SnippetMetricsService de tach trach nhiem cap nhat lai du lieu
 * khoi tinh toan va truy van. Logic, cong thuc, thu tu va transaction giu nguyen.</p>
 */
@Service
public class SnippetMetricsBackfillService {

    private static final String FEATURE_VERSION = "1.1.0-lexical";

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(SnippetMetricsBackfillService.class);

    private final CodeSnippetRepository snippetRepo;
    private final CodeFeatureMetricsRepository metricsRepo;
    private final CodeAdvancedMetricsRepository advancedMetricsRepo;
    private final makko.dev.domain.repository.CodeOriginClassificationRepository originClassificationRepo;
    private final TransactionTemplate transactionTemplate;
    private final FeatureMetricsCalculationService featureMetricsCalculationService;
    private final AdvancedMetricsCalculationService advancedMetricsCalculationService;
    private final SnippetMetricsQueryService queryService;

    private final AtomicBoolean advancedMetricsBackfillStarted = new AtomicBoolean(false);

    public SnippetMetricsBackfillService(CodeSnippetRepository snippetRepo,
                                         CodeFeatureMetricsRepository metricsRepo,
                                         CodeAdvancedMetricsRepository advancedMetricsRepo,
                                         makko.dev.domain.repository.CodeOriginClassificationRepository originClassificationRepo,
                                         TransactionTemplate transactionTemplate,
                                         FeatureMetricsCalculationService featureMetricsCalculationService,
                                         AdvancedMetricsCalculationService advancedMetricsCalculationService,
                                         SnippetMetricsQueryService queryService) {
        this.snippetRepo = snippetRepo;
        this.metricsRepo = metricsRepo;
        this.advancedMetricsRepo = advancedMetricsRepo;
        this.originClassificationRepo = originClassificationRepo;
        this.transactionTemplate = transactionTemplate;
        this.featureMetricsCalculationService = featureMetricsCalculationService;
        this.advancedMetricsCalculationService = advancedMetricsCalculationService;
        this.queryService = queryService;
    }

    public void startAdvancedMetricsBackfillOnce() {
        if (!advancedMetricsBackfillStarted.compareAndSet(false, true)) {
            return;
        }

        CompletableFuture.runAsync(() -> {
            try {
                backfillAdvancedMetricsForProcessedSnippets();
            } catch (Exception e) {
                log.error("\u274c Advanced metrics backfill failed: {}", e.getMessage(), e);
            }
        });
    }

    private void backfillAdvancedMetricsForProcessedSnippets() {
        int updated = 0;
        updated += backfillAdvancedMetricsByStatus(SnippetStatus.processed);
        updated += backfillAdvancedMetricsByStatus(SnippetStatus.failed);

        if (updated > 0) {
            log.info("\u2705 Backfilled metrics for {} snippets.", updated);
        }
    }

    private int backfillAdvancedMetricsByStatus(SnippetStatus status) {
        final int pageSize = 100;
        int pageIndex = 0;
        int updated = 0;

        while (true) {
            List<CodeSnippet> page = null;
            int attempt = 0;
            while (attempt < 3) {
                try {
                    page = queryService.findByStatusInTransaction(status, pageSize, pageIndex * pageSize);
                    break;
                } catch (Exception e) {
                    attempt++;
                    log.warn("Backfill page fetch failed (attempt {}/3): {}", attempt, e.getMessage());
                    if (attempt >= 3) {
                        throw e;
                    }
                    try {
                        Thread.sleep(500L * attempt);
                    } catch (InterruptedException ie) {
                        Thread.currentThread().interrupt();
                        throw new RuntimeException(ie);
                    }
                }
            }
            if (page == null || page.isEmpty()) {
                break;
            }

            for (CodeSnippet snippet : page) {
                if (snippet == null || snippet.getCodeId() == null) {
                    continue;
                }
                if (backfillAdvancedMetricsForSnippet(snippet)) {
                    updated++;
                }
            }

            pageIndex++;
            if (page.size() < pageSize) {
                break;
            }
        }

        return updated;
    }

    private boolean backfillAdvancedMetricsForSnippet(CodeSnippet snippet) {
        try {
            Boolean changed = transactionTemplate.execute(status -> {
                boolean hasAdvancedMetrics = !advancedMetricsRepo
                        .findByCodeSnippetId(snippet.getCodeId())
                        .isEmpty();

                CodeFeatureMetrics featureMetrics = metricsRepo
                        .findByCodeSnippetId(snippet.getCodeId())
                        .orElse(null);

                boolean updated = false;

                if (featureMetrics == null) {
                    if (hasAdvancedMetrics) {
                        return Boolean.FALSE;
                    }
                    featureMetrics = featureMetricsCalculationService.calculateMetrics(
                            snippet.getNormalizedContent(), snippet.getLanguage());
                    featureMetrics.setCodeSnippet(snippet);
                    featureMetrics.setFeatureVersion(FEATURE_VERSION);
                    featureMetrics = metricsRepo.save(featureMetrics);
                    updated = true;
                } else if (featureMetricsCalculationService.needsFunctionNameLength(featureMetrics)) {
                    featureMetrics.setFunctionNameLengthAvg(
                            featureMetricsCalculationService.calculateFunctionNameLengthAvg(snippet.getNormalizedContent()));
                    featureMetrics = metricsRepo.save(featureMetrics);
                    updated = true;
                }

                if (!hasAdvancedMetrics) {
                    advancedMetricsCalculationService.calculateAndSaveAdvancedMetrics(snippet, featureMetrics);
                    updated = true;
                }

                return updated;
            });

            return Boolean.TRUE.equals(changed);
        } catch (Exception e) {
            log.warn("Could not backfill advanced metrics for snippet {}: {}",
                    snippet.getCodeId(), e.getMessage());
            return false;
        }
    }

    public int recomputeFeatureMetrics(String assignmentId) {
        List<CodeSnippet> snippets;
        if (assignmentId == null || assignmentId.isBlank()) {
            snippets = queryService.findByStatusInTransaction(SnippetStatus.processed);
        } else {
            snippets = snippetRepo.findByAssignmentId(assignmentId);
        }
        if (snippets == null || snippets.isEmpty()) {
            return 0;
        }

        int updated = 0;
        for (CodeSnippet snippet : snippets) {
            if (snippet == null || snippet.getCodeId() == null) {
                continue;
            }
            try {
                Boolean ok = transactionTemplate.execute(status -> {
                    String code = snippet.getNormalizedContent() != null
                            ? snippet.getNormalizedContent() : snippet.getRawContent();
                    if (code == null || code.isBlank()) {
                        return Boolean.FALSE;
                    }
                    long start = System.currentTimeMillis();
                    CodeFeatureMetrics fresh = featureMetricsCalculationService.calculateMetrics(code, snippet.getLanguage());
                    fresh.setCodeSnippet(snippet);
                    fresh.setFeatureVersion(FEATURE_VERSION);
                    fresh.setCalculationTimeMs(java.math.BigDecimal.valueOf(System.currentTimeMillis() - start));

                    metricsRepo.findByCodeSnippetId(snippet.getCodeId())
                            .ifPresent(existing -> fresh.setFeatureId(existing.getFeatureId()));
                    metricsRepo.save(fresh);
                    // Metrics da doi -> nhan AI-origin cu khong con dung. Xoa de
                    // backfill phan loai lai bang feature moi (xem javadoc #3).
                    if (originClassificationRepo != null) {
                        originClassificationRepo.deleteByCodeSnippetId(snippet.getCodeId());
                    }
                    return Boolean.TRUE;
                });
                if (Boolean.TRUE.equals(ok)) {
                    updated++;
                }
            } catch (Exception e) {
                log.warn("Recompute feature metrics failed for snippet {}: {}",
                        snippet.getCodeId(), e.getMessage());
            }
        }
        log.info("Recomputed feature metrics for {}/{} snippets{}.",
                updated, snippets.size(),
                assignmentId == null || assignmentId.isBlank() ? "" : " (assignment=" + assignmentId + ")");
        return updated;
    }
}
