package makko.dev.application.service.snippet.analysis;

import makko.dev.domain.entity.CodeFeatureMetrics;
import makko.dev.domain.entity.CodeSnippet;
import makko.dev.domain.entity.CodeSnippetToken;
import makko.dev.application.service.snippet.TokenStopWordService;
import makko.dev.domain.enums.SnippetStatus;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.List;

/**
 * Facade tam thoi cho cac phep tinh metrics cua snippet.
 *
 * <p>Sau Giai doan 1-3, trach nhiem tinh toan da chuyen sang
 * {@link FeatureMetricsCalculationService} va {@link AdvancedMetricsCalculationService},
 * backfill/recompute chuyen sang {@link SnippetMetricsBackfillService},
 * truy van chuyen sang {@link SnippetMetricsQueryService}. Class nay giu lai cac
 * method public de tuong thich voi caller cu va chuyen tiep loi goi.</p>
 */
@Service
public class SnippetMetricsService {

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(SnippetMetricsService.class);

    private final FeatureMetricsCalculationService featureMetricsCalculationService;
    private final AdvancedMetricsCalculationService advancedMetricsCalculationService;
    private final SnippetMetricsQueryService snippetMetricsQueryService;
    private final SnippetMetricsBackfillService snippetMetricsBackfillService;
    private final TokenStopWordService tokenStopWordService;

    public SnippetMetricsService(FeatureMetricsCalculationService featureMetricsCalculationService,
                                 AdvancedMetricsCalculationService advancedMetricsCalculationService,
                                 SnippetMetricsQueryService snippetMetricsQueryService,
                                 SnippetMetricsBackfillService snippetMetricsBackfillService,
                                 TokenStopWordService tokenStopWordService) {
        this.featureMetricsCalculationService = featureMetricsCalculationService;
        this.advancedMetricsCalculationService = advancedMetricsCalculationService;
        this.snippetMetricsQueryService = snippetMetricsQueryService;
        this.snippetMetricsBackfillService = snippetMetricsBackfillService;
        this.tokenStopWordService = tokenStopWordService;
    }

    public CodeFeatureMetrics calculateMetrics(String code, String language) {
        return featureMetricsCalculationService.calculateMetrics(code, language);
    }

    public boolean needsFunctionNameLength(CodeFeatureMetrics featureMetrics) {
        return featureMetricsCalculationService.needsFunctionNameLength(featureMetrics);
    }

    public BigDecimal calculateFunctionNameLengthAvg(String code) {
        return featureMetricsCalculationService.calculateFunctionNameLengthAvg(code);
    }

    public void calculateAndSaveAdvancedMetrics(CodeSnippet snippet, CodeFeatureMetrics featureMetrics) {
        advancedMetricsCalculationService.calculateAndSaveAdvancedMetrics(snippet, featureMetrics);
    }

    public boolean isStopWord(CodeSnippetToken token) {
        return tokenStopWordService.isStopWord(token);
    }

    public List<CodeSnippet> findByStatusInTransaction(SnippetStatus status) {
        return snippetMetricsQueryService.findByStatusInTransaction(status);
    }

    public List<CodeSnippet> findByStatusInTransaction(SnippetStatus status, int limit, int offset) {
        return snippetMetricsQueryService.findByStatusInTransaction(status, limit, offset);
    }

    public void startAdvancedMetricsBackfillOnce() {
        snippetMetricsBackfillService.startAdvancedMetricsBackfillOnce();
    }

    public int recomputeFeatureMetrics(String assignmentId) {
        return snippetMetricsBackfillService.recomputeFeatureMetrics(assignmentId);
    }
}
