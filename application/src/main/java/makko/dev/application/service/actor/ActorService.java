package makko.dev.application.service.actor;

import makko.dev.application.dto.response.ActorResponse;
import makko.dev.application.dto.response.PageResponse;
import makko.dev.application.service.cache.TtlCache;
import makko.dev.domain.entity.Actor;
import makko.dev.domain.entity.CodeSnippet;
import makko.dev.domain.enums.ActorType;
import makko.dev.domain.repository.ActorRepository;
import makko.dev.domain.repository.CodeSnippetRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

@Service
public class ActorService {

    private static final Logger log = LoggerFactory.getLogger(ActorService.class);

    /** Tien to khoa cache cho actor; dung khi can invalidate toan bo. */
    public static final String CACHE_PREFIX = "actors:";

    private final ActorRepository actorRepository;
    private final CodeSnippetRepository codeSnippetRepository;
    private final TtlCache cache;
    private final long cacheTtlSeconds;

    public ActorService(ActorRepository actorRepository,
                        CodeSnippetRepository codeSnippetRepository,
                        TtlCache cache,
                        @Value("${ppa.cache.actors-ttl-seconds:15}") long cacheTtlSeconds) {
        this.actorRepository = actorRepository;
        this.codeSnippetRepository = codeSnippetRepository;
        this.cache = cache;
        this.cacheTtlSeconds = cacheTtlSeconds;
    }

    public java.util.Optional<ActorResponse> getById(Integer id) {
        if (id == null) {
            return Optional.empty();
        }
        return cache.get(CACHE_PREFIX + id, cacheTtlSeconds,
                () -> actorRepository.findByIdWithCodeSnippet(id).map(this::toResponse));
    }

    public List<ActorResponse> getAll() {
        return cache.get(CACHE_PREFIX + "all", cacheTtlSeconds, this::loadAll);
    }

    /**
     * Tra ve mot trang actor. Endpoint {@code GET /api/v1/actors} cu van giu
     * nguyen (tra ve toan bo danh sach) de khong pha vo client hien tai.
     *
     * @param page chi so trang, bat dau tu 0
     * @param size kich thuoc trang (duoc gioi han trong khoang 1..500)
     */
    public PageResponse<ActorResponse> getPage(int page, int size) {
        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), 500);

        long total = actorRepository.count();
        long offsetLong = (long) safePage * safeSize;
        if (offsetLong >= total) {
            return PageResponse.of(List.of(), safePage, safeSize, total);
        }
        int offset = (int) offsetLong;
        int limit = (int) Math.min(safeSize, total - offset);

        List<ActorResponse> items = getAll().stream()
                .skip(offset)
                .limit(limit)
                .collect(Collectors.toList());
        return PageResponse.of(items, safePage, safeSize, total);
    }

    /**
     * Doi nhan human/ai/unknown cho mot actor. Dung cho API relabel thu cong.
     */
    public Optional<ActorResponse> updateActorType(Integer actorId, ActorType actorType) {
        if (actorId == null || actorType == null) {
            return Optional.empty();
        }
        Optional<Actor> existing = actorRepository.findById(actorId);
        if (existing.isEmpty()) {
            return Optional.empty();
        }
        Actor actor = existing.get();
        actor.setActorType(actorType);
        Actor updated = actorRepository.update(actor);
        invalidateCache();
        log.info("Relabeled actor {} -> {}", actorId, actorType);
        return Optional.of(toResponse(updated));
    }

    /**
     * Doi nhan hang loat theo assignment + pattern ten file.
     *
     * <p>Vi du: {@code assignmentId=ASSIGNMENT_1794416407859},
     * {@code fileNamePattern=AI_*}, {@code actorType=ai} se danh dau toan bo file
     * {@code AI_*.cpp} cua assignment do la AI. Pattern ho tro {@code *} va
     * {@code ?}, khong phan biet hoa/thuong.</p>
     *
     * @return so actor da duoc cap nhat
     */
    public int relabelByAssignment(String assignmentId, String fileNamePattern, ActorType actorType) {
        if (assignmentId == null || assignmentId.isBlank() || actorType == null) {
            return 0;
        }
        Pattern pattern = toGlobPattern(fileNamePattern);
        List<CodeSnippet> snippets = codeSnippetRepository.findByAssignmentId(assignmentId);
        if (snippets == null || snippets.isEmpty()) {
            log.warn("Relabel: assignment {} has no snippets", assignmentId);
            return 0;
        }

        int updated = 0;
        java.util.Set<Integer> touchedActors = new java.util.HashSet<>();
        for (CodeSnippet snippet : snippets) {
            if (snippet == null || snippet.getActor() == null) continue;
            String fileName = snippet.getFileName();
            if (fileName == null || !pattern.matcher(fileName).matches()) continue;

            Actor actor = snippet.getActor();
            if (actor.getActorId() == null || touchedActors.contains(actor.getActorId())) continue;
            if (actor.getActorType() == actorType) continue;

            actor.setActorType(actorType);
            actorRepository.update(actor);
            touchedActors.add(actor.getActorId());
            updated++;
        }
        invalidateCache();
        log.info("Relabel by assignment: assignment={}, pattern={}, type={}, updatedActors={}",
                assignmentId, fileNamePattern, actorType, updated);
        return updated;
    }

    private Pattern toGlobPattern(String glob) {
        if (glob == null || glob.isBlank()) {
            return Pattern.compile(".*");
        }
        StringBuilder regex = new StringBuilder("(?i)");
        for (int i = 0; i < glob.length(); i++) {
            char c = glob.charAt(i);
            switch (c) {
                case '*' -> regex.append(".*");
                case '?' -> regex.append('.');
                case '.', '(', ')', '[', ']', '{', '}', '+', '^', '$', '|', '\\' ->
                        regex.append('\\').append(c);
                default -> regex.append(c);
            }
        }
        return Pattern.compile(regex.toString(), Pattern.CASE_INSENSITIVE);
    }

    /**
     * Xoa cache actor (goi sau khi upload tao actor moi hoac du lieu actor thay doi).
     */
    public void invalidateCache() {
        cache.invalidatePrefix(CACHE_PREFIX);
        log.debug("Actor cache invalidated");
    }

    private List<ActorResponse> loadAll() {
        return actorRepository.findAll().stream().map(this::toResponse).collect(Collectors.toList());
    }

    private ActorResponse toResponse(Actor a) {
        Integer codeId = (a.getCodeSnippet() == null) ? null : a.getCodeSnippet().getCodeId();
        return new ActorResponse(
                a.getActorId(),
                a.getActorCode(),
                a.getActorType() == null ? null : a.getActorType().name(),
                a.getDescription(),
                a.getIsActive(),
                codeId,
                a.getCreatedAt(),
                a.getUpdatedAt()
        );
    }
}
