package makko.dev.presentation.controller;

import makko.dev.application.dto.request.AnalysisJobRequest;
import makko.dev.application.dto.response.AnalysisJobResponse;
import makko.dev.application.service.job.AnalysisJobService;
import makko.dev.presentation.sse.AnalysisJobSseRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.net.URI;
import java.util.List;

/**
 * API cho hang doi phan tich bat dong bo.
 *
 * <p>Client gui {@code POST /api/v1/jobs/analysis} va nhan ngay HTTP 202 kem
 * {@code jobId} + header {@code Location}. Sau do client co the:</p>
 * <ul>
 *   <li>lang nghe {@code GET /api/v1/jobs/analysis/{jobId}/events} (SSE), hoac</li>
 *   <li>hoi trang thai {@code GET /api/v1/jobs/analysis/{jobId}} khi can.</li>
 * </ul>
 *
 * <p>Cac endpoint tinh toan cu ({@code POST /api/v1/similarity/calculate/...},
 * ...) van duoc giu nguyen, khong bi thay the.</p>
 */
@RestController
@RequestMapping("/api/v1/jobs/analysis")
public class AnalysisJobController {

    private static final Logger log = LoggerFactory.getLogger(AnalysisJobController.class);

    private final AnalysisJobService jobService;
    private final AnalysisJobSseRegistry sseRegistry;

    public AnalysisJobController(AnalysisJobService jobService,
                                 AnalysisJobSseRegistry sseRegistry) {
        this.jobService = jobService;
        this.sseRegistry = sseRegistry;
    }

    /**
     * Dua mot job phan tich vao hang doi.
     * {@code POST /api/v1/jobs/analysis}
     * Body: {@code {"assignmentId":"...","type":"SIMILARITY","threshold":0.4}}
     */
    @PostMapping
    public ResponseEntity<AnalysisJobResponse> submit(@RequestBody AnalysisJobRequest request) {
        try {
            AnalysisJobResponse job = jobService.submit(request);
            URI location = URI.create("/api/v1/jobs/analysis/" + job.jobId());
            // 202 Accepted: da nhan job, chua hoan thanh. Client khong phai cho.
            return ResponseEntity.accepted().location(location).body(job);
        } catch (IllegalArgumentException e) {
            log.warn("Rejected analysis job request: {}", e.getMessage());
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, e.getMessage(), e);
        }
    }

    /** Lay trang thai chi tiet (kem ket qua khi da xong). */
    @GetMapping("/{jobId}")
    public ResponseEntity<AnalysisJobResponse> get(@PathVariable String jobId) {
        return jobService.get(jobId)
                .map(ResponseEntity::ok)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                        "Analysis job not found: " + jobId));
    }

    /** Danh sach job moi nhat (khong kem result), moi nhat truoc. */
    @GetMapping
    public ResponseEntity<List<AnalysisJobResponse>> recent(
            @RequestParam(value = "limit", defaultValue = "20") int limit) {
        return ResponseEntity.ok(jobService.recent(limit));
    }

    /**
     * Nghe trang thai job qua SSE: {@code GET /api/v1/jobs/analysis/{jobId}/events}.
     *
     * <p>Moi su kien co ten {@code job} va data la {@link AnalysisJobResponse}.
     * Khi job o trang thai ket thuc (COMPLETED/FAILED), server gui su kien
     * cuoi cung roi dong ket noi. Neu client ket noi sau khi job da xong, server
     * gui ngay trang thai cuoi va dong.</p>
     */
    @GetMapping("/{jobId}/events")
    public SseEmitter events(@PathVariable String jobId) {
        // Kiem tra ton tai truoc de tra 404 ro rang thay vi mot SSE rong.
        if (jobService.get(jobId).isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Analysis job not found: " + jobId);
        }
        log.info("SSE subscribe for analysis job {}", jobId);
        return sseRegistry.open(jobId, () -> jobService.get(jobId).orElse(null));
    }
}
