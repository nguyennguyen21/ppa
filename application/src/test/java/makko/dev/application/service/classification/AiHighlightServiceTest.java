package makko.dev.application.service.classification;

import makko.dev.application.dto.response.AiHighlightResponse;
import makko.dev.application.service.classification.AiOriginClassificationService;
import makko.dev.application.support.ExamFixture;
import makko.dev.application.service.snippet.analysis.SnippetMetricsService;
import makko.dev.domain.entity.CodeSnippet;
import makko.dev.domain.repository.CodeOriginClassificationRepository;
import makko.dev.domain.repository.CodeSnippetRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * Unit tests cho batch highlight {@link AiHighlightService#highlightSnippets}.
 *
 * <p>Du lieu test la 10 snippet tuong ung 10 bai C++ cua De 2 + De 3; id
 * snippet duoc danh tu 101 (De 2 cau 1) den 110 (De 3 cau 5).</p>
 */
class AiHighlightServiceTest {

    private static final int DE02_C1 = 101;

    private AiLineDetectionService aiLineDetectionService;
    private CodeSnippetRepository codeSnippetRepository;
    private CodeOriginClassificationRepository originRepo;
    private AiOriginClassificationService aiOriginClassificationService;
    private AiOriginLlmJudgeService aiOriginLlmJudgeService;
    private SnippetMetricsService snippetMetricsService;
    private AiHighlightService service;

    private Map<Integer, CodeSnippet> snippets;

    @BeforeEach
    void setUp() {
        aiLineDetectionService = mock(AiLineDetectionService.class);
        codeSnippetRepository = mock(CodeSnippetRepository.class);
        originRepo = mock(CodeOriginClassificationRepository.class);
        aiOriginClassificationService = mock(AiOriginClassificationService.class);
        aiOriginLlmJudgeService = mock(AiOriginLlmJudgeService.class);
        snippetMetricsService = mock(SnippetMetricsService.class);

        service = new AiHighlightService(
                aiLineDetectionService,
                codeSnippetRepository,
                originRepo,
                aiOriginClassificationService,
                aiOriginLlmJudgeService,
                snippetMetricsService
        );

        snippets = new LinkedHashMap<>();
        int codeId = DE02_C1;
        for (ExamFixture.Problem problem : ExamFixture.all()) {
            snippets.put(codeId, snippet(codeId, problem));
            codeId = codeId + 1;
        }
        snippets.put(900, snippet(900, ExamFixture.get("de02-c1")));
        snippets.get(900).setRawContent("   ");
        snippets.get(900).setNormalizedContent("   ");

        when(codeSnippetRepository.findById(anyInt()))
                .thenAnswer(invocation -> Optional.ofNullable(snippets.get(invocation.getArgument(0))));
        when(originRepo.findLatestByCodeSnippetId(anyInt())).thenReturn(Optional.empty());
        when(aiOriginClassificationService.classifyAndSaveById(anyInt())).thenReturn(Optional.empty());
        when(aiOriginLlmJudgeService.isEnabled()).thenReturn(false);
        when(aiLineDetectionService.detectSuspiciousLines(anyString(), anyString(), anyDouble()))
                .thenReturn(List.of());
        when(aiLineDetectionService.detectSuspiciousLines(anyString(), anyString(), anyDouble(), anyDouble()))
                .thenReturn(List.of());
        when(aiLineDetectionService.scoreSnippet(anyString(), anyString())).thenReturn(0.25);
        when(aiLineDetectionService.scoreSnippet(anyString(), anyString(), anyDouble())).thenReturn(0.25);
        when(aiLineDetectionService.isModelBased()).thenReturn(false);
    }

    @Test
    @DisplayName("Batch giu dung thu tu request va loai bo id trung")
    void highlightSnippets_preservesOrderAndDedupes() {
        List<AiHighlightResponse> responses = service.highlightSnippets(
                List.of(DE02_C1, DE02_C1 + 1, DE02_C1, DE02_C1 + 2), 0.5);

        assertThat(responses).extracting(AiHighlightResponse::codeId)
                .containsExactly(DE02_C1, DE02_C1 + 1, DE02_C1 + 2);
    }

    @Test
    @DisplayName("Batch bo qua id null va id khong ton tai")
    void highlightSnippets_skipsNullAndUnknownIds() {
        List<AiHighlightResponse> responses = service.highlightSnippets(
                Arrays.asList(null, 999, DE02_C1), 0.5);

        assertThat(responses).extracting(AiHighlightResponse::codeId)
                .containsExactly(DE02_C1);
        verify(codeSnippetRepository).findById(999);
    }

    @Test
    @DisplayName("Mot snippet loi khong lam hong ca batch")
    void highlightSnippets_oneFailureDoesNotBreakBatch() {
        when(codeSnippetRepository.findById(DE02_C1 + 1))
                .thenThrow(new IllegalStateException("simulated DB failure"));

        List<AiHighlightResponse> responses = service.highlightSnippets(
                List.of(DE02_C1, DE02_C1 + 1, DE02_C1 + 2), 0.5);

        assertThat(responses).extracting(AiHighlightResponse::codeId)
                .containsExactly(DE02_C1, DE02_C1 + 2);
    }

    @Test
    @DisplayName("Batch rong hoac null tra danh sach rong, khong cham DB")
    void highlightSnippets_emptyOrNull() {
        assertThat(service.highlightSnippets(List.of(), 0.5)).isEmpty();
        assertThat(service.highlightSnippets(null, 0.5)).isEmpty();
        verifyNoInteractions(codeSnippetRepository);
    }

    @Test
    @DisplayName("highlightSnippet tinh dung so dong va diem heuristic")
    void highlightSnippet_mapsExamSource() {
        ExamFixture.Problem problem = ExamFixture.get("de02-c1");

        AiHighlightResponse response = service.highlightSnippet(DE02_C1, 0.5);

        assertThat(response).isNotNull();
        assertThat(response.codeId()).isEqualTo(DE02_C1);
        assertThat(response.totalLines()).isEqualTo(problem.lineCount());
        assertThat(response.heuristicScore()).isEqualTo(0.25);
        assertThat(response.overallPrediction()).isEqualTo("unknown");
        assertThat(response.originSource()).isEqualTo("model");
        assertThat(response.lineModelUsed()).isFalse();
        assertThat(response.suspiciousLineCount()).isZero();
        verify(aiLineDetectionService).scoreSnippet(problem.code(), "cpp", 0.0);
    }

    @Test
    @DisplayName("highlightSnippet anh xa dung cac dong nghi van")
    void highlightSnippet_mapsSuspiciousLines() {
        when(aiLineDetectionService.detectSuspiciousLines(anyString(), eq("cpp"), eq(0.5), anyDouble()))
                .thenReturn(List.of(
                        new AiLineDetectionService.LineSuspicion(
                                12, 0.93, "AI phrasing", "    std::cout << current->data;"),
                        new AiLineDetectionService.LineSuspicion(
                                20, 0.71, "comment pattern", "    // TODO: optimize")
                ));

        AiHighlightResponse response = service.highlightSnippet(DE02_C1, 0.5);

        assertThat(response.suspiciousLineCount()).isEqualTo(2);
        assertThat(response.suspiciousLines()).extracting(AiHighlightResponse.LineSuspicion::lineNumber)
                .containsExactly(12, 20);
        assertThat(response.suspiciousLines()).extracting(AiHighlightResponse.LineSuspicion::score)
                .containsExactly(0.93, 0.71);
    }

    @Test
    @DisplayName("highlightSnippet voi id khong ton tai tra null")
    void highlightSnippet_unknownId() {
        assertThat(service.highlightSnippet(999, 0.5)).isNull();
        verify(aiLineDetectionService, never()).scoreSnippet(anyString(), anyString(), anyDouble());
    }

    @Test
    @DisplayName("highlightSnippet voi noi dung rong tra null")
    void highlightSnippet_blankCode() {
        assertThat(service.highlightSnippet(900, 0.5)).isNull();
    }

    @Test
    @DisplayName("Batch chuyen threshold xuong tung snippet")
    void highlightSnippets_forwardsThreshold() {
        service.highlightSnippets(List.of(DE02_C1, DE02_C1 + 1), 0.7);

        verify(aiLineDetectionService, org.mockito.Mockito.times(2))
                .detectSuspiciousLines(anyString(), eq("cpp"), eq(0.7), anyDouble());
    }

    @Test
    @DisplayName("Batch 10 bai tra du 10 ket qua, khong trung")
    void highlightSnippets_allTenExamProblems() {
        List<Integer> ids = new ArrayList<>();
        for (int i = 0; i < 10; i++) {
            ids.add(DE02_C1 + i);
        }

        List<AiHighlightResponse> responses = service.highlightSnippets(ids, 0.5);

        assertThat(responses).hasSize(10);
        assertThat(responses).extracting(AiHighlightResponse::codeId)
                .containsExactlyElementsOf(ids);
    }

    private static CodeSnippet snippet(int codeId, ExamFixture.Problem problem) {
        CodeSnippet snippet = new CodeSnippet();
        snippet.setCodeId(codeId);
        snippet.setFileName(problem.fileName());
        snippet.setAssignmentId(problem.assignmentId());
        snippet.setLanguage("cpp");
        snippet.setRawContent(problem.code());
        snippet.setNormalizedContent(problem.code());
        return snippet;
    }
}
