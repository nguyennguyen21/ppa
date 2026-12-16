package makko.dev.application.service.classification;

import makko.dev.application.service.snippet.analysis.FeatureEngineeringService;
import makko.dev.application.service.ml.feature.MlFeatureVectorBuilder;
import makko.dev.application.service.ml.model.WekaClassificationService;
import makko.dev.application.service.ml.model.WekaClassificationService.Prediction;
import makko.dev.domain.entity.CodeFeatureMetrics;
import makko.dev.domain.entity.CodeOriginClassification;
import makko.dev.domain.entity.CodeSnippet;
import makko.dev.domain.enums.SnippetStatus;
import makko.dev.domain.repository.CodeFeatureMetricsRepository;
import makko.dev.domain.repository.CodeOriginClassificationRepository;
import makko.dev.domain.repository.CodeSnippetRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * Cau noi giua feature metrics va model Weka: du doan online, upsert ket qua
 * vao {@code code_origin_classification}, va backfill cho du lieu cu.
 *
 * <p>Nguyen tac:</p>
 * <ul>
 *   <li>Model chua train -> tra {@code unknown}, <b>khong</b> ghi ban ghi rac.</li>
 *   <li>{@code confidence_score} luu <b>P(AI)</b>, khong luu {@code max(prob)}
 *       nhu ban cu. Nho vay nguong 0.5 va khoang khong chac chan [0.4, 0.6]
 *       moi co y nghia.</li>
 *   <li>Xoa ban ghi cu cua snippet truoc khi ghi ban moi de khong sinh trung
 *       lap (DB hien tai chua co unique constraint vi du lieu lich su).</li>
 *   <li>Ghi trong transaction {@code REQUIRES_NEW}: loi phan loai khong the
 *       rollback transaction xu ly snippet.</li>
 * </ul>
 */
@Service
public class AiOriginClassificationService {

    private static final Logger log = LoggerFactory.getLogger(AiOriginClassificationService.class);

    public static final String MODEL_NAME = "Weka-RandomForest";

    private final WekaClassificationService mlService;
    private final FeatureEngineeringService featureEngineeringService;
    private final CodeOriginClassificationRepository originRepo;
    private final CodeFeatureMetricsRepository metricsRepo;
    private final CodeSnippetRepository snippetRepo;
    private final TransactionTemplate requiresNewTx;
    private final boolean backfillEnabled;
    private final int backfillBatchSize;

    /**
     * Optional de khong pha constructor cua test/standalone. Spring inject setter
     * nay khi bean co trong context.
     */
    private makko.dev.application.service.ast.AstTreeService astTreeService;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    public void setAstTreeService(makko.dev.application.service.ast.AstTreeService astTreeService) {
        this.astTreeService = astTreeService;
    }

    /**
     * Chong chay chong lan cho backfill dinh ky va endpoint thu cong.
     */
    private final java.util.concurrent.atomic.AtomicBoolean backfillRunning =
            new java.util.concurrent.atomic.AtomicBoolean(false);

    public AiOriginClassificationService(WekaClassificationService mlService,
                                         FeatureEngineeringService featureEngineeringService,
                                         CodeOriginClassificationRepository originRepo,
                                         CodeFeatureMetricsRepository metricsRepo,
                                         CodeSnippetRepository snippetRepo,
                                         PlatformTransactionManager transactionManager,
                                         @Value("${ppa.ml.backfill-enabled:true}") boolean backfillEnabled,
                                         @Value("${ppa.ml.backfill-batch-size:100}") int backfillBatchSize) {
        this.mlService = mlService;
        this.featureEngineeringService = featureEngineeringService;
        this.originRepo = originRepo;
        this.metricsRepo = metricsRepo;
        this.snippetRepo = snippetRepo;
        this.requiresNewTx = new TransactionTemplate(transactionManager);
        this.requiresNewTx.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        this.backfillEnabled = backfillEnabled;
        this.backfillBatchSize = Math.max(1, Math.min(backfillBatchSize, 1000));
    }

    /** Ket qua du doan muc snippet, khong phu thuoc entity/DB. */
    public record ClassificationResult(
            String label,
            double aiProbability,
            double humanProbability,
            String modelVersion,
            double inferenceTimeMs,
            boolean uncertain,
            boolean unknown
    ) {
        public static ClassificationResult unknownResult(String modelVersion) {
            return new ClassificationResult("unknown", 0.0, 0.0, modelVersion, 0.0, false, true);
        }
    }

    // =====================================================================
    // DU DOAN
    // =====================================================================

    /** Du doan tu feature metrics (khong ghi DB). */
    public ClassificationResult predict(CodeFeatureMetrics metrics) {
        Integer codeId = metrics != null && metrics.getCodeSnippet() != null
                ? metrics.getCodeSnippet().getCodeId()
                : null;
        return predict(metrics, codeId);
    }

    /**
     * Du doan voi codeId tuong minh de doc them 15 feature AST cua snippet.
     *
     * <p>Model cu (chi 78 ten) van chay dung: {@code predictFull} chon feature
     * theo TEN, nen cac chieu AST khong co trong model bi bo qua.</p>
     */
    public ClassificationResult predict(CodeFeatureMetrics metrics, Integer codeId) {
        String version = mlService.getModelVersion();
        if (!mlService.isTrained()) {
            return ClassificationResult.unknownResult(version);
        }
        if (metrics == null) {
            return ClassificationResult.unknownResult(version);
        }
        if (CodeEvidenceGate.isEnabled()) {
            CodeSnippet snippet = metrics.getCodeSnippet();
            String raw = snippet == null ? null : snippet.getRawContent();
            if (raw == null || raw.isBlank()) {
                raw = snippet == null ? null : snippet.getNormalizedContent();
            }
            String lang = snippet == null ? null : snippet.getDetectedLanguage();
            if (CodeEvidenceGate.shouldAbstain(raw, lang)) {
                log.debug("Skip prediction for snippet {}: no entry point (fragment).",
                        codeId);
                return ClassificationResult.unknownResult(version);
            }
        }
        long start = System.nanoTime();
        try {
            double[] astFeatures = astTreeService != null
                    ? astTreeService.extractLatestFeatures(codeId)
                    : null;
            double[] vector = MlFeatureVectorBuilder.toFullVector(
                    metrics, featureEngineeringService, astFeatures);
            Prediction p = mlService.predictFull(vector);
            double elapsedMs = (System.nanoTime() - start) / 1_000_000.0;
            if (p.isUnknown()) {
                return ClassificationResult.unknownResult(version);
            }
            return new ClassificationResult(
                    p.label,
                    p.probAi,
                    p.probHuman,
                    version,
                    elapsedMs,
                    p.isUncertain(),
                    false
            );
        } catch (Exception e) {
            log.warn("Online AI-origin prediction failed: {}", e.getMessage());
            return ClassificationResult.unknownResult(version);
        }
    }

    /**
     * Du doan va upsert ket qua cho mot snippet da co metrics trong bo nho.
     * Day la duong di chinh khi {@code ProcessCodeSnippetUseCase} vua luu metrics.
     *
     * @return ket qua da ghi, hoac empty neu model chua san sang / du doan unknown
     */
    public Optional<CodeOriginClassification> classifyAndSave(CodeSnippet snippet,
                                                              CodeFeatureMetrics metrics) {
        if (snippet == null || snippet.getCodeId() == null) {
            return Optional.empty();
        }
        ClassificationResult result = predict(metrics, snippet.getCodeId());
        if (result.unknown()) {
            log.debug("Skip classification for snippet {}: model not ready or prediction unknown.",
                    snippet.getCodeId());
            return Optional.empty();
        }
        try {
            // Khoa theo snippet: find-then-insert phai la mot buoc tuan tu, neu
            // khong hai luong (backfill dinh ky / endpoint thu cong / request
            // highlight / pipeline retrain) co the cung thay "chua co" va cung
            // INSERT. Dung chung khoa voi RunMlPipelineUseCase.
            Object lock = ClassificationWriteLock.forCodeId(snippet.getCodeId());
            CodeOriginClassification saved;
            synchronized (lock) {
                saved = requiresNewTx.execute(status -> {
                    // Upsert: cap nhat ban ghi moi nhat neu da co, tranh delete+insert
                    // (Hibernate co the sap xep INSERT truoc DELETE -> sinh ban ghi trung).
                    CodeOriginClassification entity = originRepo
                            .findLatestByCodeSnippetId(snippet.getCodeId())
                            .orElseGet(CodeOriginClassification::new);
                    entity.setCodeSnippet(snippet);
                    entity.setPredictedOrigin(result.label());
                    // P(AI) - khong phai max(prob). Xem javadoc dau lop.
                    entity.setConfidenceScore(toDecimal(result.aiProbability(), 4));
                    entity.setModelUsed(MODEL_NAME);
                    entity.setModelVersion(result.modelVersion());
                    entity.setInferenceTimeMs(toDecimal(result.inferenceTimeMs(), 2));
                    // Khong xoa cac cot danh gia (accuracy/precision/recall/f1) da
                    // duoc pipeline ghi: phan loai lai on-demand khong duoc lam mat
                    // du lieu da luu. Chi pipeline moi cap nhat cac cot nay.
                    entity.setCreatedAt(LocalDateTime.now());
                    return originRepo.save(entity);
                });
            }
            log.debug("Classified snippet {} as {} (P(AI)={}, version={}, {} ms)",
                    snippet.getCodeId(), result.label(),
                    round(result.aiProbability(), 4), result.modelVersion(),
                    result.inferenceTimeMs());
            return Optional.ofNullable(saved);
        } catch (Exception e) {
            log.warn("Could not persist classification for snippet {}: {}",
                    snippet.getCodeId(), e.getMessage());
            return Optional.empty();
        }
    }

    /**
     * Phan loai lai toan bo snippet da xu ly trong mot assignment bang model
     * hien tai (ke ca snippet da co ket qua cu). Dung sau khi doi nhan actor
     * hoac sau khi retrain.
     */
    public int reclassifyAssignment(String assignmentId) {
        if (assignmentId == null || assignmentId.isBlank() || !mlService.isTrained()) {
            return 0;
        }
        List<CodeSnippet> snippets = snippetRepo.findByAssignmentId(assignmentId);
        if (snippets == null || snippets.isEmpty()) {
            return 0;
        }
        int done = 0;
        for (CodeSnippet snippet : snippets) {
            if (snippet == null || snippet.getCodeId() == null) continue;
            if (snippet.getStatus() == null
                    || !"processed".equalsIgnoreCase(snippet.getStatus().name())) continue;
            if (classifyAndSaveById(snippet.getCodeId()).isPresent()) {
                done++;
            }
        }
        log.info("Reclassified {}/{} snippets in assignment {}.",
                done, snippets.size(), assignmentId);
        return done;
    }

    /**
     * Doc snippet + metrics tu DB roi phan loai. Dung cho backfill va cho
     * {@code AiHighlightService} khi snippet cu chua co ket qua.
     */
    public Optional<CodeOriginClassification> classifyAndSaveById(Integer codeId) {
        if (codeId == null || !mlService.isTrained()) {
            return Optional.empty();
        }
        try {
            CodeSnippet snippet = snippetRepo.findById(codeId).orElse(null);
            if (snippet == null) {
                return Optional.empty();
            }
            CodeFeatureMetrics metrics = metricsRepo.findByCodeSnippetId(codeId).orElse(null);
            if (metrics == null) {
                log.warn("classifyAndSaveById({}): snippet has no code_feature_metrics; "
                        + "run feature extraction/backfill first.", codeId);
                return Optional.empty();
            }
            return classifyAndSave(snippet, metrics);
        } catch (Exception e) {
            log.warn("classifyAndSaveById({}) failed: {}", codeId, e.getMessage());
            return Optional.empty();
        }
    }

    // =====================================================================
    // BACKFILL + LOG PHAN BO
    // =====================================================================

    /**
     * Dinh ky phan loai cac snippet da xu ly nhung chua co ket qua. Chay sau khi
     * model duoc load luc khoi dong, hoac sau khi retrain.
     */
    @Scheduled(
            initialDelayString = "${ppa.ml.backfill-initial-delay-ms:60000}",
            fixedDelayString = "${ppa.ml.backfill-interval-ms:300000}")
    public void backfillMissingClassifications() {
        runBackfillOnce();
    }

    /**
     * Chay backfill mot lan va tra ve so snippet da phan loai thanh cong.
     * Dung cho endpoint thu cong {@code POST /api/v1/ml/backfill}.
     */
    public int runBackfillOnce() {
        if (!backfillEnabled || !mlService.isTrained()) {
            return 0;
        }
        // Chong chay chong lan: scheduler + endpoint thu cong co the goi cung
        // luc va cung thay mot danh sach id "chua co classification".
        if (!backfillRunning.compareAndSet(false, true)) {
            log.debug("AI-origin backfill skipped: another run is in progress.");
            return 0;
        }
        try {
            return runBackfillLocked();
        } finally {
            backfillRunning.set(false);
        }
    }

    private int runBackfillLocked() {
        // Model bundle cu (legacy) duoc tao truoc khi bo feature duoc mo rong;
        // du doan hang loat bang no se ghi vao DB nhung khong con dong bo voi
        // feature hien tai. Chi backfill khi model da duoc train lai.
        String version = mlService.getModelVersion();
        if (version != null && version.startsWith("legacy")) {
            log.debug("AI-origin backfill skipped: model is legacy ({}).", version);
            return 0;
        }
        try {
            List<Integer> ids = snippetRepo.findIdsWithoutOriginClassification(SnippetStatus.processed);
            if (ids == null || ids.isEmpty()) {
                return 0;
            }
            int processed = 0;
            int attempted = 0;
            int missingMetrics = 0;
            int skipped = 0;
            for (Integer id : ids) {
                // Dem ca lan thu, khong chi lan thanh cong: snippet thieu metrics
                // hoac du doan unknown truoc day khong bao gio tang processed nen
                // gioi han batch bi vo hieu.
                if (attempted >= backfillBatchSize) {
                    break;
                }
                if (id == null) {
                    continue;
                }
                attempted++;
                if (metricsRepo.findByCodeSnippetId(id).isEmpty()) {
                    missingMetrics++;
                    log.warn("Backfill AI-origin: snippet {} has no code_feature_metrics; skip (needs feature extraction).", id);
                    continue;
                }
                if (classifyAndSaveById(id).isPresent()) {
                    processed++;
                } else {
                    skipped++;
                }
            }
            log.info("Backfill AI-origin: total without classification={}, classified={}, missing metrics={}, skipped/unknown={}, batch limit={}.",
                    ids.size(), processed, missingMetrics, skipped, backfillBatchSize);
            return processed;
        } catch (Exception e) {
            log.warn("AI-origin backfill failed: {}", e.getMessage());
            return 0;
        }
    }

    /**
     * Log phan bo du doan dinh ky de phat hien model bi lech (vi du ty le
     * unknown/traffic thay doi bat thuong).
     */
    @Scheduled(
            initialDelayString = "${ppa.ml.distribution-log-initial-delay-ms:120000}",
            fixedDelayString = "${ppa.ml.distribution-log-interval-ms:21600000}")
    public void logPredictionDistribution() {
        try {
            List<Object[]> rows = originRepo.countGroupedByPredictedOrigin();
            if (rows == null || rows.isEmpty()) {
                log.info("AI-origin distribution: no classification rows yet. {}", mlService.describe());
                return;
            }
            StringBuilder sb = new StringBuilder("AI-origin distribution:");
            long total = 0;
            for (Object[] row : rows) {
                if (row == null || row.length < 2) continue;
                long count = ((Number) row[1]).longValue();
                total += count;
                sb.append(' ').append(row[0]).append('=').append(count);
            }
            sb.append(" (total=").append(total).append(") ").append(mlService.describe());
            log.info(sb.toString());
        } catch (Exception e) {
            log.debug("Could not log prediction distribution: {}", e.getMessage());
        }
    }

    public boolean isReady() {
        return mlService.isTrained();
    }

    public String getModelVersion() {
        return mlService.getModelVersion();
    }

    private static BigDecimal toDecimal(double value, int scale) {
        if (!Double.isFinite(value)) {
            return BigDecimal.ZERO;
        }
        return BigDecimal.valueOf(value).setScale(scale, RoundingMode.HALF_UP);
    }

    private static double round(double value, int scale) {
        return BigDecimal.valueOf(value).setScale(scale, RoundingMode.HALF_UP).doubleValue();
    }
}
