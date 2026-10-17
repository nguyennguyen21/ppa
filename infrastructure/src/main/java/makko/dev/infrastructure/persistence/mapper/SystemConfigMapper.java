package makko.dev.infrastructure.persistence.mapper;
import org.springframework.stereotype.Component;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

@Component
public class SystemConfigMapper {
    private final ActorMapper actorMapper;
    public SystemConfigMapper(ActorMapper actorMapper) { this.actorMapper = actorMapper; }

    public makko.dev.domain.entity.SystemConfig toDomain(makko.dev.infrastructure.persistence.model.SystemConfig jpa) {
        if (jpa == null) return null;
        makko.dev.domain.entity.SystemConfig d = new makko.dev.domain.entity.SystemConfig();
        d.setConfigKey(jpa.getConfigKey());
        d.setConfigValue(jpa.getConfigValue());
        d.setConfigType(jpa.getConfigType());
        d.setDescription(jpa.getDescription());
        d.setIsEditable(jpa.getIsEditable());
        if (jpa.getUpdatedBy() != null) d.setUpdatedBy(actorMapper.toDomain(jpa.getUpdatedBy()));
        d.setCreatedAt(jpa.getCreatedAt());
        d.setUpdatedAt(jpa.getUpdatedAt());
        return d;
    }

    public makko.dev.infrastructure.persistence.model.SystemConfig toEntity(makko.dev.domain.entity.SystemConfig d) {
        if (d == null) return null;
        makko.dev.infrastructure.persistence.model.SystemConfig jpa = new makko.dev.infrastructure.persistence.model.SystemConfig();
        jpa.setConfigKey(d.getConfigKey());
        jpa.setConfigValue(d.getConfigValue());
        jpa.setConfigType(d.getConfigType());
        jpa.setDescription(d.getDescription());
        jpa.setIsEditable(d.getIsEditable());
        if (d.getUpdatedBy() != null) jpa.setUpdatedBy(actorMapper.toEntity(d.getUpdatedBy()));
        jpa.setCreatedAt(d.getCreatedAt());
        jpa.setUpdatedAt(d.getUpdatedAt());
        return jpa;
    }

    public List<makko.dev.domain.entity.SystemConfig> toDomainList(List<makko.dev.infrastructure.persistence.model.SystemConfig> l) {
        return l == null ? Collections.emptyList() : l.stream().map(this::toDomain).collect(Collectors.toList());
    }

    public List<makko.dev.infrastructure.persistence.model.SystemConfig> toEntityList(List<makko.dev.domain.entity.SystemConfig> l) {
        return l == null ? Collections.emptyList() : l.stream().map(this::toEntity).collect(Collectors.toList());
    }
}