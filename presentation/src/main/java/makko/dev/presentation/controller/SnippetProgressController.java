package makko.dev.presentation.controller;

import makko.dev.application.service.snippet.SnippetProgressService;
import makko.dev.presentation.sse.SnippetProgressSseRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/**
 * API thoi gian thuc cho tien trinh xu ly bai nop.
 *
 * <p>{@code GET /api/v1/snippets/assignments/{assignmentId}/progress} mo mot
 * ket noi SSE. Ngay khi mot snippet xu ly xong, server day lai anh chup tien
 * trinh moi nhat (su kien {@code progress}) nen client khong phai tai lai trang.</p>
 */
@RestController
@RequestMapping("/api/v1/snippets")
public class SnippetProgressController {

    private static final Logger log = LoggerFactory.getLogger(SnippetProgressController.class);

    private final SnippetProgressService progressService;
    private final SnippetProgressSseRegistry sseRegistry;

    public SnippetProgressController(SnippetProgressService progressService,
                                     SnippetProgressSseRegistry sseRegistry) {
        this.progressService = progressService;
        this.sseRegistry = sseRegistry;
    }

    /**
     * Nghe tien trinh xu ly cua assignment.
     *
     * <p>Server gui ngay anh chup hien tai, sau do moi lan co snippet xu ly xong
     * lai gui anh chup moi. Khi khong con snippet nao dang cho, su kien cuoi cung
     * co {@code done = true} va server dong ket noi.</p>
     */
    @GetMapping(value = "/assignments/{assignmentId}/progress", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter progress(@PathVariable String assignmentId) {
        log.info("SSE subscribe for snippet progress of assignment {}", assignmentId);
        return sseRegistry.open(assignmentId, () -> progressService.snapshot(assignmentId, true));
    }
}
