package makko.dev.infrastructure.persistence.repository;

import makko.dev.domain.enums.OrchestratorStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;
import java.util.List;
import java.util.Optional;

@Repository
public interface OrchestratorJpaRepository extends JpaRepository<makko.dev.infrastructure.persistence.model.Orchestrator, Integer> {
    Optional<makko.dev.infrastructure.persistence.model.Orchestrator> findByExecutionId(String id);
    List<makko.dev.infrastructure.persistence.model.Orchestrator> findByStatus(OrchestratorStatus s);
    List<makko.dev.infrastructure.persistence.model.Orchestrator> findByTriggeredBy_ActorId(Integer id);

    @Query("SELECT o FROM makko.dev.infrastructure.persistence.model.Orchestrator o WHERE o.status = 'running'")
    List<makko.dev.infrastructure.persistence.model.Orchestrator> findRunning();

    @Query("SELECT o FROM makko.dev.infrastructure.persistence.model.Orchestrator o ORDER BY o.createdAt DESC")
    Page<makko.dev.infrastructure.persistence.model.Orchestrator> findRecent(Pageable pageable);

    long countByStatus(OrchestratorStatus s);
    boolean existsByExecutionId(String id);
}