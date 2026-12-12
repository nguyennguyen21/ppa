package makko.dev.application.usecase.snippet;

import makko.dev.application.service.ast.AstProcessingService;
import makko.dev.application.service.detection.basefile.BaseFileDetectionService;
import makko.dev.application.service.snippet.SnippetFingerprintService;
import makko.dev.application.service.snippet.SnippetPostProcessingService;
import makko.dev.application.service.snippet.SnippetSimilarityAnalysisService;
import makko.dev.application.service.snippet.SnippetTokenizationService;
import makko.dev.application.service.snippet.SnippetClassificationService;
import makko.dev.application.service.snippet.analysis.SnippetMetricsService;
import makko.dev.domain.entity.CodeFeatureMetrics;
import makko.dev.domain.entity.CodeSnippet;
import makko.dev.domain.enums.SnippetStatus;
import makko.dev.domain.repository.CodeAdvancedMetricsRepository;
import makko.dev.domain.repository.CodeFeatureMetricsRepository;
import makko.dev.domain.repository.CodeSnippetRepository;
import makko.dev.domain.repository.KgramIndexRepository;
import makko.dev.domain.repository.NgramDataRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronizationManager;

@Service
public class ProcessSingleSnippetUseCase {

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(ProcessSingleSnippetUseCase.class);

    private static final String FEATURE_VERSION = "1.1.0-lexical";

    private final CodeSnippetRepository snippetRepo;
    private final CodeFeatureMetricsRepository metricsRepo;
    private final CodeAdvancedMetricsRepository advancedMetricsRepo;
    private final KgramIndexRepository kgramIndexRepo;
    private final NgramDataRepository ngramDataRepository;
    private final makko.dev.domain.repository.CodeOriginClassificationRepository originClassificationRepo;
    private final BaseFileDetectionService baseFileDetectionService;
    private final AstProcessingService astProcessingService;
    private final SnippetMetricsService snippetMetricsService;
    private final SnippetTokenizationService snippetTokenizationService;
    private final SnippetFingerprintService snippetFingerprintService;
    private final SnippetSimilarityAnalysisService snippetSimilarityAnalysisService;
    private final SnippetClassificationService snippetClassificationService;
    private final SnippetPostProcessingService snippetPostProcessingService;

    public ProcessSingleSnippetUseCase(CodeSnippetRepository snippetRepo,
                                      CodeFeatureMetricsRepository metricsRepo,
                                      CodeAdvancedMetricsRepository advancedMetricsRepo,
                                      KgramIndexRepository kgramIndexRepo,
                                      NgramDataRepository ngramDataRepository,
                                      makko.dev.domain.repository.CodeOriginClassificationRepository originClassificationRepo,
                                      BaseFileDetectionService baseFileDetectionService,
                                      AstProcessingService astProcessingService,
                                      SnippetMetricsService snippetMetricsService,
                                      SnippetTokenizationService snippetTokenizationService,
                                      SnippetFingerprintService snippetFingerprintService,
                                      SnippetSimilarityAnalysisService snippetSimilarityAnalysisService,
                                      SnippetClassificationService snippetClassificationService,
                                      SnippetPostProcessingService snippetPostProcessingService) {
        this.snippetRepo = snippetRepo;
        this.metricsRepo = metricsRepo;
        this.advancedMetricsRepo = advancedMetricsRepo;
        this.kgramIndexRepo = kgramIndexRepo;
        this.ngramDataRepository = ngramDataRepository;
        this.originClassificationRepo = originClassificationRepo;
        this.baseFileDetectionService = baseFileDetectionService;
        this.astProcessingService = astProcessingService;
        this.snippetMetricsService = snippetMetricsService;
        this.snippetTokenizationService = snippetTokenizationService;
        this.snippetFingerprintService = snippetFingerprintService;
        this.snippetSimilarityAnalysisService = snippetSimilarityAnalysisService;
        this.snippetClassificationService = snippetClassificationService;
        this.snippetPostProcessingService = snippetPostProcessingService;
    }

    /**
     * Xu ly toan bo pipeline cho mot snippet trong transaction hien tai.
     *
     * <p>Khong bat exception o day: neu mot buoc loi, exception se bubble-up de
     * TransactionTemplate rollback sach se, tranh UnexpectedRollbackException.</p>
     */
    public boolean processSingleSnippet(CodeSnippet snippet) {
        log.info("Processing snippet ID: {} | File: {}", snippet.getCodeId(), snippet.getFileName());

        // Nhan dien thuat toan bang LLM rat cham (10-40s). Chi ghi nhan nhu cau
        // va de luong nen xu ly sau khi transaction commit, de ket qua tuong
        // dong cua snippet hien ra trong ~1 giay.
        boolean needsAlgorithmDetection = snippetClassificationService.needsAlgorithmDetection(snippet);

        long startTime = System.currentTimeMillis();

        // [FIX REPROCESS] Neu snippet tung duoc xu ly (dang 'failed' hoac bi requeue lai)
        // thi data derived cua lan xu ly truoc con sot lai. Khong don dep se vi pham
        // UNIQUE uq_feature_snippet khi insert moi => transaction bi rollback-only
        // va AST khong duoc luu. Don dep TRUOC KHI tinh lai, giu nguyen logic tinh toan.
        boolean isReprocess = snippet.getCodeId() != null
                && metricsRepo.findByCodeSnippetId(snippet.getCodeId()).isPresent();
        if (isReprocess) {
            Integer codeId = snippet.getCodeId();
            log.info("\u267b Reprocess snippet ID {}: purging stale derived data (metrics, advanced_metrics, kgram_index, ngram_data).", codeId);
            advancedMetricsRepo.deleteByCodeSnippetId(codeId);
            metricsRepo.deleteByCodeSnippetId(codeId);
            kgramIndexRepo.deleteByCodeSnippetId(codeId);
            ngramDataRepository.deleteByCodeSnippetId(codeId);
            // Nhan AI-origin cu duoc tinh tu metrics cu; neu giu lai thi API se
            // phuc vu nhan sai mai mai (backfill chi tim snippet CHUA co ban ghi).
            // Xoa de lan phan loai sau tinh lai tu metrics moi.
            originClassificationRepo.deleteByCodeSnippetId(codeId);
        }

        CodeFeatureMetrics metrics = snippetMetricsService.calculateMetrics(snippet.getNormalizedContent(), snippet.getLanguage());
        metrics.setCodeSnippet(snippet);
        metrics.setCalculationTimeMs(new java.math.BigDecimal(System.currentTimeMillis() - startTime));
        metrics.setFeatureVersion(FEATURE_VERSION);
        metricsRepo.save(metrics);

        // Tinh va luu cac chi so nang cao (bang code_advanced_metrics).
        snippetMetricsService.calculateAndSaveAdvancedMetrics(snippet, metrics);

        snippetFingerprintService.generateAndSaveFingerprints(snippet, baseFileDetectionService.isBaseFile(snippet));
        astProcessingService.processAndSaveAst(snippet);
        snippetTokenizationService.updateTokensForSnippet(snippet);

        snippet.setStatus(SnippetStatus.processed);
        snippet.setProcessingNotes("Processed. Algo: " + snippet.getAlgorithmName());
        snippetRepo.save(snippet);

        snippetSimilarityAnalysisService.runPostProcessingAnalysis(snippet, metrics);

        // Phan loai human/AI + nhan dien thuat toan chay sau khi transaction
        // hien tai commit, tren luong nen. Loi o cac buoc nay khong the rollback
        // viec xu ly snippet, va khong chan ket qua tuong dong.
        Integer codeId = snippet.getCodeId();
        String assignmentId = snippet.getAssignmentId();
        String content = snippet.getNormalizedContent();
        String language = snippet.getLanguage();
        String fileName = snippet.getFileName();
        snippetPostProcessingService.schedulePostProcessing(codeId, assignmentId, content, language, fileName,
                snippetClassificationService.needsAlgorithmDetection(snippet));

        log.info("Done snippet ID: {} | Algo: {}", snippet.getCodeId(), snippet.getAlgorithmName());
        return true;
    }
}
