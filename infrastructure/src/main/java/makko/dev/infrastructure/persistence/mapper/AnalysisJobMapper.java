package makko.dev.infrastructure.persistence.mapper;

import org.springframework.stereotype.Component;

import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Chuyen doi giua {@link makko.dev.domain.entity.AnalysisJob} va entity JPA.
 */
@Component
public class AnalysisJobMapper {

    public makko.dev.domain.entity.AnalysisJob toDomain(makko.dev.infrastructure.persistence.model.AnalysisJob jpa) {
        if (jpa == null) {
            return null;
        }
        makko.dev.domain.entity.AnalysisJob domain = new makko.dev.domain.entity.AnalysisJob();
        domain.setJobId(jpa.getJobId());
        domain.setAssignmentId(jpa.getAssignmentId());
        domain.setType(jpa.getType());
        domain.setStatus(jpa.getStatus());
        domain.setAttempts(jpa.getAttempts());
        domain.setThreshold(jpa.getThreshold());
        domain.setResultJson(jpa.getResultJson());
        domain.setErrorMessage(jpa.getErrorMessage());
        domain.setCreatedAt(jpa.getCreatedAt());
        domain.setStartedAt(jpa.getStartedAt());
        domain.setFinishedAt(jpa.getFinishedAt());
        domain.setUpdatedAt(jpa.getUpdatedAt());
        return domain;
    }

    public makko.dev.infrastructure.persistence.model.AnalysisJob toEntity(makko.dev.domain.entity.AnalysisJob domain) {
        if (domain == null) {
            return null;
        }
        makko.dev.infrastructure.persistence.model.AnalysisJob jpa =
                new makko.dev.infrastructure.persistence.model.AnalysisJob();
        jpa.setJobId(domain.getJobId());
        jpa.setAssignmentId(domain.getAssignmentId());
        jpa.setType(domain.getType());
        jpa.setStatus(domain.getStatus());
        jpa.setAttempts(domain.getAttempts());
        jpa.setThreshold(domain.getThreshold());
        jpa.setResultJson(domain.getResultJson());
        jpa.setErrorMessage(domain.getErrorMessage());
        jpa.setCreatedAt(domain.getCreatedAt());
        jpa.setStartedAt(domain.getStartedAt());
        jpa.setFinishedAt(domain.getFinishedAt());
        jpa.setUpdatedAt(domain.getUpdatedAt());
        return jpa;
    }

    public List<makko.dev.domain.entity.AnalysisJob> toDomainList(
            List<makko.dev.infrastructure.persistence.model.AnalysisJob> entities) {
        return entities == null
                ? Collections.emptyList()
                : entities.stream().map(this::toDomain).collect(Collectors.toList());
    }
}
