package makko.dev.presentation.controller;

import makko.dev.application.dto.response.ActorResponse;
import makko.dev.application.dto.response.PageResponse;
import makko.dev.application.service.actor.ActorService;
import makko.dev.domain.enums.ActorType;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

@RestController
@RequestMapping("/api/v1/actors")
public class ActorController {

    private static final Logger log = LoggerFactory.getLogger(ActorController.class);

    /**
     * Cache-Control cho du lieu doc it thay doi. Trinh duyet/CDN co the dung lai
     * response trong 15 giay, giam so request thuc su gui len server.
     */
    private static final CacheControl READ_CACHE = CacheControl.maxAge(15, TimeUnit.SECONDS).cachePublic();

    private final ActorService actorService;

    public ActorController(ActorService actorService) {
        this.actorService = actorService;
    }

    @GetMapping("/{id}")
    public ResponseEntity<ActorResponse> getById(@PathVariable Integer id) {
        return actorService.getById(id)
                .map(response -> ResponseEntity.ok().cacheControl(READ_CACHE).body(response))
                .orElse(ResponseEntity.notFound().build());
    }

    @GetMapping
    public ResponseEntity<List<ActorResponse>> getAll() {
        return ResponseEntity.ok().cacheControl(READ_CACHE).body(actorService.getAll());
    }

    /**
     /**
     * Endpoint phan trang bo sung (khong thay the {@code GET /api/v1/actors}):
     * {@code GET /api/v1/actors/page?page=0&size=20}.
     */
    @GetMapping("/page")
    public ResponseEntity<PageResponse<ActorResponse>> getPage(
            @RequestParam(value = "page", defaultValue = "0") int page,
            @RequestParam(value = "size", defaultValue = "20") int size) {

        PageResponse<ActorResponse> response = actorService.getPage(page, size);
        log.debug("Actor page request page={} size={} -> {} items of {}",
                page, size, response.items().size(), response.totalItems());
        return ResponseEntity.ok().cacheControl(READ_CACHE).body(response);
    }

    /**
     * Doi nhan mot actor: {@code PATCH /api/v1/actors/{id}/type?actorType=ai}.
     * Nhan hop le: {@code human}, {@code ai}, {@code unknown}.
     */
    @PatchMapping("/{id}/type")
    public ResponseEntity<ActorResponse> updateActorType(
            @PathVariable Integer id,
            @RequestParam("actorType") String actorType) {
        ActorType type;
        try {
            type = ActorType.valueOf(actorType.trim().toLowerCase());
        } catch (Exception e) {
            return ResponseEntity.badRequest().build();
        }
        return actorService.updateActorType(id, type)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    /**
     * Relabel hang loat theo assignment + pattern ten file:
     * {@code POST /api/v1/actors/relabel?assignmentId=...&fileNamePattern=AI_*&actorType=ai}.
     *
     * <p>Chi cap nhat actor cua cac snippet khop pattern; tra ve so actor da doi.</p>
     */
    @PostMapping("/relabel")
    public ResponseEntity<Map<String, Object>> relabelByAssignment(
            @RequestParam("assignmentId") String assignmentId,
            @RequestParam(value = "fileNamePattern", required = false) String fileNamePattern,
            @RequestParam("actorType") String actorType) {
        ActorType type;
        try {
            type = ActorType.valueOf(actorType.trim().toLowerCase());
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("error", "invalid actorType: " + actorType));
        }
        int updated = actorService.relabelByAssignment(assignmentId, fileNamePattern, type);
        return ResponseEntity.ok(Map.of(
                "assignmentId", assignmentId,
                "fileNamePattern", fileNamePattern == null ? "*" : fileNamePattern,
                "actorType", type.name(),
                "updatedActors", updated
        ));
    }
}
