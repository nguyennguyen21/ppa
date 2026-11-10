package makko.dev.presentation.controller;

import makko.dev.application.dto.response.AiHighlightResponse;
import makko.dev.application.service.ai.AiHighlightService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/ai")
public class AiHighlightController {

    private static final Logger log = LoggerFactory.getLogger(AiHighlightController.class);

    private final AiHighlightService aiHighlightService;

    public AiHighlightController(AiHighlightService aiHighlightService) {
        this.aiHighlightService = aiHighlightService;
    }

    /**
     * Highlight suspected AI lines for a stored snippet.
     * GET /api/v1/ai/snippets/{codeId}/highlight?threshold=0.5
     */
    @GetMapping("/snippets/{codeId}/highlight")
    public ResponseEntity<AiHighlightResponse> highlightSnippet(
            @PathVariable Integer codeId,
            @RequestParam(value = "threshold", required = false, defaultValue = "0.5") double threshold) {

        log.info("AI highlight request for snippet {}", codeId);

        AiHighlightResponse resp = aiHighlightService.highlightSnippet(codeId, threshold);
        if (resp == null) {
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.ok(resp);
    }

    /**
     * Highlight suspected AI lines for ad-hoc code.
     * POST /api/v1/ai/highlight
     * Body: { "code": "...", "language": "cpp", "threshold": 0.5 }
     */
    @PostMapping("/highlight")
    public ResponseEntity<AiHighlightResponse> highlightCode(@RequestBody HighlightRequest req) {
        if (req == null || req.code == null || req.code.isBlank()) {
            return ResponseEntity.badRequest().build();
        }
        double threshold = (req.threshold != null) ? req.threshold : 0.5;
        String lang = (req.language != null && !req.language.isBlank()) ? req.language : "cpp";

        AiHighlightResponse resp = aiHighlightService.highlightCode(req.code, lang, threshold);
        if (resp == null) {
            return ResponseEntity.badRequest().build();
        }
        return ResponseEntity.ok(resp);
    }

    public record HighlightRequest(String code, String language, Double threshold) {}
}