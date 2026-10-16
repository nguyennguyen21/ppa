package makko.dev.infrastructure.persistence.mapper;

import org.springframework.stereotype.Component;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

@Component
public class AuditLogMapper {
    private final ActorMapper actorMapper;

    public AuditLogMapper(ActorMapper actorMapper) {
        this.actorMapper = actorMapper;
    }

    public makko.dev.domain.entity.AuditLog toDomain(makko.dev.infrastructure.persistence.model.AuditLog jpa) {
        if (jpa == null) return null;
        makko.dev.domain.entity.AuditLog d = new makko.dev.domain.entity.AuditLog();
        d.setAuditId(jpa.getAuditId());
        d.setTableName(jpa.getTableName());
        d.setRecordId(jpa.getRecordId());
        d.setAction(jpa.getAction());
        d.setOldValues(jpa.getOldValues());
        d.setNewValues(jpa.getNewValues());
        if (jpa.getPerformedBy() != null) d.setPerformedBy(actorMapper.toDomain(jpa.getPerformedBy()));
        d.setIpAddress(jpa.getIpAddress());
        d.setUserAgent(jpa.getUserAgent());
        d.setCreatedAt(jpa.getCreatedAt());
        return d;
    }

    public makko.dev.infrastructure.persistence.model.AuditLog toEntity(makko.dev.domain.entity.AuditLog d) {
        if (d == null) return null;
        makko.dev.infrastructure.persistence.model.AuditLog jpa = new makko.dev.infrastructure.persistence.model.AuditLog();
        jpa.setAuditId(d.getAuditId());
        jpa.setTableName(d.getTableName());
        jpa.setRecordId(d.getRecordId());
        jpa.setAction(d.getAction());
        jpa.setOldValues(d.getOldValues());
        jpa.setNewValues(d.getNewValues());
        if (d.getPerformedBy() != null) jpa.setPerformedBy(actorMapper.toEntity(d.getPerformedBy()));
        jpa.setIpAddress(d.getIpAddress());
        jpa.setUserAgent(d.getUserAgent());
        jpa.setCreatedAt(d.getCreatedAt());
        return jpa;
    }

    public List<makko.dev.domain.entity.AuditLog> toDomainList(List<makko.dev.infrastructure.persistence.model.AuditLog> l) {
        return l == null ? Collections.emptyList() : l.stream().map(this::toDomain).collect(Collectors.toList());
    }

    public List<makko.dev.infrastructure.persistence.model.AuditLog> toEntityList(List<makko.dev.domain.entity.AuditLog> l) {
        return l == null ? Collections.emptyList() : l.stream().map(this::toEntity).collect(Collectors.toList());
    }
}