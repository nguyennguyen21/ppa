package makko.dev.presentation.controller;

import makko.dev.application.dto.response.AnalysisJobResponse;
import makko.dev.application.service.job.AnalysisJobService;
import makko.dev.domain.enums.AnalysisJobStatus;
import makko.dev.domain.enums.AnalysisJobType;
import makko.dev.presentation.sse.AnalysisJobSseRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * MockMvc tests cho {@link AnalysisJobController}.
 *
 * <p>Kiem tra hop dong HTTP cua job bat dong bo: 202 + Location khi nhan job,
 * 400 khi request sai, 404 khi job khong ton tai.</p>
 */
class AnalysisJobControllerTest {

    private AnalysisJobService jobService;
    private AnalysisJobSseRegistry sseRegistry;
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        jobService = mock(AnalysisJobService.class);
        sseRegistry = mock(AnalysisJobSseRegistry.class);
        mvc = MockMvcBuilders
                .standaloneSetup(new AnalysisJobController(jobService, sseRegistry))
                .build();
    }

    @Test
    @DisplayName("POST hop le tra 202 kem Location va jobId")
    void submit_accepted() throws Exception {
        AnalysisJobResponse response = response("job-de02", "DE_02", AnalysisJobStatus.QUEUED, false);
        when(jobService.submit(any())).thenReturn(response);

        mvc.perform(post("/api/v1/jobs/analysis")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"assignmentId\":\"DE_02\",\"type\":\"SIMILARITY\",\"threshold\":0.4}"))
                .andExpect(status().isAccepted())
                .andExpect(header().string("Location", "/api/v1/jobs/analysis/job-de02"))
                .andExpect(jsonPath("$.jobId").value("job-de02"))
                .andExpect(jsonPath("$.assignmentId").value("DE_02"))
                .andExpect(jsonPath("$.status").value("QUEUED"))
                .andExpect(jsonPath("$.terminal").value(false));

        verify(jobService).submit(any());
    }

    @Test
    @DisplayName("POST sai du lieu tra 400")
    void submit_badRequest() throws Exception {
        when(jobService.submit(any()))
                .thenThrow(new IllegalArgumentException("assignmentId must not be blank"));

        mvc.perform(post("/api/v1/jobs/analysis")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"assignmentId\":\"\",\"type\":\"SIMILARITY\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("GET job da xong tra 200 kem result")
    void get_completed() throws Exception {
        AnalysisJobResponse response = new AnalysisJobResponse(
                "job-de03", "DE_03", AnalysisJobType.SIMILARITY, AnalysisJobStatus.COMPLETED,
                1, null, java.util.Map.of("assignmentId", "DE_03"), null,
                LocalDateTime.of(2026, 11, 14, 9, 0),
                LocalDateTime.of(2026, 11, 14, 9, 1),
                LocalDateTime.of(2026, 11, 14, 9, 2),
                true
        );
        when(jobService.get("job-de03")).thenReturn(Optional.of(response));

        mvc.perform(get("/api/v1/jobs/analysis/job-de03"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("COMPLETED"))
                .andExpect(jsonPath("$.terminal").value(true))
                .andExpect(jsonPath("$.result.assignmentId").value("DE_03"));
    }

    @Test
    @DisplayName("GET job khong ton tai tra 404")
    void get_notFound() throws Exception {
        when(jobService.get("missing")).thenReturn(Optional.empty());

        mvc.perform(get("/api/v1/jobs/analysis/missing"))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("GET danh sach job tra 200 va chuyen limit xuong service")
    void recent_ok() throws Exception {
        when(jobService.recent(5)).thenReturn(List.of(
                response("job-de02", "DE_02", AnalysisJobStatus.COMPLETED, true)
        ));

        mvc.perform(get("/api/v1/jobs/analysis").param("limit", "5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].jobId").value("job-de02"));

        verify(jobService).recent(5);
    }

    @Test
    @DisplayName("SSE cua job khong ton tai tra 404 va khong mo emitter")
    void events_notFound() throws Exception {
        when(jobService.get("missing")).thenReturn(Optional.empty());

        mvc.perform(get("/api/v1/jobs/analysis/missing/events"))
                .andExpect(status().isNotFound());

        verify(sseRegistry, never()).open(anyString(), any());
    }

    private static AnalysisJobResponse response(String jobId,
                                                String assignmentId,
                                                AnalysisJobStatus status,
                                                boolean terminal) {
        return new AnalysisJobResponse(
                jobId,
                assignmentId,
                AnalysisJobType.SIMILARITY,
                status,
                0,
                null,
                null,
                null,
                LocalDateTime.of(2026, 11, 14, 9, 0),
                null,
                null,
                terminal
        );
    }
}
