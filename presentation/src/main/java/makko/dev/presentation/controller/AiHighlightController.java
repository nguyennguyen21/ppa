package makko.dev.presentation.controller;

import makko.dev.application.dto.response.AiHighlightResponse;
import makko.dev.application.service.classification.AiHighlightService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

@RestController
@RequestMapping("/api/v1/ai")
public class AiHighlightController {

    private static final Logger log = LoggerFactory.getLogger(AiHighlightController.class);

    /** Gioi han so id trong mot lan goi batch de tranh request qua lon. */
    private static final int MAX_BATCH_SIZE = 200;

    /** Ket qua highlight la du lieu doc, co the cache ngan o trinh duyet. */
    private static final CacheControl READ_CACHE = CacheControl.maxAge(15, TimeUnit.SECONDS).cachePublic();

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
        return ResponseEntity.ok().cacheControl(READ_CACHE).body(resp);
    }

    /**
     * Batch highlight cho nhieu snippet trong MOT request.
     * GET /api/v1/ai/highlights?codeIds=1,2,3&threshold=0.5
     *
     * <p>Thay vi frontend goi N lan endpoint tung snippet, chi can 1 lan goi.
     * Giu nguyen ket qua cua tung snippet; id khong ton tai bi bo qua.</p>
     */
    @GetMapping("/highlights")
    public ResponseEntity<List<AiHighlightResponse>> highlightSnippets(
            @RequestParam("codeIds") String codeIds,
            @RequestParam(value = "threshold", required = false, defaultValue = "0.5") double threshold) {

        List<Integer> ids = parseCodeIds(codeIds);
        if (ids.isEmpty()) {
            return ResponseEntity.badRequest().build();
        }
        if (ids.size() > MAX_BATCH_SIZE) {
            log.warn("Batch highlight rejected: {} ids > limit {}", ids.size(), MAX_BATCH_SIZE);
            return ResponseEntity.badRequest().build();
        }

        log.info("Batch AI highlight request for {} snippets", ids.size());
        List<AiHighlightResponse> responses = aiHighlightService.highlightSnippets(ids, threshold);
        return ResponseEntity.ok().cacheControl(READ_CACHE).body(responses);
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

    /**
     * Parse chuoi id dang "1,2,3" (chap nhan ca khoang trang) thanh danh sach id.
     */
    private List<Integer> parseCodeIds(String raw) {
        List<Integer> ids = new ArrayList<>();
        if (raw == null || raw.isBlank()) {
            return ids;
        }
        for (String part : raw.split(",")) {
            String trimmed = part.trim();
            if (trimmed.isEmpty()) {
                continue;
            }
            try {
                ids.add(Integer.valueOf(trimmed));
            } catch (NumberFormatException e) {
                log.warn("Ignoring invalid codeId in batch request: '{}'", trimmed);
            }
        }
        return ids;
    }

    public record HighlightRequest(String code, String language, Double threshold) {}
}
