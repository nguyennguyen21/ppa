package makko.dev.application.service.classification;

import makko.dev.application.dto.response.AiHighlightResponse;
import makko.dev.application.service.classification.AiOriginClassificationService;
import makko.dev.application.service.snippet.analysis.SnippetMetricsService;
import makko.dev.domain.entity.CodeFeatureMetrics;
import makko.dev.domain.entity.CodeOriginClassification;
import makko.dev.domain.entity.CodeSnippet;
import makko.dev.domain.repository.CodeOriginClassificationRepository;
import makko.dev.domain.repository.CodeSnippetRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Tong hop ket qua nhan dien AI cho snippet / doan code dan truc tiep.
 *
 * <p>Thay doi quan trong:</p>
 * <ul>
 *   <li>Dung {@link CodeOriginClassificationRepository#findLatestByCodeSnippetId}
 *       thay vi {@code list.get(size - 1)} (thu tu vat ly khong dam bao).</li>
 *   <li>Snippet cu chua co ket qua -> tu dong phan loai va luu (on-demand).</li>
 *   <li>Code dan truc tiep -> trich feature on-the-fly va {@code predict()},
 *       khong chi dua vao regex heuristic.</li>
 *   <li>Chi goi LLM judge khi model unknown/uncertain va judge duoc bat.</li>
 * </ul>
 */
@Service
public class AiHighlightService {

    private static final Logger log = LoggerFactory.getLogger(AiHighlightService.class);

    private final AiLineDetectionService aiLineDetectionService;
    private final CodeSnippetRepository codeSnippetRepository;
    private final CodeOriginClassificationRepository originRepo;
    private final AiOriginClassificationService aiOriginClassificationService;
    private final AiOriginLlmJudgeService aiOriginLlmJudgeService;
    private final SnippetMetricsService snippetMetricsService;

    public AiHighlightService(AiLineDetectionService aiLineDetectionService,
                              CodeSnippetRepository codeSnippetRepository,
                              CodeOriginClassificationRepository originRepo,
                              AiOriginClassificationService aiOriginClassificationService,
                              AiOriginLlmJudgeService aiOriginLlmJudgeService,
                               SnippetMetricsService snippetMetricsService) {
        this.aiLineDetectionService = aiLineDetectionService;
        this.codeSnippetRepository = codeSnippetRepository;
        this.originRepo = originRepo;
        this.aiOriginClassificationService = aiOriginClassificationService;
        this.aiOriginLlmJudgeService = aiOriginLlmJudgeService;
        this.snippetMetricsService = snippetMetricsService;
    }

    private record Overall(String label,
                           Double aiProbability,
                           Double confidence,
                           String modelVersion,
                           String source,
                           boolean uncertain) {
        static Overall unknown() {
            return new Overall("unknown", null, null, null, "unknown", false);
        }
    }

    public AiHighlightResponse highlightSnippet(Integer codeId, double threshold) {
        Optional<CodeSnippet> opt = codeSnippetRepository.findById(codeId);
        if (opt.isEmpty()) return null;

        CodeSnippet snippet = opt.get();
        String code = snippet.getNormalizedContent() != null
                ? snippet.getNormalizedContent() : snippet.getRawContent();
        if (code == null || code.isBlank()) return null;

        String language = snippet.getLanguage();
        Overall overall = resolveOverallForSnippet(codeId, snippet, code, language);
        overall = applyJudgeIfNeeded(overall, code, language);

        double fileAiProb = overall.aiProbability() == null ? 0.0 : overall.aiProbability();

        List<AiLineDetectionService.LineSuspicion> susp =
                aiLineDetectionService.detectSuspiciousLines(code, language, threshold, fileAiProb);

        List<AiHighlightResponse.LineSuspicion> lines = susp.stream()
                .map(ls -> new AiHighlightResponse.LineSuspicion(
                        ls.lineNumber(), ls.score(), ls.reason(), ls.lineText(), ls.scoreSource()))
                .toList();

        int totalLines = code.split("\\r?\\n", -1).length;
        double heuristic = aiLineDetectionService.scoreSnippet(code, language, fileAiProb);

        return new AiHighlightResponse(
                codeId,
                overall.label(),
                overall.confidence(),
                heuristic,
                totalLines,
                lines.size(),
                lines,
                overall.source(),
                overall.aiProbability(),
                overall.modelVersion(),
                overall.uncertain(),
                aiLineDetectionService.isModelBased()
        );
    }

    public AiHighlightResponse highlightCode(String code, String language, double threshold) {
        if (code == null || code.isBlank()) return null;
        String lang = (language != null && !language.isBlank()) ? language : "cpp";

        Overall overall = resolveOverallForCode(code, lang);
        double fileAiProb = overall.aiProbability() == null ? 0.0 : overall.aiProbability();

        List<AiLineDetectionService.LineSuspicion> susp =
                aiLineDetectionService.detectSuspiciousLines(code, lang, threshold, fileAiProb);

        List<AiHighlightResponse.LineSuspicion> lines = susp.stream()
                .map(ls -> new AiHighlightResponse.LineSuspicion(
                        ls.lineNumber(), ls.score(), ls.reason(), ls.lineText(), ls.scoreSource()))
                .toList();

        int totalLines = code.split("\\r?\\n", -1).length;
        double heuristic = aiLineDetectionService.scoreSnippet(code, lang, fileAiProb);

        return new AiHighlightResponse(
                null,
                overall.label(),
                overall.confidence(),
                heuristic,
                totalLines,
                lines.size(),
                lines,
                overall.source(),
                overall.aiProbability(),
                overall.modelVersion(),
                overall.uncertain(),
                aiLineDetectionService.isModelBased()
        );
    }

    /**
     * Phan tich nhieu snippet trong MOT request (batch).
     */
    public List<AiHighlightResponse> highlightSnippets(List<Integer> codeIds, double threshold) {
        if (codeIds == null || codeIds.isEmpty()) {
            return List.of();
        }
        return codeIds.stream()
                .filter(Objects::nonNull)
                .distinct()
                .map(codeId -> {
                    try {
                        return highlightSnippet(codeId, threshold);
                    } catch (Exception e) {
                        log.warn("Batch highlight failed for snippet {}: {}", codeId, e.getMessage());
                        return null;
                    }
                })
                .filter(Objects::nonNull)
                .toList();
    }

    // =====================================================================
    // OVERALL PREDICTION
    // =====================================================================

    private Overall resolveOverallForSnippet(Integer codeId,
                                             CodeSnippet snippet,
                                             String code,
                                             String language) {
        // 1) Ket qua moi nhat trong DB (co ordering, khong dung get(size-1)).
        //    Chi su dung neu cung modelVersion voi model hien tai; neu stale (model
        //    da retrain) thi bo qua de phan loai lai, tranh hien thi ket qua cu.
        try {
            Optional<CodeOriginClassification> latest = originRepo.findLatestByCodeSnippetId(codeId);
            if (latest.isPresent()) {
                CodeOriginClassification stored = latest.get();
                String currentVersion = aiOriginClassificationService.getModelVersion();
                String storedVersion = stored.getModelVersion();
                // Chi coi la stale khi model hien tai da san sang va khac version.
                // Neu model chua load duoc (version "untrained"), khong duoc bien
                // toan bo ket qua da luu thanh "unknown" - nhan cu van la nhan tot
                // nhat dang co.
                boolean stale = aiOriginClassificationService.isReady()
                        && currentVersion != null && !currentVersion.equals(storedVersion);
                if (!stale) {
                    return fromStored(stored);
                }
                log.debug("Stored classification for snippet {} is stale (stored={}, current={}); reclassifying.",
                        codeId, storedVersion, currentVersion);
            }
        } catch (Exception e) {
            log.warn("Could not load latest classification for snippet {}: {}", codeId, e.getMessage());
        }

        // 2) Snippet cu chua duoc phan loai -> phan loai ngay va luu.
        try {
            Optional<CodeOriginClassification> created =
                    aiOriginClassificationService.classifyAndSaveById(codeId);
            if (created.isPresent()) {
                return fromStored(created.get());
            }
        } catch (Exception e) {
            log.warn("On-demand classification failed for snippet {}: {}", codeId, e.getMessage());
        }

        // 3) Khong co metrics / model chua san sang -> tinh feature tai cho va predict
        //    (khong ghi DB vi day chi la duong du phong).
        try {
            CodeFeatureMetrics metrics =
                    snippetMetricsService.calculateMetrics(code, language);
            return fromPrediction(aiOriginClassificationService.predict(metrics, codeId), "model");
        } catch (Exception e) {
            log.warn("On-the-fly prediction failed for snippet {}: {}", codeId, e.getMessage());
            return Overall.unknown();
        }
    }

    private Overall resolveOverallForCode(String code, String language) {
        Overall overall;
        try {
            CodeFeatureMetrics metrics =
                    snippetMetricsService.calculateMetrics(code, language);
            overall = fromPrediction(aiOriginClassificationService.predict(metrics), "model");
        } catch (Exception e) {
            log.warn("On-the-fly prediction failed for pasted code: {}", e.getMessage());
            overall = Overall.unknown();
        }
        return applyJudgeIfNeeded(overall, code, language);
    }

    private Overall fromStored(CodeOriginClassification stored) {
        String label = stored.getPredictedOrigin() == null ? "unknown" : stored.getPredictedOrigin();
        Double aiProbability = stored.getConfidenceScore() == null
                ? null : stored.getConfidenceScore().doubleValue();
        Double confidence = confidenceOf(label, aiProbability);
        boolean uncertain = "trung gian".equalsIgnoreCase(label);
        String version = stored.getModelVersion();

        Overall overall = new Overall(label, aiProbability, confidence, version, "stored", uncertain);

        // Chi goi LLM judge khi DB cung khong chac chan. Code khong con trong
        // phuong thuc nay nen judge cho snippet duoc xu ly o buoc predict du phong.
        return overall;
    }

    private Overall fromPrediction(AiOriginClassificationService.ClassificationResult result,
                                   String source) {
        if (result == null || result.unknown()) {
            Overall unknown = Overall.unknown();
            return new Overall(unknown.label(), unknown.aiProbability(), unknown.confidence(),
                    result == null ? null : result.modelVersion(), source, false);
        }
        return new Overall(
                result.label(),
                result.aiProbability(),
                confidenceOf(result.label(), result.aiProbability()),
                result.modelVersion(),
                source,
                result.uncertain()
        );
    }

    private Overall applyJudgeIfNeeded(Overall overall, String code, String language) {
        if (!aiOriginLlmJudgeService.isEnabled()) {
            return overall;
        }
        boolean needsJudge = "unknown".equalsIgnoreCase(overall.label()) || overall.uncertain();
        if (!needsJudge) {
            return overall;
        }
        AiOriginLlmJudgeService.JudgeResult judge = aiOriginLlmJudgeService.judge(code, language);
        if (judge == null || !judge.valid()) {
            return overall;
        }
        double aiProbability = "ai".equalsIgnoreCase(judge.origin())
                ? judge.confidence()
                : 1.0 - judge.confidence();
        String source = "unknown".equalsIgnoreCase(overall.label())
                ? "judge" : overall.source() + "+judge";
        log.debug("LLM judge resolved {} -> {} (confidence={})",
                overall.label(), judge.origin(), judge.confidence());
        return new Overall(judge.origin(), aiProbability, judge.confidence(),
                overall.modelVersion(), source, false);
    }

    private Double confidenceOf(String label, Double aiProbability) {
        if (aiProbability == null) {
            return null;
        }
        if ("ai".equalsIgnoreCase(label)) {
            return aiProbability;
        }
        if ("human".equalsIgnoreCase(label)) {
            return 1.0 - aiProbability;
        }
        // Nhan "trung gian": do tin cay la xac suat cua lop gan hon.
        return Math.max(aiProbability, 1.0 - aiProbability);
    }
}
