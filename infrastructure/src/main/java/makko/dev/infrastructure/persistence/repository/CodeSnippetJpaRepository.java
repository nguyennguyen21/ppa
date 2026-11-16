package makko.dev.infrastructure.persistence.repository;

import makko.dev.domain.enums.SnippetStatus;
import makko.dev.infrastructure.persistence.model.CodeSnippet;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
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

    /** Eager fetch actor de tranh lazy load va deadlock trong backfill. */
    @EntityGraph(attributePaths = "actor")
    List<makko.dev.infrastructure.persistence.model.CodeSnippet> findWithActorByStatus(SnippetStatus status);

    @EntityGraph(attributePaths = "actor")
    Page<CodeSnippet> findWithActorByStatus(SnippetStatus status, Pageable pageable);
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

    List<CodeSnippet> findByFileNameStartingWithAndStatus(String fileNamePrefix, SnippetStatus snippetStatus);

    /**
     * Id cac snippet da xu ly nhung chua co ket qua phan loai human/AI.
     * Dung cho backfill sau khi model duoc load lai hoac vua retrain.
     */
    @Query("SELECT s.codeId FROM makko.dev.infrastructure.persistence.model.CodeSnippet s "
            + "WHERE s.status = :status AND NOT EXISTS ("
            + "  SELECT 1 FROM makko.dev.infrastructure.persistence.model.CodeOriginClassification c "
            + "  WHERE c.codeSnippet = s)")
    List<Integer> findIdsWithoutOriginClassification(@Param("status") SnippetStatus status);

    /** So snippet co nhan human/ai (khong tinh unknown/null). */
    @Query("SELECT COUNT(s) FROM makko.dev.infrastructure.persistence.model.CodeSnippet s "
            + "WHERE s.actor IS NOT NULL AND s.actor.actorType <> :unknown")
    long countLabeled(@Param("unknown") makko.dev.domain.enums.ActorType unknown);

    /** Fetch join actor de mapper doc duoc actorType trong session. */
    @Query("SELECT s FROM makko.dev.infrastructure.persistence.model.CodeSnippet s LEFT JOIN FETCH s.actor")
    List<CodeSnippet> findAllWithActor();
}