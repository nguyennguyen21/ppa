package makko.dev.application.usecase.snippet;

import makko.dev.application.dto.request.UploadCodeFileRequest;
import makko.dev.application.dto.response.BatchUploadResponse;
import makko.dev.application.service.cache.TtlCache;
import makko.dev.application.service.language.LanguageDetectionService;
import makko.dev.domain.entity.Actor;
import makko.dev.domain.entity.CodeSnippet;
import makko.dev.domain.enums.DetectionMethod;
import makko.dev.domain.repository.ActorRepository;
import makko.dev.domain.repository.CodeSnippetRepository;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.TransactionStatus;
import org.springframework.transaction.support.SimpleTransactionStatus;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class UploadCodeFileUseCaseTest {

    @Test
    void rejectQuaNhieuFileTrongMotRequest() throws Exception {
        CodeSnippetRepository snippetRepo = mock(CodeSnippetRepository.class);
        ActorRepository actorRepo = mock(ActorRepository.class);
        LanguageDetectionService languageService = mock(LanguageDetectionService.class);
        TtlCache cache = mock(TtlCache.class);

        UploadCodeFileUseCase useCase = new UploadCodeFileUseCase(
                snippetRepo, actorRepo, languageService, cache, new RecordingTxManager());

        List<MultipartFile> files = new java.util.ArrayList<>();
        for (int i = 0; i < 101; i++) {
            files.add(file("SV_" + i + ".java", "class A{}"));
        }
        UploadCodeFileRequest request = new UploadCodeFileRequest(
                files, null, "AS_TEST", "SB_TEST", "java", null, "human", false);

        assertThatThrownBy(() -> useCase.execute(request))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Too many files");
    }

    @Test
    void rejectTongDungLuongUploadVuotGioiHan() throws Exception {
        CodeSnippetRepository snippetRepo = mock(CodeSnippetRepository.class);
        ActorRepository actorRepo = mock(ActorRepository.class);
        LanguageDetectionService languageService = mock(LanguageDetectionService.class);
        TtlCache cache = mock(TtlCache.class);

        UploadCodeFileUseCase useCase = new UploadCodeFileUseCase(
                snippetRepo, actorRepo, languageService, cache, new RecordingTxManager());

        MultipartFile big = mock(MultipartFile.class);
        when(big.isEmpty()).thenReturn(false);
        when(big.getOriginalFilename()).thenReturn("SV_BIG.java");
        when(big.getSize()).thenReturn(56L * 1024 * 1024);

        UploadCodeFileRequest request = new UploadCodeFileRequest(
                List.of(big), null, "AS_TEST", "SB_TEST", "java", null, "human", false);

        assertThatThrownBy(() -> useCase.execute(request))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Total upload size exceeds limit");
    }

    @Test
    void motFileLoiKhongRollbackCacFileDaLuu() throws Exception {
        CodeSnippetRepository snippetRepo = mock(CodeSnippetRepository.class);
        ActorRepository actorRepo = mock(ActorRepository.class);
        LanguageDetectionService languageService = mock(LanguageDetectionService.class);
        TtlCache cache = mock(TtlCache.class);

        when(languageService.detect(any(), any(), any()))
                .thenReturn(new LanguageDetectionService.LanguageDetectionResult(
                        "java", new BigDecimal("0.9"), DetectionMethod.extension));

        when(actorRepo.save(any(Actor.class))).thenAnswer(inv -> {
            Actor actor = inv.getArgument(0);
            actor.setActorId(10);
            return actor;
        });
        when(actorRepo.update(any(Actor.class))).thenAnswer(inv -> inv.getArgument(0));

        AtomicInteger snippetSaves = new AtomicInteger();
        when(snippetRepo.save(any(CodeSnippet.class))).thenAnswer(inv -> {
            // File thu hai loi DB -> transaction cua rieng no phai rollback,
            // file thu nhat da commit truoc do phai duoc giu nguyen.
            if (snippetSaves.incrementAndGet() == 2) {
                throw new RuntimeException("DB error on second file");
            }
            CodeSnippet snippet = inv.getArgument(0);
            snippet.setCodeId(1);
            return snippet;
        });

        RecordingTxManager tx = new RecordingTxManager();
        UploadCodeFileUseCase useCase = new UploadCodeFileUseCase(
                snippetRepo, actorRepo, languageService, cache, tx);

        UploadCodeFileRequest request = new UploadCodeFileRequest(
                List.of(file("SV_A.java", "class A {}"), file("SV_B.java", "class B {}")),
                null, "AS_TEST", "SB_TEST", "java", null, "human", false);

        BatchUploadResponse response = useCase.execute(request);

        assertThat(response.totalFiles()).isEqualTo(2);
        assertThat(response.successCount()).isEqualTo(1);
        assertThat(response.failedCount()).isEqualTo(1);
        assertThat(response.results())
                .extracting(BatchUploadResponse.UploadResult::status)
                .containsExactly("SUCCESS", "FAILED");
        // Moi file mot transaction: 2 begin, 1 commit (file 1), 1 rollback (file 2).
        assertThat(tx.begins.get()).isEqualTo(2);
        assertThat(tx.commits.get()).isEqualTo(1);
        assertThat(tx.rollbacks.get()).isEqualTo(1);
    }

    private static MultipartFile file(String name, String content) throws Exception {
        MultipartFile file = mock(MultipartFile.class);
        when(file.isEmpty()).thenReturn(false);
        when(file.getOriginalFilename()).thenReturn(name);
        when(file.getSize()).thenReturn((long) content.length());
        when(file.getBytes()).thenReturn(content.getBytes(StandardCharsets.UTF_8));
        return file;
    }

    private static final class RecordingTxManager implements PlatformTransactionManager {
        final AtomicInteger begins = new AtomicInteger();
        final AtomicInteger commits = new AtomicInteger();
        final AtomicInteger rollbacks = new AtomicInteger();

        @Override
        public TransactionStatus getTransaction(TransactionDefinition definition) {
            begins.incrementAndGet();
            return new SimpleTransactionStatus();
        }

        @Override
        public void commit(TransactionStatus status) {
            commits.incrementAndGet();
        }

        @Override
        public void rollback(TransactionStatus status) {
            rollbacks.incrementAndGet();
        }
    }
}
