package makko.dev.infrastructure.persistence.repository.impl;

import makko.dev.domain.entity.Orchestrator;
import makko.dev.domain.enums.OrchestratorStatus;
import makko.dev.domain.repository.OrchestratorRepository;
import makko.dev.infrastructure.persistence.mapper.OrchestratorMapper;
import makko.dev.infrastructure.persistence.repository.OrchestratorJpaRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public class OrchestratorRepositoryImpl implements OrchestratorRepository {

    private final OrchestratorJpaRepository jpa;
    private final OrchestratorMapper mapper;

    public OrchestratorRepositoryImpl(OrchestratorJpaRepository jpa, OrchestratorMapper mapper) {
        this.jpa = jpa;
        this.mapper = mapper;
    }

    @Override
    public Optional<Orchestrator> findById(Integer id) {
        return jpa.findById(id).map(mapper::toDomain);
    }

    @Override
    public List<Orchestrator> findAll() {
        return mapper.toDomainList(jpa.findAll());
    }

    @Override
    public Orchestrator save(Orchestrator d) {
        return mapper.toDomain(jpa.save(mapper.toEntity(d)));
    }

    @Override
    public Orchestrator update(Orchestrator d) {
        return mapper.toDomain(jpa.save(mapper.toEntity(d)));
    }

    @Override
    public void deleteById(Integer id) {
        jpa.deleteById(id);
    }

    @Override
    public Optional<Orchestrator> findByExecutionId(String id) {
        return jpa.findByExecutionId(id).map(mapper::toDomain);
    }

    @Override
    public List<Orchestrator> findByStatus(OrchestratorStatus s) {
        return mapper.toDomainList(jpa.findByStatus(s));
    }

    @Override
    public List<Orchestrator> findByTriggeredById(Integer triggeredById) {
        return mapper.toDomainList(jpa.findByTriggeredBy_ActorId(triggeredById));
    }

    @Override
    public List<Orchestrator> findRunning() {
        return mapper.toDomainList(jpa.findRunning());
    }

    @Override
    public List<Orchestrator> findRecent(int limit) {
        return mapper.toDomainList(jpa.findRecent(PageRequest.of(0, Math.max(limit, 1))).getContent());
    }

    @Override
    public long countByStatus(OrchestratorStatus s) {
        return jpa.countByStatus(s);
    }

    @Override
    public boolean existsByExecutionId(String id) {
        return jpa.existsByExecutionId(id);
    }
}