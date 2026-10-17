package makko.dev.domain.repository;

import makko.dev.domain.entity.Orchestrator;
import makko.dev.domain.enums.OrchestratorStatus;
import java.util.List;
import java.util.Optional;

public interface OrchestratorRepository {
    Optional<Orchestrator> findById(Integer orchestratorId);
    Optional<Orchestrator> findByExecutionId(String executionId);
    List<Orchestrator> findAll();
    List<Orchestrator> findByStatus(OrchestratorStatus status);
    List<Orchestrator> findByTriggeredById(Integer triggeredById);
    List<Orchestrator> findRunning();
    List<Orchestrator> findRecent(int limit);
    Orchestrator save(Orchestrator orchestrator);
    Orchestrator update(Orchestrator orchestrator);
    void deleteById(Integer orchestratorId);
    long countByStatus(OrchestratorStatus status);
    boolean existsByExecutionId(String executionId);
}