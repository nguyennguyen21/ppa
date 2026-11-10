package makko.dev.infrastructure.persistence.repository;

import makko.dev.domain.enums.SnippetStatus;
import makko.dev.infrastructure.persistence.model.CodeSnippet;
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
public interface CodeSnippetJpaRepository extends JpaRepository<makko.dev.infrastructure.persistence.model.CodeSnippet, Integer> {
    List<makko.dev.infrastructure.persistence.model.CodeSnippet> findByStatus(SnippetStatus status);
    Page<CodeSnippet> findByStatus(SnippetStatus status, Pageable pageable);
    List<makko.dev.infrastructure.persistence.model.CodeSnippet> findByLanguage(String language);
    List<makko.dev.infrastructure.persistence.model.CodeSnippet> findByLanguageAndStatus(String language, SnippetStatus status);
    List<makko.dev.infrastructure.persistence.model.CodeSnippet> findByAssignmentId(String assignmentId);
    List<makko.dev.infrastructure.persistence.model.CodeSnippet> findBySubmissionBatch(String batch);
    List<makko.dev.infrastructure.persistence.model.CodeSnippet> findBySubmissionBatchAndStatusAndLanguage(String batch, SnippetStatus status, String language);
    Optional<makko.dev.infrastructure.persistence.model.CodeSnippet> findByDigest(String digest);
    List<makko.dev.infrastructure.persistence.model.CodeSnippet> findByActor_ActorId(Integer actorId);

    @Query("SELECT c FROM makko.dev.infrastructure.persistence.model.CodeSnippet c WHERE c.updatedAt > :ts")
    List<makko.dev.infrastructure.persistence.model.CodeSnippet> findByUpdatedAfter(@Param("ts") LocalDateTime ts);

    @Query("SELECT c FROM makko.dev.infrastructure.persistence.model.CodeSnippet c WHERE c.status = :status AND c.updatedAt < :ts")
    List<makko.dev.infrastructure.persistence.model.CodeSnippet> findProcessedUpdatedBefore(@Param("status") SnippetStatus status, @Param("ts") LocalDateTime ts);

    long countByStatus(SnippetStatus status);
    boolean existsByDigest(String digest);

    List<CodeSnippet> findByAssignmentIdAndStatus(String assignmentId, SnippetStatus snippetStatus);
}