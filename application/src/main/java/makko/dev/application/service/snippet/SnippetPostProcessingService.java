package makko.dev.application.service.snippet;

import makko.dev.application.service.snippet.SnippetClassificationService;
import makko.dev.application.service.detection.CodeSimilarityDetectionService;
import makko.dev.application.service.snippet.SnippetProgressService;
import makko.dev.application.service.snippet.SnippetSimilarityAnalysisService;
import makko.dev.application.usecase.detection.DetectTokenClonesUseCase;
import jakarta.annotation.PreDestroy;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Quan ly cac buoc hau xu ly chay sau khi transaction xu ly snippet commit.
 *
 * <p>Bao gom: nhan dien thuat toan bang LLM, phan loai AI/Human, token-clone
 * detection O(n^2) tren luong nen, va refresh TF-IDF vector. Logic va thu tu
 * xu ly giu nguyen 100% so voi ban goc trong orchestrator.</p>
 */
@Service
public class SnippetPostProcessingService {

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(SnippetPostProcessingService.class);

    private final ExecutorService postProcessor = Executors.newSingleThreadExecutor(runnable -> {
        Thread thread = new Thread(runnable, "ppa-snippet-post-processor");
        thread.setDaemon(true);
        return thread;
    });

    private final ExecutorService cloneDetector = Executors.newSingleThreadExecutor(runnable -> {
        Thread thread = new Thread(runnable, "ppa-clone-detector");
        thread.setDaemon(true);
        return thread;
    });

    /** Cac assignment da co token-clone detection trong hang doi/chay de khong chay trung. */
    private final Set<String> cloneQueued = ConcurrentHashMap.newKeySet();

    private final SnippetClassificationService snippetClassificationService;
    private final SnippetProgressService snippetProgressService;
    private final DetectTokenClonesUseCase detectTokenClonesUseCase;
    private final SnippetSimilarityAnalysisService snippetSimilarityAnalysisService;
    private final CodeSimilarityDetectionService plagiarismDetectionService;
    private final org.springframework.transaction.support.TransactionTemplate transactionTemplate;

    public SnippetPostProcessingService(SnippetClassificationService snippetClassificationService,
                                       SnippetProgressService snippetProgressService,
                                       DetectTokenClonesUseCase detectTokenClonesUseCase,
                                       SnippetSimilarityAnalysisService snippetSimilarityAnalysisService,
                                       CodeSimilarityDetectionService plagiarismDetectionService,
                                       org.springframework.transaction.support.TransactionTemplate transactionTemplate) {
        this.snippetClassificationService = snippetClassificationService;
        this.snippetProgressService = snippetProgressService;
        this.detectTokenClonesUseCase = detectTokenClonesUseCase;
        this.snippetSimilarityAnalysisService = snippetSimilarityAnalysisService;
        this.plagiarismDetectionService = plagiarismDetectionService;
        this.transactionTemplate = transactionTemplate;
    }

    public void submitPostTask(Runnable task) {
        postProcessor.execute(task);
    }

    /**
     * Dang ky cac buoc hau xu ly chay SAU khi transaction xu ly snippet commit.
     *
     * <p>Chi giu lai du lieu bat bien (id, noi dung, ngon ngu) thay vi truyen
     * entity sang thread khac, vi entity da bi detach sau khi transaction dong.</p>
     */
    public void schedulePostProcessing(Integer codeId, String assignmentId, String content, String language,
                                       String fileName, boolean needsAlgorithmDetection) {
        if (codeId == null) {
            return;
        }

        Runnable task = () -> {
            try {
                if (needsAlgorithmDetection) {
                    snippetClassificationService.detectAlgorithmForSnippet(codeId, content, language, fileName);
                }
                snippetClassificationService.classifySnippet(codeId);
                // Day anh chup moi de ten thuat toan vua nhan dien duoc hien ra
                // ngay tren client dang mo SSE.
                snippetProgressService.publishProgress(assignmentId, false);
            } catch (Exception e) {
                log.warn("Hau xu ly snippet {} that bai (bo qua): {}", codeId, e.getMessage());
            }
        };

        try {
            if (TransactionSynchronizationManager.isSynchronizationActive()) {
                TransactionSynchronizationManager.registerSynchronization(
                        new TransactionSynchronization() {
                            @Override
                            public void afterCommit() {
                                submitPostTask(task);
                            }
                        });
            } else {
                submitPostTask(task);
            }
        } catch (Exception e) {
            log.warn("Khong the dang ky hau xu ly cho snippet {}: {}", codeId, e.getMessage());
        }
    }

    /**
     * Chay phat hien token clone cho cac assignment vua co snippet duoc xu ly
     * thanh cong.
     */
    public void runTokenCloneDetection(Set<String> assignmentIds) {
        if (assignmentIds.isEmpty()) {
            return;
        }

        log.info("Queueing Token Clone Detection for {} affected assignments...", assignmentIds.size());
        for (String assignmentId : assignmentIds) {
            if (assignmentId == null || assignmentId.isBlank()) {
                continue;
            }
            // Tranh xep hang trung neu assignment xuat hien o nhieu chu ky lien tiep.
            if (!cloneQueued.add(assignmentId)) {
                continue;
            }
            cloneDetector.execute(() -> {
                if (shuttingDown) {
                    return;
                }
                try {
                    detectTokenClonesUseCase.executeForAssignment(assignmentId);
                } catch (Exception e) {
                    if (shuttingDown
                            || e instanceof IllegalStateException
                            || e instanceof org.springframework.beans.factory.BeanCreationException) {
                        log.warn("Token clone detection for assignment {} stopped (application shutting down): {}",
                                assignmentId, e.getMessage());
                    } else {
                        log.error("Error running Token Clone Detection for assignment {}: {}",
                                assignmentId, e.getMessage(), e);
                    }
                } finally {
                    cloneQueued.remove(assignmentId);
                }
            });
        }
    }

    /**
     * Tinh lai TF-IDF vector cho ca assignment o luong nen.
     */
    public void refreshTfidfVectorsAsync(String assignmentId) {
        if (assignmentId == null || assignmentId.isBlank()) {
            return;
        }
        postProcessor.execute(() -> {
            try {
                List<makko.dev.domain.entity.CodeSnippet> snippets = transactionTemplate.execute(
                        tx -> snippetSimilarityAnalysisService.cachedFindByAssignmentId(assignmentId));
                if (snippets == null || snippets.isEmpty()) {
                    return;
                }
                makko.dev.domain.entity.CodeSnippet target = null;
                for (makko.dev.domain.entity.CodeSnippet snippet : snippets) {
                    if (snippet.getNormalizedContent() != null
                            && !snippet.getNormalizedContent().isBlank()) {
                        target = snippet;
                    }
                }
                if (target == null) {
                    return;
                }
                plagiarismDetectionService.detectPlagiarism(
                        target.getNormalizedContent(), snippets);
            } catch (Exception e) {
                log.warn("TF-IDF refresh cho assignment {} that bai (bo qua): {}",
                        assignmentId, e.getMessage());
            }
        });
    }

    /** Dung executor hau xu ly khi ung dung tat de khong giu JVM song. */
    private volatile boolean shuttingDown = false;

    @PreDestroy
    public void shutdownPostProcessor() {
        // Danh dau dang tat de cac task nen co the thoat som thay vi tiep tuc
        // truy cap context/bean da dong.
        shuttingDown = true;
        postProcessor.shutdown();
        cloneDetector.shutdown();
        try {
            // Cho cac task dang chay hoan tat (toi da 60s) de tranh race voi
            // viec Spring dong context khi task van dang truy cap JPA/EntityManager.
            if (!postProcessor.awaitTermination(60, java.util.concurrent.TimeUnit.SECONDS)) {
                postProcessor.shutdownNow();
            }
            if (!cloneDetector.awaitTermination(60, java.util.concurrent.TimeUnit.SECONDS)) {
                cloneDetector.shutdownNow();
            }
        } catch (InterruptedException e) {
            postProcessor.shutdownNow();
            cloneDetector.shutdownNow();
            Thread.currentThread().interrupt();
        }
    }
}
