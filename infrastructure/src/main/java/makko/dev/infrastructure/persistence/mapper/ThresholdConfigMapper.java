package makko.dev.infrastructure.persistence.mapper;

import org.springframework.stereotype.Component;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

@Component
public class ThresholdConfigMapper {
    private final ActorMapper actorMapper;

    public ThresholdConfigMapper(ActorMapper actorMapper) {
        this.actorMapper = actorMapper;
    }

    public makko.dev.domain.entity.ThresholdConfig toDomain(makko.dev.infrastructure.persistence.model.ThresholdConfig jpa) {
        if (jpa == null) return null;
        makko.dev.domain.entity.ThresholdConfig d = new makko.dev.domain.entity.ThresholdConfig();
        d.setConfigId(jpa.getConfigId());
        d.setMethodName(jpa.getMethodName());
        d.setThresholdValue(jpa.getThresholdValue());
        d.setMinThreshold(jpa.getMinThreshold());
        d.setMaxThreshold(jpa.getMaxThreshold());
        d.setIsActive(jpa.getIsActive());
        d.setDescription(jpa.getDescription());
        if (jpa.getCreatedBy() != null) d.setCreatedBy(actorMapper.toDomain(jpa.getCreatedBy()));
        d.setCreatedAt(jpa.getCreatedAt());
        d.setUpdatedAt(jpa.getUpdatedAt());
        return d;
    }

    public makko.dev.infrastructure.persistence.model.ThresholdConfig toEntity(makko.dev.domain.entity.ThresholdConfig d) {
        if (d == null) return null;
        makko.dev.infrastructure.persistence.model.ThresholdConfig jpa = new makko.dev.infrastructure.persistence.model.ThresholdConfig();
        jpa.setConfigId(d.getConfigId());
        jpa.setMethodName(d.getMethodName());
        jpa.setThresholdValue(d.getThresholdValue());
        jpa.setMinThreshold(d.getMinThreshold());
        jpa.setMaxThreshold(d.getMaxThreshold());
        jpa.setIsActive(d.getIsActive());
        jpa.setDescription(d.getDescription());
        if (d.getCreatedBy() != null) jpa.setCreatedBy(actorMapper.toEntity(d.getCreatedBy()));
        jpa.setCreatedAt(d.getCreatedAt());
        jpa.setUpdatedAt(d.getUpdatedAt());
        return jpa;
    }

    public List<makko.dev.domain.entity.ThresholdConfig> toDomainList(List<makko.dev.infrastructure.persistence.model.ThresholdConfig> l) {
        return l == null ? Collections.emptyList() : l.stream().map(this::toDomain).collect(Collectors.toList());
    }

    public List<makko.dev.infrastructure.persistence.model.ThresholdConfig> toEntityList(List<makko.dev.domain.entity.ThresholdConfig> l) {
        return l == null ? Collections.emptyList() : l.stream().map(this::toEntity).collect(Collectors.toList());
    }
}