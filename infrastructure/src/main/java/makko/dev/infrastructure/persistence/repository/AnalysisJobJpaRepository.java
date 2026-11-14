package makko.dev.infrastructure.persistence.repository;

import makko.dev.domain.enums.AnalysisJobStatus;
import makko.dev.infrastructure.persistence.model.AnalysisJob;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface AnalysisJobJpaRepository extends JpaRepository<AnalysisJob, String> {

    List<AnalysisJob> findByStatusOrderByCreatedAtAsc(AnalysisJobStatus status, Pageable pageable);

    List<AnalysisJob> findAllByOrderByCreatedAtDesc(Pageable pageable);

    List<AnalysisJob> findByStatusAndStartedAtBefore(AnalysisJobStatus status, LocalDateTime before);

    long countByStatus(AnalysisJobStatus status);
}
