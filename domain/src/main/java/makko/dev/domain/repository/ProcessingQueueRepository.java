package makko.dev.domain.repository;

import makko.dev.domain.entity.ProcessingQueue;
import makko.dev.domain.enums.QueueStatus;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface ProcessingQueueRepository {
    Optional<ProcessingQueue> findById(Integer queueId);
    Optional<ProcessingQueue> findByCodeSnippetId(Integer codeSnippetId);
    List<ProcessingQueue> findByStatus(QueueStatus status);
    List<ProcessingQueue> findQueuedOrderByPriority(int limit);
    List<ProcessingQueue> findStuck(LocalDateTime beforeTime);
    List<ProcessingQueue> findByAssignedTo(String assignedTo);
    ProcessingQueue save(ProcessingQueue queue);
    ProcessingQueue update(ProcessingQueue queue);
    void deleteById(Integer queueId);
    void deleteByCodeSnippetId(Integer codeSnippetId);
    void deleteCompletedBefore(LocalDateTime timestamp);
    long countByStatus(QueueStatus status);
    long countQueued();

    /**
     * Claim quyen xu ly mot snippet bang mot UPDATE co dieu kien (atomic o DB).
     *
     * <p>Chi mot instance thang claim, ke ca khi chay nhieu JVM. Lease het han
     * khi {@code startedAt} cu hon {@code staleBefore}, cho phep nhat lai
     * snippet bi treo do instance khac chet giua chung.</p>
     *
     * @return {@code true} neu caller nay la nguoi thang claim
     */
    boolean claimForProcessing(Integer codeSnippetId, String owner,
                               LocalDateTime now, LocalDateTime staleBefore);

    /** Id cac snippet dang bi giu lease (processing va chua qua han). */
    List<Integer> findProcessingCodeIds(LocalDateTime staleBefore);

    /** Nha lease neu snippet van dang processing (chua completed/failed). */
    void releaseProcessingClaim(Integer codeSnippetId);
}