package makko.dev.infrastructure.persistence.mapper;

import org.springframework.stereotype.Component;

import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Mapper giua {@link makko.dev.domain.entity.InternetSearchJob} va JPA entity.
 *
 * <p>Chi map cac truong scalar + snippet. Khong map danh sach {@code matches}
 * de tranh vong lap voi {@link ExternalCodeMatchMapper}.</p>
 */
@Component
public class InternetSearchJobMapper {

    private final CodeSnippetMapper codeSnippetMapper;

    public InternetSearchJobMapper(CodeSnippetMapper codeSnippetMapper) {
        this.codeSnippetMapper = codeSnippetMapper;
    }

    public makko.dev.domain.entity.InternetSearchJob toDomain(
            makko.dev.infrastructure.persistence.model.InternetSearchJob jpa) {
        if (jpa == null) return null;
        makko.dev.domain.entity.InternetSearchJob d = new makko.dev.domain.entity.InternetSearchJob();
        d.setId(jpa.getId());
        if (jpa.getSnippet() != null) d.setSnippet(codeSnippetMapper.toDomain(jpa.getSnippet()));
        d.setAssignmentId(jpa.getAssignmentId());
        d.setStatus(jpa.getStatus());
        d.setProviders(jpa.getProviders());
        d.setTotalQueries(jpa.getTotalQueries());
        d.setTotalResults(jpa.getTotalResults());
        d.setStartedAt(jpa.getStartedAt());
        d.setCompletedAt(jpa.getCompletedAt());
        d.setErrorMessage(jpa.getErrorMessage());
        d.setCreatedAt(jpa.getCreatedAt());
        return d;
    }

    public makko.dev.infrastructure.persistence.model.InternetSearchJob toEntity(
            makko.dev.domain.entity.InternetSearchJob d) {
        if (d == null) return null;
        makko.dev.infrastructure.persistence.model.InternetSearchJob jpa =
                new makko.dev.infrastructure.persistence.model.InternetSearchJob();
        jpa.setId(d.getId());
        if (d.getSnippet() != null) jpa.setSnippet(codeSnippetMapper.toEntity(d.getSnippet()));
        jpa.setAssignmentId(d.getAssignmentId());
        jpa.setStatus(d.getStatus());
        jpa.setProviders(d.getProviders());
        jpa.setTotalQueries(d.getTotalQueries());
        jpa.setTotalResults(d.getTotalResults());
        jpa.setStartedAt(d.getStartedAt());
        jpa.setCompletedAt(d.getCompletedAt());
        jpa.setErrorMessage(d.getErrorMessage());
        jpa.setCreatedAt(d.getCreatedAt());
        return jpa;
    }

    public List<makko.dev.domain.entity.InternetSearchJob> toDomainList(
            List<makko.dev.infrastructure.persistence.model.InternetSearchJob> l) {
        return l == null ? Collections.emptyList()
                : l.stream().map(this::toDomain).collect(Collectors.toList());
    }

    public List<makko.dev.infrastructure.persistence.model.InternetSearchJob> toEntityList(
            List<makko.dev.domain.entity.InternetSearchJob> l) {
        return l == null ? Collections.emptyList()
                : l.stream().map(this::toEntity).collect(Collectors.toList());
    }
}
