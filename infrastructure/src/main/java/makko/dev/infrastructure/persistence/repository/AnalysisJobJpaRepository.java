package makko.dev.infrastructure.persistence.repository;

import makko.dev.domain.enums.AnalysisJobStatus;
import makko.dev.infrastructure.persistence.model.AnalysisJob;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface AnalysisJobJpaRepository extends JpaRepository<AnalysisJob, String> {

    List<AnalysisJob> findByStatusOrderByCreatedAtAsc(AnalysisJobStatus status, Pageable pageable);

    List<AnalysisJob> findAllByOrderByCreatedAtDesc(Pageable pageable);

    List<AnalysisJob> findByStatusAndStartedAtBefore(AnalysisJobStatus status, LocalDateTime before);

    long countByStatus(AnalysisJobStatus status);

    /**
     * Claim nguyen tu: chi mot worker thang khi job van o trang thai QUEUED.
     * Tra ve so dong cap nhat (1 = claim thanh cong, 0 = nguoi khac da claim).
     */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("UPDATE makko.dev.infrastructure.persistence.model.AnalysisJob j "
            + "SET j.status = :running, j.startedAt = :startedAt, "
            + "j.attempts = COALESCE(j.attempts, 0) + 1, j.errorMessage = NULL "
            + "WHERE j.jobId = :jobId AND j.status = :queued")
    int claimQueued(@Param("jobId") String jobId,
                    @Param("startedAt") LocalDateTime startedAt,
                    @Param("running") AnalysisJobStatus running,
                    @Param("queued") AnalysisJobStatus queued);
}
