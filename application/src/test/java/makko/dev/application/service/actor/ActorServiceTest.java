package makko.dev.application.service.actor;

import makko.dev.application.dto.response.ActorResponse;
import makko.dev.application.dto.response.PageResponse;
import makko.dev.application.service.cache.TtlCache;
import makko.dev.application.support.ExamFixture;
import makko.dev.domain.entity.Actor;
import makko.dev.domain.entity.CodeSnippet;
import makko.dev.domain.enums.ActorType;
import makko.dev.domain.repository.ActorRepository;
import makko.dev.domain.repository.CodeSnippetRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * Unit tests cho {@link ActorService}: cache doc va endpoint phan trang.
 *
 * <p>Du lieu test la 10 actor tuong ung 10 bai C++ cua De 2 + De 3; moi actor
 * gan voi mot snippet co ten file va noi dung that cua de bai.</p>
 */
class ActorServiceTest {

    private ActorRepository actorRepository;
    private CodeSnippetRepository codeSnippetRepository;
    private TtlCache cache;
    private ActorService service;
    private List<Actor> actors;

    @BeforeEach
    void setUp() {
        actorRepository = mock(ActorRepository.class);
        codeSnippetRepository = mock(CodeSnippetRepository.class);
        cache = new TtlCache();
        service = new ActorService(actorRepository, codeSnippetRepository, cache, 60);

        actors = new ArrayList<>();
        int actorId = 1;
        for (ExamFixture.Problem problem : ExamFixture.all()) {
            actors.add(actor(
                    actorId,
                    problem,
                    actorId <= 5 ? ActorType.human : ActorType.ai,
                    LocalDateTime.of(2026, 11, 14, 9, actorId)
            ));
            actorId = actorId + 1;
        }

        when(actorRepository.findAll()).thenReturn(actors);
        when(actorRepository.count()).thenReturn((long) actors.size());
    }

    @Test
    @DisplayName("getAll goi repository mot lan cho nhieu lan doc")
    void getAll_cachedAcrossCalls() {
        List<ActorResponse> first = service.getAll();
        List<ActorResponse> second = service.getAll();

        assertThat(first).hasSize(10);
        assertThat(first).extracting(ActorResponse::actorCode)
                .startsWith("SV_DE_02_1");
        assertThat(second).isSameAs(first);
        verify(actorRepository, times(1)).findAll();
    }

    @Test
    @DisplayName("getById tra dung actor va cache ket qua")
    void getById_cached() {
        Actor actor = actors.get(2);
        when(actorRepository.findByIdWithCodeSnippet(3)).thenReturn(Optional.of(actor));

        Optional<ActorResponse> first = service.getById(3);
        Optional<ActorResponse> second = service.getById(3);

        assertThat(first).isPresent();
        assertThat(first.get().actorId()).isEqualTo(3);
        assertThat(first.get().description())
                .isEqualTo(ExamFixture.get("de02-c3").title());
        assertThat(second).containsSame(first.get());
        verify(actorRepository, times(1)).findByIdWithCodeSnippet(3);
    }

    @Test
    @DisplayName("getById(null) tra rong va khong cham repository")
    void getById_null_returnsEmpty() {
        assertThat(service.getById(null)).isEmpty();
        verify(actorRepository, never()).findByIdWithCodeSnippet(anyInt());
    }

    @Test
    @DisplayName("getPage tra dung khoang phan tu cua trang")
    void getPage_returnsExpectedSlice() {
        PageResponse<ActorResponse> page = service.getPage(1, 4);

        assertThat(page.items()).hasSize(4);
        assertThat(page.items()).extracting(ActorResponse::actorId)
                .containsExactly(5, 6, 7, 8);
        assertThat(page.items()).extracting(ActorResponse::description)
                .containsExactly(
                        ExamFixture.get("de02-c5").title(),
                        ExamFixture.get("de03-c1").title(),
                        ExamFixture.get("de03-c2").title(),
                        ExamFixture.get("de03-c3").title()
                );
        assertThat(page.page()).isEqualTo(1);
        assertThat(page.size()).isEqualTo(4);
        assertThat(page.totalItems()).isEqualTo(10);
        assertThat(page.totalPages()).isEqualTo(3);
        assertThat(page.hasNext()).isTrue();
    }

    @Test
    @DisplayName("getPage trang cuoi chi con phan du")
    void getPage_lastPagePartial() {
        PageResponse<ActorResponse> page = service.getPage(2, 4);

        assertThat(page.items()).hasSize(2);
        assertThat(page.items()).extracting(ActorResponse::actorId)
                .containsExactly(9, 10);
        assertThat(page.hasNext()).isFalse();
    }

    @Test
    @DisplayName("getPage vuot pham vi tra rong va khong tai toan bo danh sach")
    void getPage_outOfRange_avoidsFullLoad() {
        PageResponse<ActorResponse> page = service.getPage(5, 4);

        assertThat(page.items()).isEmpty();
        assertThat(page.totalItems()).isEqualTo(10);
        verify(actorRepository, never()).findAll();
    }

    @Test
    @DisplayName("getPage chuan hoa size ve khoang 1..500")
    void getPage_sizeClamped() {
        PageResponse<ActorResponse> zero = service.getPage(0, 0);
        PageResponse<ActorResponse> huge = service.getPage(0, 9_999);

        assertThat(zero.size()).isEqualTo(1);
        assertThat(zero.items()).hasSize(1);
        assertThat(huge.size()).isEqualTo(500);
        assertThat(huge.items()).hasSize(10);
        assertThat(huge.totalPages()).isEqualTo(1);
    }

    @Test
    @DisplayName("getPage voi page am duoc coi la trang 0")
    void getPage_negativePageTreatedAsZero() {
        PageResponse<ActorResponse> page = service.getPage(-3, 3);

        assertThat(page.page()).isZero();
        assertThat(page.items()).extracting(ActorResponse::actorId)
                .containsExactly(1, 2, 3);
    }

    @Test
    @DisplayName("updateActorType lam moi cache actor")
    void updateActorType_invalidatesCache() {
        service.getAll();
        service.getAll();
        verify(actorRepository, times(1)).findAll();

        when(actorRepository.findById(2)).thenReturn(Optional.of(actors.get(1)));
        when(actorRepository.update(any(Actor.class))).thenAnswer(invocation -> invocation.getArgument(0));

        Optional<ActorResponse> updated = service.updateActorType(2, ActorType.ai);

        assertThat(updated).isPresent();
        assertThat(updated.get().actorType()).isEqualTo("ai");
        assertThat(cache.stats().invalidations()).isGreaterThanOrEqualTo(1);

        service.getAll();
        verify(actorRepository, times(2)).findAll();
    }

    @Test
    @DisplayName("updateActorType voi id khong ton tai tra rong")
    void updateActorType_unknownId_returnsEmpty() {
        when(actorRepository.findById(999)).thenReturn(Optional.empty());

        assertThat(service.updateActorType(999, ActorType.ai)).isEmpty();
        verify(actorRepository, never()).update(any(Actor.class));
    }

    @Test
    @DisplayName("relabelByAssignment chi doi actor khop pattern ten file")
    void relabelByAssignment_updatesMatchingActors() {
        List<CodeSnippet> de02Snippets = new ArrayList<>();
        for (int i = 0; i < 5; i++) {
            de02Snippets.add(actors.get(i).getCodeSnippet());
        }
        when(codeSnippetRepository.findByAssignmentId("DE_02")).thenReturn(de02Snippets);
        when(actorRepository.update(any(Actor.class))).thenAnswer(invocation -> invocation.getArgument(0));

        int updated = service.relabelByAssignment("DE_02", "cau1_*", ActorType.ai);

        assertThat(updated).isEqualTo(1);
        assertThat(actors.get(0).getActorType()).isEqualTo(ActorType.ai);
        assertThat(actors.get(1).getActorType()).isEqualTo(ActorType.human);
        verify(actorRepository, times(1)).update(actors.get(0));
        assertThat(cache.stats().invalidations()).isGreaterThanOrEqualTo(1);
    }

    @Test
    @DisplayName("relabelByAssignment voi assignment rong tra 0")
    void relabelByAssignment_invalidInput_returnsZero() {
        assertThat(service.relabelByAssignment(" ", "cau1_*", ActorType.ai)).isZero();
        verifyNoInteractions(codeSnippetRepository);
    }

    private static Actor actor(int actorId, ExamFixture.Problem problem, ActorType type, LocalDateTime createdAt) {
        CodeSnippet snippet = new CodeSnippet();
        snippet.setCodeId(1_000 + actorId);
        snippet.setFileName(problem.fileName());
        snippet.setAssignmentId(problem.assignmentId());
        snippet.setLanguage("cpp");
        snippet.setRawContent(problem.code());
        snippet.setNormalizedContent(problem.code());

        Actor actor = new Actor();
        actor.setActorId(actorId);
        actor.setActorCode("SV_" + problem.assignmentId() + "_" + actorId);
        actor.setActorType(type);
        actor.setDescription(problem.title());
        actor.setIsActive(true);
        actor.setCodeSnippet(snippet);
        actor.setCreatedAt(createdAt);
        actor.setUpdatedAt(createdAt);
        // Lien ket hai chieu giong du lieu that trong DB (snippet -> actor).
        snippet.setActor(actor);
        return actor;
    }
}
