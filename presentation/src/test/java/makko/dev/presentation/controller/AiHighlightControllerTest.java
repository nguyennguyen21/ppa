package makko.dev.presentation.controller;

import makko.dev.application.dto.response.AiHighlightResponse;
import makko.dev.application.service.classification.AiHighlightService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * MockMvc tests cho batch highlight {@link AiHighlightController}.
 *
 * <p>Batch 100 snippet (De 2 + De 3 nhan ban) truoc day phai goi 100 request;
 * endpoint moi gom ve 1 request va gioi han 200 id.</p>
 */
class AiHighlightControllerTest {

    private AiHighlightService aiHighlightService;
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        aiHighlightService = mock(AiHighlightService.class);
        mvc = MockMvcBuilders.standaloneSetup(new AiHighlightController(aiHighlightService)).build();
    }

    @Test
    @DisplayName("GET /ai/highlights tra nhieu ket qua trong mot request")
    void highlights_ok() throws Exception {
        when(aiHighlightService.highlightSnippets(eq(List.of(101, 102)), eq(0.5)))
                .thenReturn(List.of(highlight(101), highlight(102)));

        mvc.perform(get("/api/v1/ai/highlights").param("codeIds", "101,102"))
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", "max-age=15, public"))
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].codeId").value(101))
                .andExpect(jsonPath("$[1].codeId").value(102));

        verify(aiHighlightService).highlightSnippets(List.of(101, 102), 0.5);
    }

    @Test
    @DisplayName("codeIds rong tra 400 va khong goi service")
    void highlights_emptyIds() throws Exception {
        mvc.perform(get("/api/v1/ai/highlights").param("codeIds", " "))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(aiHighlightService);
    }

    @Test
    @DisplayName("Batch qua 200 id tra 400 de bao ve server")
    void highlights_tooManyIds() throws Exception {
        String tooMany = IntStream.rangeClosed(1, 201)
                .mapToObj(String::valueOf)
                .collect(Collectors.joining(","));

        mvc.perform(get("/api/v1/ai/highlights").param("codeIds", tooMany))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(aiHighlightService);
    }

    @Test
    @DisplayName("Batch dung 200 id van hop le")
    void highlights_exactlyMaxIds() throws Exception {
        List<Integer> ids = IntStream.rangeClosed(1, 200).boxed().collect(Collectors.toList());
        String param = ids.stream().map(String::valueOf).collect(Collectors.joining(","));
        when(aiHighlightService.highlightSnippets(anyList(), anyDouble())).thenReturn(List.of(highlight(1)));

        mvc.perform(get("/api/v1/ai/highlights").param("codeIds", param))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("Id khong phai so bi bo qua, cac id hop le van duoc xu ly")
    void highlights_ignoresInvalidToken() throws Exception {
        when(aiHighlightService.highlightSnippets(eq(List.of(101, 102)), eq(0.5)))
                .thenReturn(List.of(highlight(101), highlight(102)));

        mvc.perform(get("/api/v1/ai/highlights").param("codeIds", "101,abc, 102"))
                .andExpect(status().isOk());

        ArgumentCaptor<List<Integer>> captor = ArgumentCaptor.forClass(List.class);
        verify(aiHighlightService).highlightSnippets(captor.capture(), eq(0.5));
        assertThat(captor.getValue()).containsExactly(101, 102);
    }

    @Test
    @DisplayName("Threshold tuy chinh duoc chuyen xuong service")
    void highlights_customThreshold() throws Exception {
        when(aiHighlightService.highlightSnippets(eq(List.of(101)), eq(0.7)))
                .thenReturn(List.of(highlight(101)));

        mvc.perform(get("/api/v1/ai/highlights")
                        .param("codeIds", "101")
                        .param("threshold", "0.7"))
                .andExpect(status().isOk());

        verify(aiHighlightService).highlightSnippets(List.of(101), 0.7);
    }

    @Test
    @DisplayName("Highlight tung snippet khong ton tai tra 404")
    void highlightSnippet_notFound() throws Exception {
        when(aiHighlightService.highlightSnippet(999, 0.5)).thenReturn(null);

        mvc.perform(get("/api/v1/ai/snippets/999/highlight"))
                .andExpect(status().isNotFound());

        verify(aiHighlightService, never()).highlightSnippets(anyList(), anyDouble());
    }

    @Test
    @DisplayName("Highlight tung snippet tra 200 kem Cache-Control")
    void highlightSnippet_ok() throws Exception {
        when(aiHighlightService.highlightSnippet(101, 0.5)).thenReturn(highlight(101));

        mvc.perform(get("/api/v1/ai/snippets/101/highlight"))
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", "max-age=15, public"))
                .andExpect(jsonPath("$.codeId").value(101));
    }

    private static AiHighlightResponse highlight(int codeId) {
        return new AiHighlightResponse(
                codeId,
                "human",
                0.91,
                0.25,
                30,
                0,
                new ArrayList<>(),
                "stored",
                0.09,
                "rf-v1",
                false,
                false
        );
    }
}
