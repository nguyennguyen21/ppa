package makko.dev.domain.repository;

import makko.dev.domain.entity.AnalysisJob;
import makko.dev.domain.enums.AnalysisJobStatus;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * Cang doc/ghi cho hang doi job phan tich bat dong bo.
 */
public interface AnalysisJobRepository {

    AnalysisJob save(AnalysisJob job);

    AnalysisJob update(AnalysisJob job);

    Optional<AnalysisJob> findById(String jobId);

    /** Cac job dang cho, cu nhat truoc (FIFO). */
    List<AnalysisJob> findQueued(int limit);

    /** Cac job moi nhat, moi nhat truoc. */
    List<AnalysisJob> findRecent(int limit);

    /** Cac job dang RUNNING nhung da bat dau truoc moc thoi gian (de requeue). */
    List<AnalysisJob> findRunningStartedBefore(LocalDateTime before);

    long countByStatus(AnalysisJobStatus status);
}
