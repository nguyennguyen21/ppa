package makko.dev.infrastructure.persistence.repository;

import makko.dev.domain.enums.QueueStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface ProcessingQueueJpaRepository extends JpaRepository<makko.dev.infrastructure.persistence.model.ProcessingQueue, Integer> {
    Optional<makko.dev.infrastructure.persistence.model.ProcessingQueue> findByCodeSnippet_CodeId(Integer id);
    List<makko.dev.infrastructure.persistence.model.ProcessingQueue> findByStatus(QueueStatus s);
    List<makko.dev.infrastructure.persistence.model.ProcessingQueue> findByAssignedTo(String a);

    @Query("SELECT q FROM makko.dev.infrastructure.persistence.model.ProcessingQueue q WHERE q.status = :status ORDER BY q.priority DESC, q.createdAt ASC")
    Page<makko.dev.infrastructure.persistence.model.ProcessingQueue> findQueuedOrderByPriority(@Param("status") QueueStatus status, Pageable pageable);

    @Query("SELECT q FROM makko.dev.infrastructure.persistence.model.ProcessingQueue q WHERE q.status = :status AND q.startedAt < :t")
    List<makko.dev.infrastructure.persistence.model.ProcessingQueue> findStuck(@Param("status") QueueStatus status, @Param("t") LocalDateTime t);

    void deleteByCodeSnippet_CodeId(Integer id);
    void deleteByStatusAndFinishedAtBefore(QueueStatus s, LocalDateTime t);
    long countByStatus(QueueStatus s);
}