package makko.dev.presentation.controller;

import makko.dev.application.dto.response.ActorResponse;
import makko.dev.application.service.actor.ActorService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/actors")
public class ActorController {

    private static final Logger log = LoggerFactory.getLogger(ActorController.class);
    private final ActorService actorService;

    public ActorController(ActorService actorService) {
        this.actorService = actorService;
    }

    @GetMapping("/{id}")
    public ResponseEntity<ActorResponse> getById(@PathVariable Integer id) {
        return actorService.getById(id)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @GetMapping
    public ResponseEntity<List<ActorResponse>> getAll() {
        return ResponseEntity.ok(actorService.getAll());
    }
}
