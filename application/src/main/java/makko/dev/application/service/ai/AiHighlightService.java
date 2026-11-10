package makko.dev.application.service.ai;

import makko.dev.application.dto.response.AiHighlightResponse;
import makko.dev.domain.entity.CodeOriginClassification;
import makko.dev.domain.entity.CodeSnippet;
import makko.dev.domain.repository.CodeOriginClassificationRepository;
import makko.dev.domain.repository.CodeSnippetRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;

@Service
public class AiHighlightService {

    private static final Logger log = LoggerFactory.getLogger(AiHighlightService.class);

    private final AiLineDetectionService aiLineDetectionService;
    private final CodeSnippetRepository codeSnippetRepository;
    private final CodeOriginClassificationRepository originRepo;

    public AiHighlightService(AiLineDetectionService aiLineDetectionService,
                              CodeSnippetRepository codeSnippetRepository,
                              CodeOriginClassificationRepository originRepo) {
        this.aiLineDetectionService = aiLineDetectionService;
        this.codeSnippetRepository = codeSnippetRepository;
        this.originRepo = originRepo;
    }

    public AiHighlightResponse highlightSnippet(Integer codeId, double threshold) {
        Optional<CodeSnippet> opt = codeSnippetRepository.findById(codeId);
        if (opt.isEmpty()) return null;

        CodeSnippet snippet = opt.get();
        String code = snippet.getNormalizedContent() != null ? snippet.getNormalizedContent() : snippet.getRawContent();
        if (code == null || code.isBlank()) return null;

        // Overall prediction from stored classification (if available)
        String overallPred = "unknown";
        Double overallConf = null;
        try {
            List<CodeOriginClassification> cls = originRepo.findByCodeSnippetId(codeId);
            if (cls != null && !cls.isEmpty()) {
                CodeOriginClassification last = cls.get(cls.size() - 1);
                overallPred = last.getPredictedOrigin();
                overallConf = last.getConfidenceScore() != null ? last.getConfidenceScore().doubleValue() : null;
            }
        } catch (Exception e) {
            log.warn("Could not load overall prediction: {}", e.getMessage());
        }

        List<AiLineDetectionService.LineSuspicion> susp =
                aiLineDetectionService.detectSuspiciousLines(code, snippet.getLanguage(), threshold);

        List<AiHighlightResponse.LineSuspicion> lines = susp.stream()
                .map(ls -> new AiHighlightResponse.LineSuspicion(ls.lineNumber(), ls.score(), ls.reason(), ls.lineText()))
                .toList();

        int totalLines = code.split("\\r?\\n", -1).length;
        double heuristic = aiLineDetectionService.scoreSnippet(code);

        return new AiHighlightResponse(
                codeId,
                overallPred,
                overallConf,
                heuristic,
                totalLines,
                lines.size(),
                lines
        );
    }

    public AiHighlightResponse highlightCode(String code, String language, double threshold) {
        if (code == null || code.isBlank()) return null;
        String lang = (language != null && !language.isBlank()) ? language : "cpp";

        List<AiLineDetectionService.LineSuspicion> susp =
                aiLineDetectionService.detectSuspiciousLines(code, lang, threshold);

        List<AiHighlightResponse.LineSuspicion> lines = susp.stream()
                .map(ls -> new AiHighlightResponse.LineSuspicion(ls.lineNumber(), ls.score(), ls.reason(), ls.lineText()))
                .toList();

        int totalLines = code.split("\\r?\\n", -1).length;
        double heuristic = aiLineDetectionService.scoreSnippet(code);

        return new AiHighlightResponse(
                null,
                null,
                null,
                heuristic,
                totalLines,
                lines.size(),
                lines
        );
    }
}