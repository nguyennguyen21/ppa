package makko.dev.presentation.controller;

import makko.dev.application.dto.response.ActorResponse;
import makko.dev.application.dto.response.PageResponse;
import makko.dev.application.service.actor.ActorService;
import makko.dev.domain.enums.ActorType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * MockMvc tests cho {@link ActorController}: endpoint phan trang bo sung va
 * header cache HTTP.
 */
class ActorControllerTest {

    // Du lieu actor co the chua thong tin sinh vien nen controller dung no-store
    // (xem ActorController.READ_CACHE); test phai bam theo hanh vi bao mat nay.
    private static final String CACHE_CONTROL = "no-store";

    private ActorService actorService;
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        actorService = mock(ActorService.class);
        mvc = MockMvcBuilders.standaloneSetup(new ActorController(actorService)).build();
    }

    @Test
    @DisplayName("GET /actors/page tra 200, metadata dung va Cache-Control no-store")
    void getPage_ok() throws Exception {
        List<ActorResponse> items = List.of(
                actor(1, "SV_DE_02_1", "cau1_push.cpp"),
                actor(2, "SV_DE_02_2", "cau2_symmetric_center.cpp")
        );
        when(actorService.getPage(0, 20)).thenReturn(PageResponse.of(items, 0, 20, 2));

        mvc.perform(get("/api/v1/actors/page"))
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", CACHE_CONTROL))
                .andExpect(jsonPath("$.items.length()").value(2))
                .andExpect(jsonPath("$.items[0].actorCode").value("SV_DE_02_1"))
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(20))
                .andExpect(jsonPath("$.totalItems").value(2))
                .andExpect(jsonPath("$.totalPages").value(1))
                .andExpect(jsonPath("$.hasNext").value(false));

        verify(actorService).getPage(0, 20);
    }

    @Test
    @DisplayName("GET /actors/page chuyen page/size tu query string")
    void getPage_withParams() throws Exception {
        when(actorService.getPage(1, 3))
                .thenReturn(PageResponse.of(List.of(actor(4, "SV_DE_04", "cau4")), 1, 3, 10));

        mvc.perform(get("/api/v1/actors/page").param("page", "1").param("size", "3"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page").value(1))
                .andExpect(jsonPath("$.size").value(3))
                .andExpect(jsonPath("$.hasNext").value(true));

        verify(actorService).getPage(1, 3);
    }

    @Test
    @DisplayName("GET /actors van tra full list kem Cache-Control")
    void getAll_ok() throws Exception {
        when(actorService.getAll()).thenReturn(List.of(
                actor(1, "SV_DE_02_1", "cau1_push.cpp"),
                actor(2, "SV_DE_03_1", "cau1_binary_search.cpp")
        ));

        mvc.perform(get("/api/v1/actors"))
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", CACHE_CONTROL))
                .andExpect(jsonPath("$.length()").value(2));
    }

    @Test
    @DisplayName("GET /actors/{id} tra 200 kem Cache-Control")
    void getById_ok() throws Exception {
        when(actorService.getById(1)).thenReturn(Optional.of(actor(1, "SV_DE_02_1", "cau1_push.cpp")));

        mvc.perform(get("/api/v1/actors/1"))
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", CACHE_CONTROL))
                .andExpect(jsonPath("$.actorId").value(1))
                .andExpect(jsonPath("$.actorCode").value("SV_DE_02_1"));
    }

    @Test
    @DisplayName("GET /actors/{id} khong ton tai tra 404")
    void getById_notFound() throws Exception {
        when(actorService.getById(999)).thenReturn(Optional.empty());

        mvc.perform(get("/api/v1/actors/999"))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("PATCH /actors/{id}/type cap nhat nhan")
    void patchType_ok() throws Exception {
        when(actorService.updateActorType(1, ActorType.ai))
                .thenReturn(Optional.of(new ActorResponse(
                        1, "SV_DE_02_1", "ai", "cau1_push.cpp", true, 1001, null, null)));

        mvc.perform(patch("/api/v1/actors/1/type").param("actorType", "ai"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.actorType").value("ai"));
    }

    @Test
    @DisplayName("PATCH voi actorType sai tra 400")
    void patchType_invalid() throws Exception {
        mvc.perform(patch("/api/v1/actors/1/type").param("actorType", "bot"))
                .andExpect(status().isBadRequest());

        verify(actorService, never()).updateActorType(anyInt(), eq(ActorType.ai));
    }

    @Test
    @DisplayName("PATCH actor khong ton tai tra 404")
    void patchType_notFound() throws Exception {
        when(actorService.updateActorType(999, ActorType.ai)).thenReturn(Optional.empty());

        mvc.perform(patch("/api/v1/actors/999/type").param("actorType", "ai"))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("POST /actors/relabel tra so actor da cap nhat")
    void relabel_ok() throws Exception {
        when(actorService.relabelByAssignment("DE_02", "cau1_*", ActorType.ai)).thenReturn(1);

        mvc.perform(post("/api/v1/actors/relabel")
                        .param("assignmentId", "DE_02")
                        .param("fileNamePattern", "cau1_*")
                        .param("actorType", "ai"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.assignmentId").value("DE_02"))
                .andExpect(jsonPath("$.fileNamePattern").value("cau1_*"))
                .andExpect(jsonPath("$.actorType").value("ai"))
                .andExpect(jsonPath("$.updatedActors").value(1));
    }

    @Test
    @DisplayName("POST /actors/relabel voi actorType sai tra 400")
    void relabel_invalidType() throws Exception {
        mvc.perform(post("/api/v1/actors/relabel")
                        .param("assignmentId", "DE_02")
                        .param("actorType", "bot"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").exists());
    }

    private static ActorResponse actor(int id, String code, String description) {
        return new ActorResponse(id, code, "human", description, true, 1000 + id, null, null);
    }
}
