package makko.dev.infrastructure.persistence.mapper;

import org.springframework.stereotype.Component;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

@Component
public class OrchestratorStepMapper {
    private final OrchestratorMapper orchestratorMapper;

    public OrchestratorStepMapper(OrchestratorMapper orchestratorMapper) {
        this.orchestratorMapper = orchestratorMapper;
    }

    public makko.dev.domain.entity.OrchestratorStep toDomain(makko.dev.infrastructure.persistence.model.OrchestratorStep jpa) {
        if (jpa == null) return null;
        makko.dev.domain.entity.OrchestratorStep d = new makko.dev.domain.entity.OrchestratorStep();
        d.setStepId(jpa.getStepId());
        if (jpa.getOrchestrator() != null) d.setOrchestrator(orchestratorMapper.toDomain(jpa.getOrchestrator()));
        d.setStepName(jpa.getStepName());
        d.setStepOrder(jpa.getStepOrder());
        d.setStatus(jpa.getStatus());
        d.setStartedAt(jpa.getStartedAt());
        d.setFinishedAt(jpa.getFinishedAt());
        d.setDurationMs(jpa.getDurationMs());
        d.setItemsProcessed(jpa.getItemsProcessed());
        d.setItemsTotal(jpa.getItemsTotal());
        d.setErrorMessage(jpa.getErrorMessage());
        d.setDetailJson(jpa.getDetailJson());
        d.setCreatedAt(jpa.getCreatedAt());
        return d;
    }

    public makko.dev.infrastructure.persistence.model.OrchestratorStep toEntity(makko.dev.domain.entity.OrchestratorStep d) {
        if (d == null) return null;
        makko.dev.infrastructure.persistence.model.OrchestratorStep jpa = new makko.dev.infrastructure.persistence.model.OrchestratorStep();
        jpa.setStepId(d.getStepId());
        if (d.getOrchestrator() != null) jpa.setOrchestrator(orchestratorMapper.toEntity(d.getOrchestrator()));
        jpa.setStepName(d.getStepName());
        jpa.setStepOrder(d.getStepOrder());
        jpa.setStatus(d.getStatus());
        jpa.setStartedAt(d.getStartedAt());
        jpa.setFinishedAt(d.getFinishedAt());
        jpa.setDurationMs(d.getDurationMs());
        jpa.setItemsProcessed(d.getItemsProcessed());
        jpa.setItemsTotal(d.getItemsTotal());
        jpa.setErrorMessage(d.getErrorMessage());
        jpa.setDetailJson(d.getDetailJson());
        jpa.setCreatedAt(d.getCreatedAt());
        return jpa;
    }

    public List<makko.dev.domain.entity.OrchestratorStep> toDomainList(List<makko.dev.infrastructure.persistence.model.OrchestratorStep> l) {
        return l == null ? Collections.emptyList() : l.stream().map(this::toDomain).collect(Collectors.toList());
    }

    public List<makko.dev.infrastructure.persistence.model.OrchestratorStep> toEntityList(List<makko.dev.domain.entity.OrchestratorStep> l) {
        return l == null ? Collections.emptyList() : l.stream().map(this::toEntity).collect(Collectors.toList());
    }
}