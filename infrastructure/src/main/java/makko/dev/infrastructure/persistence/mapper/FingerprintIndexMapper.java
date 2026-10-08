package makko.dev.infrastructure.persistence.mapper;

import org.springframework.stereotype.Component;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

@Component
public class FingerprintIndexMapper {
    public makko.dev.domain.entity.FingerprintIndex toDomain(makko.dev.infrastructure.persistence.model.FingerprintIndex jpa) {
        if (jpa == null) return null;
        makko.dev.domain.entity.FingerprintIndex d = new makko.dev.domain.entity.FingerprintIndex();
        d.setFingerprintId(jpa.getFingerprintId());
        d.setFingerprintHash(jpa.getFingerprintHash());
        d.setKgramHashes(jpa.getKgramHashes());
        d.setSnippetIds(jpa.getSnippetIds());
        d.setPositions(jpa.getPositions());
        d.setIsBaseFile(jpa.getIsBaseFile());
        d.setFingerprintWeight(jpa.getFingerprintWeight());
        d.setCreatedAt(jpa.getCreatedAt());
        return d;
    }

    public makko.dev.infrastructure.persistence.model.FingerprintIndex toEntity(makko.dev.domain.entity.FingerprintIndex d) {
        if (d == null) return null;
        makko.dev.infrastructure.persistence.model.FingerprintIndex jpa = new makko.dev.infrastructure.persistence.model.FingerprintIndex();
        jpa.setFingerprintId(d.getFingerprintId());
        jpa.setFingerprintHash(d.getFingerprintHash());
        jpa.setKgramHashes(d.getKgramHashes());
        jpa.setSnippetIds(d.getSnippetIds());
        jpa.setPositions(d.getPositions());
        jpa.setIsBaseFile(d.getIsBaseFile());
        jpa.setFingerprintWeight(d.getFingerprintWeight());
        jpa.setCreatedAt(d.getCreatedAt());
        return jpa;
    }

    public List<makko.dev.domain.entity.FingerprintIndex> toDomainList(List<makko.dev.infrastructure.persistence.model.FingerprintIndex> l) {
        return l == null ? Collections.emptyList() : l.stream().map(this::toDomain).collect(Collectors.toList());
    }

    public List<makko.dev.infrastructure.persistence.model.FingerprintIndex> toEntityList(List<makko.dev.domain.entity.FingerprintIndex> l) {
        return l == null ? Collections.emptyList() : l.stream().map(this::toEntity).collect(Collectors.toList());
    }
}