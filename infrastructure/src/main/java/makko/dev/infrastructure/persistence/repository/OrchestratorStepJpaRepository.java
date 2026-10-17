package makko.dev.infrastructure.persistence.repository;

import makko.dev.domain.enums.StepStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import java.util.List;
import java.util.Optional;

@Repository
public interface OrchestratorStepJpaRepository extends JpaRepository<makko.dev.infrastructure.persistence.model.OrchestratorStep, Integer> {
    List<makko.dev.infrastructure.persistence.model.OrchestratorStep> findByOrchestrator_OrchestratorId(Integer id);
    List<makko.dev.infrastructure.persistence.model.OrchestratorStep> findByOrchestrator_OrchestratorIdOrderByStepOrder(Integer id);
    List<makko.dev.infrastructure.persistence.model.OrchestratorStep> findByOrchestrator_OrchestratorIdAndStatus(Integer id, StepStatus s);

    @Query("SELECT s FROM makko.dev.infrastructure.persistence.model.OrchestratorStep s WHERE s.orchestrator.orchestratorId = :id AND s.status = 'running' ORDER BY s.stepOrder ASC LIMIT 1")
    Optional<makko.dev.infrastructure.persistence.model.OrchestratorStep> findCurrentStepOfOrchestrator(@Param("id") Integer id);

    void deleteByOrchestrator_OrchestratorId(Integer id);
}