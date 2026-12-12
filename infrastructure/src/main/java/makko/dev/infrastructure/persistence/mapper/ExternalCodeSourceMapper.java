package makko.dev.infrastructure.persistence.mapper;

import org.springframework.stereotype.Component;

import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Mapper giua {@link makko.dev.domain.entity.ExternalCodeSource} va JPA entity.
 *
 * <p>Khong map danh sach {@code matches} de tranh vong lap voi
 * {@link ExternalCodeMatchMapper}.</p>
 */
@Component
public class ExternalCodeSourceMapper {

    public makko.dev.domain.entity.ExternalCodeSource toDomain(
            makko.dev.infrastructure.persistence.model.ExternalCodeSource jpa) {
        if (jpa == null) return null;
        makko.dev.domain.entity.ExternalCodeSource d = new makko.dev.domain.entity.ExternalCodeSource();
        d.setId(jpa.getId());
        d.setProvider(jpa.getProvider());
        d.setExternalId(jpa.getExternalId());
        d.setRepositoryName(jpa.getRepositoryName());
        d.setFilePath(jpa.getFilePath());
        d.setSourceUrl(jpa.getSourceUrl());
        d.setLanguage(jpa.getLanguage());
        d.setContentHash(jpa.getContentHash());
        d.setSourceExcerpt(jpa.getSourceExcerpt());
        d.setFetchedAt(jpa.getFetchedAt());
        d.setCreatedAt(jpa.getCreatedAt());
        return d;
    }

    public makko.dev.infrastructure.persistence.model.ExternalCodeSource toEntity(
            makko.dev.domain.entity.ExternalCodeSource d) {
        if (d == null) return null;
        makko.dev.infrastructure.persistence.model.ExternalCodeSource jpa =
                new makko.dev.infrastructure.persistence.model.ExternalCodeSource();
        jpa.setId(d.getId());
        jpa.setProvider(d.getProvider());
        jpa.setExternalId(d.getExternalId());
        jpa.setRepositoryName(d.getRepositoryName());
        jpa.setFilePath(d.getFilePath());
        jpa.setSourceUrl(d.getSourceUrl());
        jpa.setLanguage(d.getLanguage());
        jpa.setContentHash(d.getContentHash());
        jpa.setSourceExcerpt(d.getSourceExcerpt());
        jpa.setFetchedAt(d.getFetchedAt());
        jpa.setCreatedAt(d.getCreatedAt());
        return jpa;
    }

    public List<makko.dev.domain.entity.ExternalCodeSource> toDomainList(
            List<makko.dev.infrastructure.persistence.model.ExternalCodeSource> l) {
        return l == null ? Collections.emptyList()
                : l.stream().map(this::toDomain).collect(Collectors.toList());
    }

    public List<makko.dev.infrastructure.persistence.model.ExternalCodeSource> toEntityList(
            List<makko.dev.domain.entity.ExternalCodeSource> l) {
        return l == null ? Collections.emptyList()
                : l.stream().map(this::toEntity).collect(Collectors.toList());
    }
}
