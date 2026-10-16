package makko.dev.infrastructure.persistence.mapper;

import org.springframework.stereotype.Component;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

@Component
public class OrchestratorMapper {
    private final ActorMapper actorMapper;

    public OrchestratorMapper(ActorMapper actorMapper) {
        this.actorMapper = actorMapper;
    }

    public makko.dev.domain.entity.Orchestrator toDomain(makko.dev.infrastructure.persistence.model.Orchestrator jpa) {
        if (jpa == null) return null;
        makko.dev.domain.entity.Orchestrator d = new makko.dev.domain.entity.Orchestrator();
        d.setOrchestratorId(jpa.getOrchestratorId());
        d.setExecutionId(jpa.getExecutionId());
        d.setExecutionTime(jpa.getExecutionTime());
        d.setStatus(jpa.getStatus());
        d.setTotalSnippets(jpa.getTotalSnippets());
        d.setTotalComparisons(jpa.getTotalComparisons());
        d.setCompletedComparisons(jpa.getCompletedComparisons());
        d.setProgressPercentage(jpa.getProgressPercentage());
        d.setStartedAt(jpa.getStartedAt());
        d.setFinishedAt(jpa.getFinishedAt());
        d.setConfigJson(jpa.getConfigJson());
        d.setErrorLog(jpa.getErrorLog());
        d.setWarningLog(jpa.getWarningLog());
        if (jpa.getTriggeredBy() != null) d.setTriggeredBy(actorMapper.toDomain(jpa.getTriggeredBy()));
        d.setCreatedAt(jpa.getCreatedAt());
        d.setUpdatedAt(jpa.getUpdatedAt());
        return d;
    }

    public makko.dev.infrastructure.persistence.model.Orchestrator toEntity(makko.dev.domain.entity.Orchestrator d) {
        if (d == null) return null;
        makko.dev.infrastructure.persistence.model.Orchestrator jpa = new makko.dev.infrastructure.persistence.model.Orchestrator();
        jpa.setOrchestratorId(d.getOrchestratorId());
        jpa.setExecutionId(d.getExecutionId());
        jpa.setExecutionTime(d.getExecutionTime());
        jpa.setStatus(d.getStatus());
        jpa.setTotalSnippets(d.getTotalSnippets());
        jpa.setTotalComparisons(d.getTotalComparisons());
        jpa.setCompletedComparisons(d.getCompletedComparisons());
        jpa.setProgressPercentage(d.getProgressPercentage());
        jpa.setStartedAt(d.getStartedAt());
        jpa.setFinishedAt(d.getFinishedAt());
        jpa.setConfigJson(d.getConfigJson());
        jpa.setErrorLog(d.getErrorLog());
        jpa.setWarningLog(d.getWarningLog());
        if (d.getTriggeredBy() != null) jpa.setTriggeredBy(actorMapper.toEntity(d.getTriggeredBy()));
        jpa.setCreatedAt(d.getCreatedAt());
        jpa.setUpdatedAt(d.getUpdatedAt());
        return jpa;
    }

    public List<makko.dev.domain.entity.Orchestrator> toDomainList(List<makko.dev.infrastructure.persistence.model.Orchestrator> l) {
        return l == null ? Collections.emptyList() : l.stream().map(this::toDomain).collect(Collectors.toList());
    }

    public List<makko.dev.infrastructure.persistence.model.Orchestrator> toEntityList(List<makko.dev.domain.entity.Orchestrator> l) {
        return l == null ? Collections.emptyList() : l.stream().map(this::toEntity).collect(Collectors.toList());
    }
}