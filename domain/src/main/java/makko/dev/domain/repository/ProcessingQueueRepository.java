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
}