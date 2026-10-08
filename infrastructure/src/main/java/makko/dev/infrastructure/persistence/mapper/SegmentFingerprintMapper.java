package makko.dev.infrastructure.persistence.mapper;

import org.springframework.stereotype.Component;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

@Component
public class SegmentFingerprintMapper {
    public makko.dev.domain.entity.SegmentFingerprint toDomain(makko.dev.infrastructure.persistence.model.SegmentFingerprint jpa) {
        if (jpa == null) return null;
        makko.dev.domain.entity.SegmentFingerprint d = new makko.dev.domain.entity.SegmentFingerprint();
        d.setMatchedSegmentId(jpa.getMatchedSegmentId());
        d.setFingerprint(jpa.getFingerprint());
        d.setFingerprintPosition(jpa.getFingerprintPosition());
        d.setSegmentHash(jpa.getSegmentHash());
        d.setSegmentLength(jpa.getSegmentLength());
        d.setIsVerified(jpa.getIsVerified());
        d.setCreatedAt(jpa.getCreatedAt());
        return d;
    }

    public makko.dev.infrastructure.persistence.model.SegmentFingerprint toEntity(makko.dev.domain.entity.SegmentFingerprint d) {
        if (d == null) return null;
        makko.dev.infrastructure.persistence.model.SegmentFingerprint jpa = new makko.dev.infrastructure.persistence.model.SegmentFingerprint();
        jpa.setMatchedSegmentId(d.getMatchedSegmentId());
        jpa.setFingerprint(d.getFingerprint());
        jpa.setFingerprintPosition(d.getFingerprintPosition());
        jpa.setSegmentHash(d.getSegmentHash());
        jpa.setSegmentLength(d.getSegmentLength());
        jpa.setIsVerified(d.getIsVerified());
        jpa.setCreatedAt(d.getCreatedAt());
        return jpa;
    }

    public List<makko.dev.domain.entity.SegmentFingerprint> toDomainList(List<makko.dev.infrastructure.persistence.model.SegmentFingerprint> l) {
        return l == null ? Collections.emptyList() : l.stream().map(this::toDomain).collect(Collectors.toList());
    }

    public List<makko.dev.infrastructure.persistence.model.SegmentFingerprint> toEntityList(List<makko.dev.domain.entity.SegmentFingerprint> l) {
        return l == null ? Collections.emptyList() : l.stream().map(this::toEntity).collect(Collectors.toList());
    }
}