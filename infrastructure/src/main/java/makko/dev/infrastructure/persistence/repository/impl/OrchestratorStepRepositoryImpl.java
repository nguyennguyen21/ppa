package makko.dev.infrastructure.persistence.repository.impl;

import makko.dev.domain.entity.OrchestratorStep;
import makko.dev.domain.enums.StepStatus;
import makko.dev.domain.repository.OrchestratorStepRepository;
import makko.dev.infrastructure.persistence.mapper.OrchestratorStepMapper;
import makko.dev.infrastructure.persistence.repository.OrchestratorStepJpaRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;
import java.util.Optional;

@Repository
public class OrchestratorStepRepositoryImpl implements OrchestratorStepRepository {
    private final OrchestratorStepJpaRepository jpa;
    private final OrchestratorStepMapper mapper;
    public OrchestratorStepRepositoryImpl(OrchestratorStepJpaRepository jpa, OrchestratorStepMapper mapper) { this.jpa = jpa; this.mapper = mapper; }
    @Override public Optional<OrchestratorStep> findById(Integer id) { return jpa.findById(id).map(mapper::toDomain); }

    @Override public OrchestratorStep save(OrchestratorStep d) { return mapper.toDomain(jpa.save(mapper.toEntity(d))); }
    @Override public OrchestratorStep update(OrchestratorStep d) { return mapper.toDomain(jpa.save(mapper.toEntity(d))); }
    @Override public void deleteById(Integer id) { jpa.deleteById(id); }
    @Override public List<OrchestratorStep> findByOrchestratorId(Integer id) { return mapper.toDomainList(jpa.findByOrchestrator_OrchestratorId(id)); }
    @Override public List<OrchestratorStep> findByOrchestratorIdOrderByStepOrder(Integer id) { return mapper.toDomainList(jpa.findByOrchestrator_OrchestratorIdOrderByStepOrder(id)); }
    @Override public List<OrchestratorStep> findByOrchestratorIdAndStatus(Integer id, StepStatus s) { return mapper.toDomainList(jpa.findByOrchestrator_OrchestratorIdAndStatus(id, s)); }
    @Override public Optional<OrchestratorStep> findCurrentStepOfOrchestrator(Integer id) { return jpa.findCurrentStepOfOrchestrator(id).map(mapper::toDomain); }
    @Override @Transactional public void deleteByOrchestratorId(Integer id) { jpa.deleteByOrchestrator_OrchestratorId(id); }

}