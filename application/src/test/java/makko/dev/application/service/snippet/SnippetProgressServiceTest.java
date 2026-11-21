package makko.dev.application.service.snippet;

import makko.dev.application.dto.response.SimilarityCalculationResponse;
import makko.dev.application.dto.response.SnippetProgressResponse;
import makko.dev.domain.entity.CodeSnippet;
import makko.dev.domain.entity.SimilarityResult;
import makko.dev.domain.enums.MethodType;
import makko.dev.domain.enums.SnippetStatus;
import makko.dev.domain.repository.CodeSnippetRepository;
import makko.dev.domain.repository.SimilarityResultRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Kiem tra anh chup tien trinh dung cho SSE: chi doc du lieu da luu, khong tinh lai.
 */
class SnippetProgressServiceTest {

    private static final String ASSIGNMENT = "ASSIGNMENT_TEST";

    private CodeSnippetRepository snippetRepository;
    private SimilarityResultRepository similarityResultRepository;
    private SnippetProgressService service;

    @BeforeEach
    void setUp() {
        snippetRepository = mock(CodeSnippetRepository.class);
        similarityResultRepository = mock(SimilarityResultRepository.class);
        service = new SnippetProgressService(snippetRepository, similarityResultRepository, null);
    }

    @Test
    void snapshotBuildsPairsAndKeepsPendingSnippetsVisible() {
        CodeSnippet first = snippet(1, "a.cpp", SnippetStatus.processed, "An");
        CodeSnippet second = snippet(2, "b.cpp", SnippetStatus.processed, "Binh");
        CodeSnippet third = snippet(3, "c.cpp", SnippetStatus.pending, "Chi");

        when(snippetRepository.findByAssignmentId(ASSIGNMENT)).thenReturn(List.of(first, second, third));
        when(similarityResultRepository.findByAssignmentId(ASSIGNMENT))
                .thenReturn(List.of(pair(first, second, "0.3416", "NONE")));

        SnippetProgressResponse snapshot = service.snapshot(ASSIGNMENT, true);

        assertThat(snapshot.total()).isEqualTo(3);
        assertThat(snapshot.processed()).isEqualTo(2);
        assertThat(snapshot.pending()).isEqualTo(1);
        assertThat(snapshot.failed()).isZero();
        // Con snippet pending => chua duoc bao done du allowDone = true.
        assertThat(snapshot.done()).isFalse();
        assertThat(snapshot.snippets()).hasSize(3);
        assertThat(snapshot.pairs()).hasSize(1);

        SimilarityCalculationResponse.SimilarityPair pair = snapshot.pairs().get(0);
        assertThat(pair.snippetId1()).isEqualTo(1);
        assertThat(pair.snippetId2()).isEqualTo(2);
        assertThat(pair.studentName1()).isEqualTo("An");
        assertThat(pair.severity()).isEqualTo("NONE");
        assertThat(pair.overallSimilarity()).isEqualByComparingTo("0.3416");
        assertThat(pair.winnowingSimilarity()).isEqualByComparingTo("0.31");
        assertThat(pair.matchingSegmentsCount()).isEqualTo(4);

        // Diem/muc do cao nhat duoc gan cho ca hai snippet cua cap.
        assertThat(item(snapshot, 1).similarity()).isEqualByComparingTo("0.3416");
        assertThat(item(snapshot, 2).severity()).isEqualTo("NONE");
        assertThat(item(snapshot, 3).similarity()).isEqualByComparingTo("0");
        assertThat(item(snapshot, 3).status()).isEqualTo("pending");
    }

    @Test
    void snapshotReportsDoneWhenEverythingProcessed() {
        CodeSnippet first = snippet(1, "a.cpp", SnippetStatus.processed, "An");
        CodeSnippet second = snippet(2, "b.cpp", SnippetStatus.failed, "Binh");

        when(snippetRepository.findByAssignmentId(ASSIGNMENT)).thenReturn(List.of(first, second));
        when(similarityResultRepository.findByAssignmentId(ASSIGNMENT)).thenReturn(List.of());

        SnippetProgressResponse inProgress = service.snapshot(ASSIGNMENT, false);
        SnippetProgressResponse finished = service.snapshot(ASSIGNMENT, true);

        assertThat(inProgress.done()).isFalse();
        assertThat(finished.done()).isTrue();
        assertThat(finished.failed()).isEqualTo(1);
        assertThat(finished.pairs()).isEmpty();
    }

    @Test
    void snapshotIgnoresOtherMethodsAndKeepsBestResultPerPair() {
        CodeSnippet first = snippet(1, "a.cpp", SnippetStatus.processed, "An");
        CodeSnippet second = snippet(2, "b.cpp", SnippetStatus.processed, "Binh");

        SimilarityResult lower = pair(first, second, "0.2000", "LOW");
        SimilarityResult higher = pair(first, second, "0.7500", "HIGH");
        SimilarityResult otherMethod = pair(first, second, "0.9000", "CRITICAL");
        otherMethod.setMethodType(MethodType.TF_IDF);

        when(snippetRepository.findByAssignmentId(ASSIGNMENT)).thenReturn(List.of(first, second));
        when(similarityResultRepository.findByAssignmentId(ASSIGNMENT))
                .thenReturn(List.of(lower, otherMethod, higher));

        SnippetProgressResponse snapshot = service.snapshot(ASSIGNMENT, true);

        assertThat(snapshot.pairs()).hasSize(1);
        assertThat(snapshot.pairs().get(0).overallSimilarity()).isEqualByComparingTo("0.7500");
        assertThat(snapshot.pairs().get(0).severity()).isEqualTo("HIGH");
        assertThat(item(snapshot, 1).severity()).isEqualTo("HIGH");
    }

    @Test
    void snapshotIsEmptyForUnknownAssignment() {
        when(snippetRepository.findByAssignmentId("UNKNOWN")).thenReturn(List.of());

        SnippetProgressResponse snapshot = service.snapshot("UNKNOWN", true);

        assertThat(snapshot.total()).isZero();
        assertThat(snapshot.snippets()).isEmpty();
        assertThat(snapshot.pairs()).isEmpty();
    }

    @Test
    void toComparisonResponseUsesStoredPairsWithoutRecompute() {
        CodeSnippet first = snippet(1, "a.cpp", SnippetStatus.processed, "An");
        CodeSnippet second = snippet(2, "b.cpp", SnippetStatus.processed, "Binh");

        when(snippetRepository.findByAssignmentId(ASSIGNMENT)).thenReturn(List.of(first, second));
        when(similarityResultRepository.findByAssignmentId(ASSIGNMENT))
                .thenReturn(List.of(pair(first, second, "0.7500", "HIGH")));

        SnippetProgressResponse snapshot = service.snapshot(ASSIGNMENT, true);
        SimilarityCalculationResponse response = service.toComparisonResponse(snapshot);

        assertThat(response.success()).isTrue();
        assertThat(response.assignmentId()).isEqualTo(ASSIGNMENT);
        assertThat(response.totalComparisons()).isEqualTo(1);
        assertThat(response.plagiarismDetected()).isEqualTo(1);
        assertThat(response.pairs()).hasSize(1);
    }

    @Test
    void toComparisonResponseReportsFailureForEmptyAssignment() {
        when(snippetRepository.findByAssignmentId("UNKNOWN")).thenReturn(List.of());

        SnippetProgressResponse snapshot = service.snapshot("UNKNOWN", true);
        SimilarityCalculationResponse response = service.toComparisonResponse(snapshot);

        assertThat(response.success()).isFalse();
        assertThat(response.totalComparisons()).isZero();
        assertThat(response.pairs()).isEmpty();
    }

    private static CodeSnippet snippet(int codeId, String fileName, SnippetStatus status, String studentName) {
        CodeSnippet snippet = new CodeSnippet();
        snippet.setCodeId(codeId);
        snippet.setFileName(fileName);
        snippet.setStudentName(studentName);
        snippet.setStatus(status);
        snippet.setAssignmentId(ASSIGNMENT);
        return snippet;
    }

    private static SimilarityResult pair(CodeSnippet first, CodeSnippet second, String score, String severity) {
        SimilarityResult result = new SimilarityResult();
        result.setFirstSnippet(first);
        result.setSecondSnippet(second);
        result.setMethodType(MethodType.COMPOSITE);
        result.setSimScore(new BigDecimal(score));
        result.setDetailJson("{\"winnowing\":0.31,\"tfidf\":0.28,\"structural\":0.35,\"severity\":\""
                + severity + "\",\"matches\":4,\"fp1\":10,\"fp2\":12}");
        return result;
    }

    private static SnippetProgressResponse.SnippetProgressItem item(SnippetProgressResponse snapshot, int codeId) {
        return snapshot.snippets().stream()
                .filter(item -> item.codeId() == codeId)
                .findFirst()
                .orElseThrow();
    }
}
