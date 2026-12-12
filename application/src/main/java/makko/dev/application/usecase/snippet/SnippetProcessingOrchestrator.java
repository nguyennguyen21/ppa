package makko.dev.application.usecase.snippet;

import jakarta.annotation.PreDestroy;
import makko.dev.application.service.ast.AstProcessingService;
import makko.dev.application.service.detection.CodeSimilarityDetectionService;
import makko.dev.application.service.detection.basefile.BaseFileDetectionService;
import makko.dev.application.service.snippet.SnippetPendingQueryService;
import makko.dev.application.service.snippet.SnippetPostProcessingService;
import makko.dev.application.service.snippet.SnippetProgressService;
import makko.dev.application.service.snippet.SnippetTokenizationService;
import makko.dev.application.service.snippet.SnippetFingerprintService;
import makko.dev.application.service.snippet.SnippetSimilarityAnalysisService;
import makko.dev.application.service.snippet.SnippetClassificationService;
import makko.dev.application.service.snippet.TokenStopWordService;
import makko.dev.application.service.snippet.analysis.SnippetMetricsService;
import makko.dev.application.service.snippet.analysis.SnippetMetricsQueryService;
import makko.dev.application.service.snippet.analysis.SnippetMetricsBackfillService;
import makko.dev.application.service.snippet.analysis.FeatureMetricsCalculationService;
import makko.dev.application.service.snippet.analysis.AdvancedMetricsCalculationService;
import makko.dev.application.usecase.detection.DetectTokenClonesUseCase;
import makko.dev.domain.entity.CodeFeatureMetrics;
import makko.dev.domain.entity.CodeSnippet;
import makko.dev.domain.enums.SnippetStatus;
import makko.dev.domain.repository.CodeAdvancedMetricsRepository;
import makko.dev.domain.repository.CodeFeatureMetricsRepository;
import makko.dev.domain.repository.CodeSnippetRepository;
import makko.dev.domain.repository.KgramIndexRepository;
import makko.dev.domain.repository.NgramDataRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.Executors;

/**
 * Use case xá»­ lÃ½ cÃ¡c Ä‘oáº¡n mÃ£ nguá»“n Ä‘ang á»Ÿ tráº¡ng thÃ¡i {@code pending}.
 *
 * <p>Luá»“ng xá»­ lÃ½ chÃ­nh cá»§a má»™t snippet:</p>
 * <ol>
 *     <li>Nháº­n diá»‡n thuáº­t toÃ¡n (AI) náº¿u chÆ°a cÃ³.</li>
 *     <li>TÃ­nh cÃ¡c Ä‘áº·c trÆ°ng thá»‘ng kÃª ({@link CodeFeatureMetrics}).</li>
 *     <li>Sinh vÃ  lÆ°u Winnowing fingerprint (KgramIndex / NgramData / FingerprintIndex).</li>
 *     <li>PhÃ¢n tÃ­ch vÃ  lÆ°u AST.</li>
 *     <li>Token hÃ³a vÃ  lÆ°u token phiÃªn báº£n má»›i nháº¥t.</li>
 *     <li>Cháº¡y phÃ¡t hiá»‡n Ä‘áº¡o vÄƒn chi tiáº¿t vÃ  so sÃ¡nh vá»›i cÃ¡c snippet cÃ¹ng assignment.</li>
 * </ol>
 *
 * <p><b>Tá»‘i Æ°u:</b> má»—i snippet Ä‘Æ°á»£c xá»­ lÃ½ trong má»™t transaction riÃªng; cÃ¡c táº­p keyword/stop-word
 * Ä‘Æ°á»£c khá»Ÿi táº¡o má»™t láº§n; cÃ¡c truy váº¥n theo assignment Ä‘Æ°á»£c thu háº¹p thay vÃ¬ táº£i toÃ n bá»™ snippet
 * Ä‘Ã£ xá»­ lÃ½; viá»‡c táº¡o JSON vÃ  Ä‘áº¿m kÃ½ tá»± Ä‘Æ°á»£c thá»±c hiá»‡n trá»±c tiáº¿p trÃªn {@link StringBuilder}/vÃ²ng láº·p
 * Ä‘á»ƒ giáº£m cáº¥p phÃ¡t bá»™ nhá»›.</p>
 */
@Service
public class SnippetProcessingOrchestrator {

    private static final Logger log = LoggerFactory.getLogger(SnippetProcessingOrchestrator.class);

    // =====================================================================
    // Háº°NG Sá» Cáº¤U HÃŒNH
    // =====================================================================

    private static final String FEATURE_VERSION = "1.1.0-lexical";

    // =====================================================================
    // DEPENDENCIES
    // =====================================================================

    private final CodeSnippetRepository snippetRepo;
    private final CodeFeatureMetricsRepository metricsRepo;
    private final CodeAdvancedMetricsRepository advancedMetricsRepo;
    private final KgramIndexRepository kgramIndexRepo;
    private final NgramDataRepository ngramDataRepository;
    private final AstProcessingService astProcessingService;
    private final DetectTokenClonesUseCase detectTokenClonesUseCase;
    private final BaseFileDetectionService baseFileDetectionService;
    private final TransactionTemplate transactionTemplate;
    private final CodeSimilarityDetectionService codeSimilarityDetectionService;
    private final SnippetPendingQueryService snippetPendingQueryService;
    private final SnippetProgressService snippetProgressService;
    private final SnippetTokenizationService snippetTokenizationService;
    private final SnippetFingerprintService snippetFingerprintService;
    private final SnippetSimilarityAnalysisService snippetSimilarityAnalysisService;
    private final SnippetClassificationService snippetClassificationService;
    private final SnippetMetricsService snippetMetricsService;

    private final ProcessSingleSnippetUseCase processSingleSnippetUseCase;
    private final SnippetPostProcessingService snippetPostProcessingService;

    @Autowired
    public SnippetProcessingOrchestrator(CodeSnippetRepository snippetRepo,
                                     CodeFeatureMetricsRepository metricsRepo,
                                     CodeAdvancedMetricsRepository advancedMetricsRepo,
                                     KgramIndexRepository kgramIndexRepo,
                                     NgramDataRepository ngramDataRepository,
                                     AstProcessingService astProcessingService,
                                     DetectTokenClonesUseCase detectTokenClonesUseCase,
                                     BaseFileDetectionService baseFileDetectionService,
                                     TransactionTemplate transactionTemplate,
                                     CodeSimilarityDetectionService codeSimilarityDetectionService,
                                     SnippetPendingQueryService snippetPendingQueryService,
                                     SnippetProgressService snippetProgressService,
                                     SnippetClassificationService snippetClassificationService,
                                     SnippetMetricsService snippetMetricsService,
                                     SnippetTokenizationService snippetTokenizationService,
                                     SnippetFingerprintService snippetFingerprintService,
                                      SnippetSimilarityAnalysisService snippetSimilarityAnalysisService,
                                      ProcessSingleSnippetUseCase processSingleSnippetUseCase,
                                      SnippetPostProcessingService snippetPostProcessingService) {
        this.snippetRepo = snippetRepo;
        this.metricsRepo = metricsRepo;
        this.advancedMetricsRepo = advancedMetricsRepo;
        this.kgramIndexRepo = kgramIndexRepo;
        this.ngramDataRepository = ngramDataRepository;
        this.astProcessingService = astProcessingService;
        this.detectTokenClonesUseCase = detectTokenClonesUseCase;
        this.baseFileDetectionService = baseFileDetectionService;
        this.transactionTemplate = transactionTemplate;
        this.codeSimilarityDetectionService = codeSimilarityDetectionService;
        this.snippetPendingQueryService = snippetPendingQueryService;
        this.snippetProgressService = snippetProgressService;
        this.snippetMetricsService = snippetMetricsService;
        this.snippetTokenizationService = snippetTokenizationService;
        this.snippetFingerprintService = snippetFingerprintService;
        this.snippetSimilarityAnalysisService = snippetSimilarityAnalysisService;
        this.snippetClassificationService = snippetClassificationService;
        this.processSingleSnippetUseCase = processSingleSnippetUseCase;
        this.snippetPostProcessingService = snippetPostProcessingService;
    }

    /**
     * Constructor chi dung cho test doc lap: calculateMetrics khong phu thuoc Spring deps.
     */
    SnippetProcessingOrchestrator() {
        this.snippetRepo = null;
        this.metricsRepo = null;
        this.advancedMetricsRepo = null;
        this.kgramIndexRepo = null;
        this.ngramDataRepository = null;
        this.astProcessingService = null;
        this.detectTokenClonesUseCase = null;
        this.baseFileDetectionService = null;
        this.transactionTemplate = null;
        this.codeSimilarityDetectionService = null;
        this.snippetPendingQueryService = null;
        this.snippetProgressService = null;
        this.snippetMetricsService = new SnippetMetricsService(
            new FeatureMetricsCalculationService(),
            new AdvancedMetricsCalculationService(null),
            new SnippetMetricsQueryService(null, null),
            new SnippetMetricsBackfillService(null, null, null, null, null,
                    new FeatureMetricsCalculationService(),
                    new AdvancedMetricsCalculationService(null),
                    new SnippetMetricsQueryService(null, null)),
            new TokenStopWordService());
        this.snippetTokenizationService = new SnippetTokenizationService(null, null, new TokenStopWordService());
        this.snippetFingerprintService = new SnippetFingerprintService(null, null, null, null, null);
        this.snippetSimilarityAnalysisService = new SnippetSimilarityAnalysisService(null, null, null);
        this.snippetClassificationService = new SnippetClassificationService(null, null, null, null, null);
        this.processSingleSnippetUseCase = null;
        this.snippetPostProcessingService = null;
    }

    public CodeFeatureMetrics calculateMetrics(String code, String language) {
        return snippetMetricsService.calculateMetrics(code, language);
    }

    /** Dung executor hau xu ly khi ung dung tat de khong giu JVM song. */

    // =====================================================================
    // ENTRY POINT
    // =====================================================================

    /**
     * QuÃ©t vÃ  xá»­ lÃ½ toÃ n bá»™ snippet Ä‘ang chá».
     *
     * <p>KhÃ´ng Ä‘áº·t {@code @Transactional} á»Ÿ Ä‘Ã¢y Ä‘á»ƒ trÃ¡nh rollback toÃ n bá»™ lÃ´ khi má»™t snippet lá»—i.
     * Má»—i snippet Ä‘Æ°á»£c bá»c trong {@link TransactionTemplate#execute} riÃªng.</p>
     */
    public void processPendingSnippets() {
        // Bá»• sung advanced metrics cho cÃ¡c snippet Ä‘Ã£ xá»­ lÃ½ trÆ°á»›c Ä‘Ã¢y nhÆ°ng chÆ°a cÃ³ dá»¯ liá»‡u.
        snippetMetricsService.startAdvancedMetricsBackfillOnce();

        List<CodeSnippet> pendingSnippets = snippetPendingQueryService.nextPendingBatch();
        if (pendingSnippets.isEmpty()) {
            return;
        }

        log.info("Processing {} pending snippets...", pendingSnippets.size());

        Set<String> processedAssignmentIds = new LinkedHashSet<>();
        Set<String> progressAssignmentIds = new LinkedHashSet<>();

        for (CodeSnippet snippet : pendingSnippets) {
            String assignmentId = snippet.getAssignmentId();
            try {
                Boolean success = transactionTemplate.execute(status -> processSingleSnippetUseCase.processSingleSnippet(snippet));
                if (Boolean.TRUE.equals(success) && assignmentId != null) {
                    processedAssignmentIds.add(assignmentId);
                }
            } catch (Exception e) {
                log.error("âŒ Transaction failed for snippet ID: {}. Error: {}",
                        snippet.getCodeId(), e.getMessage(), e);
                markSnippetAsFailed(snippet, e);
            } finally {
                // Moi snippet xu ly xong (thanh cong hay loi) deu day tien trinh moi
                // nhat cho client -> ket qua hien ra ngay, khong phai tai lai trang.
                if (assignmentId != null) {
                    progressAssignmentIds.add(assignmentId);
                    snippetProgressService.publishProgress(assignmentId, false);
                }
                // Nha lease du snippet thanh cong hay loi; snippet loi se duoc
                // nhat lai o vong sau, snippet thanh cong da co status processed.
                if (snippetPendingQueryService != null) {
                    snippetPendingQueryService.release(snippet.getCodeId());
                }
            }
        }

        // Chi chay cac buoc "toan assignment" (token clone, TF-IDF) khi assignment
        // da het snippet pending. Neu chay som, moi chu ky scheduler lai kich hoat
        // lai mot lan O(n^2) tren cung assignment -> rat ton CPU va lam cham cac
        // assignment khac.
        Set<String> completedAssignmentIds = new LinkedHashSet<>();
        for (String assignmentId : processedAssignmentIds) {
            // Cache 2s co the con bao "pending" sau khi snippet cuoi vua xong;
            // xoa cache de quyet dinh chay hau xu ly dua tren DB moi nhat.
            if (snippetPendingQueryService != null) {
                snippetPendingQueryService.invalidatePendingCache(assignmentId);
                if (!snippetPendingQueryService.hasPendingSnippets(assignmentId)) {
                    completedAssignmentIds.add(assignmentId);
                }
            }
        }

        snippetPostProcessingService.runTokenCloneDetection(completedAssignmentIds);

        // Anh chup cuoi cung: chi bao done khi khong con snippet nao dang cho VA
        // cac buoc hau xu ly (nhan dien thuat toan, phan loai AI) da xong.
        for (String assignmentId : progressAssignmentIds) {
            requestDone(assignmentId);
        }

        // TF-IDF vector khong nam tren duong hien thi ket qua: tinh lai mot lan
        // cho ca assignment o luong nen de khong chan ket qua tuong dong.
        for (String assignmentId : completedAssignmentIds) {
            snippetPostProcessingService.refreshTfidfVectorsAsync(assignmentId);
        }
    }


    /**
     * Bao rang phan xu ly chinh (tinh tuong dong) cua assignment da xong.
     *
     * <p>Truoc day su kien {@code done} phai doi ca cac buoc hau xu ly (nhan
     * dien thuat toan bang LLM, phan loai AI). Moi buoc LLM mat 10-40 giay, va
     * khi Ollama khong chay thi con bi retry nhieu lan, nen {@code done} co the
     * tre bi hang chuc phut. Ket qua tuong dong da duoc day truoc do, con ten
     * thuat toan thi client se nhan qua polling dinh ky — nen khong can cho.</p>
     */
    private void requestDone(String assignmentId) {
        if (assignmentId == null || assignmentId.isBlank()) {
            return;
        }
        // snapshot() chi tra done = true khi khong con snippet pending.
        snippetProgressService.publishProgress(assignmentId, true);
    }




    /**
     * ÄÃ¡nh dáº¥u snippet tháº¥t báº¡i trong má»™t transaction má»›i.
     *
     * <p>Transaction cÅ© cÃ³ thá»ƒ Ä‘Ã£ bá»‹ Ä‘Ã¡nh dáº¥u rollback-only, nÃªn pháº£i má»Ÿ transaction má»›i
     * Ä‘á»ƒ tráº¡ng thÃ¡i {@code failed} thá»±c sá»± Ä‘Æ°á»£c ghi xuá»‘ng DB vÃ  scheduler khÃ´ng nháº·t láº¡i vÃ´ háº¡n.</p>
     */
    private void markSnippetAsFailed(CodeSnippet snippet, Exception cause) {
        try {
            transactionTemplate.execute(status -> {
                // Doc lai trang thai truoc khi ghi failed: mot lan xu ly khac co
                // the da thanh cong (status processed) trong khi transaction nay
                // rollback. Neu ghi de se bien mot snippet da xu ly thanh failed.
                CodeSnippet fresh = snippetRepo.findById(snippet.getCodeId()).orElse(snippet);
                if (fresh.getStatus() == SnippetStatus.processed
                        || fresh.getStatus() == SnippetStatus.skipped) {
                    log.warn("Skip marking snippet {} as failed: status is already {}",
                            snippet.getCodeId(), fresh.getStatus());
                    return null;
                }
                fresh.setStatus(SnippetStatus.failed);
                fresh.setProcessingNotes("Transaction Error: " + cause.getMessage());
                snippetRepo.save(fresh);
                return null;
            });
        } catch (Exception ex) {
            log.error("Failed to update snippet status in new transaction: {}", ex.getMessage());
        }
    }

    /**
     * Chay phat hien token clone cho cac assignment vua co snippet duoc xu ly
     * thanh cong.
     *
     * <p>Day la buoc O(n^2) rat nang (50 snippet ~ 1225 cap, 100 snippet ~ 4950
     * cap). Truoc day no chay dong bo ngay tren scheduler nen sau khi xu ly
     * similarity xong, scheduler bi "dung" hang phut va assignment moi upload
     * phai cho rat lau. Gio no chay tren mot luong nen rieng.</p>
     */

    // =====================================================================
    // Xá»¬ LÃ Má»˜T SNIPPET
    // =====================================================================

    /**
     * Xá»­ lÃ½ toÃ n bá»™ pipeline cho má»™t snippet trong transaction hiá»‡n táº¡i.
     *
     * <p>KhÃ´ng báº¯t exception á»Ÿ Ä‘Ã¢y: náº¿u má»™t bÆ°á»›c lá»—i, exception sáº½ bubble-up Ä‘á»ƒ
     * {@link TransactionTemplate} rollback sáº¡ch sáº½, trÃ¡nh {@code UnexpectedRollbackException}.</p>
     */

    /**
     * Dang ky cac buoc hau xu ly chay SAU khi transaction xu ly snippet commit.
     *
     * <p>Chi giu lai du lieu bat bien (id, noi dung, ngon ngu) thay vi truyen
     * entity sang thread khac, vi entity da bi detach sau khi transaction dong.</p>
     */

    /**
     * Tinh lai TF-IDF vector cho ca assignment o luong nen (chi de day du du
     * lieu, khong dung cho hien thi ket qua tuong dong).
     */

    /**
     * Tinh feature metrics cho mot doan code bat ky (dung cho du doan on-the-fly
     * khi nguoi dung dan code truc tiep, khong qua upload).
     */
    public CodeFeatureMetrics extractFeatureMetrics(String code, String language) {
        return calculateMetrics(code, language);
    }



}
