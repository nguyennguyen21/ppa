package makko.dev.domain.repository;

import makko.dev.domain.entity.OrchestratorStep;
import makko.dev.domain.enums.StepStatus;
import java.util.List;
import java.util.Optional;

public interface OrchestratorStepRepository {
    Optional<OrchestratorStep> findById(Integer stepId);
    List<OrchestratorStep> findByOrchestratorId(Integer orchestratorId);
    List<OrchestratorStep> findByOrchestratorIdOrderByStepOrder(Integer orchestratorId);
    List<OrchestratorStep> findByOrchestratorIdAndStatus(Integer orchestratorId, StepStatus status);
    Optional<OrchestratorStep> findCurrentStepOfOrchestrator(Integer orchestratorId);
    OrchestratorStep save(OrchestratorStep step);
    OrchestratorStep update(OrchestratorStep step);
    void deleteById(Integer stepId);
    void deleteByOrchestratorId(Integer orchestratorId);
}