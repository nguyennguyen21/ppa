package makko.dev.infrastructure.persistence.mapper;

import org.springframework.stereotype.Component;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

@Component
public class SystemStatisticMapper {
    public makko.dev.domain.entity.SystemStatistic toDomain(makko.dev.infrastructure.persistence.model.SystemStatistic jpa) {
        if (jpa == null) return null;
        makko.dev.domain.entity.SystemStatistic d = new makko.dev.domain.entity.SystemStatistic();
        d.setStatId(jpa.getStatId());
        d.setStatDate(jpa.getStatDate());
        d.setStatKey(jpa.getStatKey());
        d.setStatValue(jpa.getStatValue());
        d.setStatDetail(jpa.getStatDetail());
        d.setCreatedAt(jpa.getCreatedAt());
        return d;
    }

    public makko.dev.infrastructure.persistence.model.SystemStatistic toEntity(makko.dev.domain.entity.SystemStatistic d) {
        if (d == null) return null;
        makko.dev.infrastructure.persistence.model.SystemStatistic jpa = new makko.dev.infrastructure.persistence.model.SystemStatistic();
        jpa.setStatId(d.getStatId());
        jpa.setStatDate(d.getStatDate());
        jpa.setStatKey(d.getStatKey());
        jpa.setStatValue(d.getStatValue());
        jpa.setStatDetail(d.getStatDetail());
        jpa.setCreatedAt(d.getCreatedAt());
        return jpa;
    }

    public List<makko.dev.domain.entity.SystemStatistic> toDomainList(List<makko.dev.infrastructure.persistence.model.SystemStatistic> l) {
        return l == null ? Collections.emptyList() : l.stream().map(this::toDomain).collect(Collectors.toList());
    }

    public List<makko.dev.infrastructure.persistence.model.SystemStatistic> toEntityList(List<makko.dev.domain.entity.SystemStatistic> l) {
        return l == null ? Collections.emptyList() : l.stream().map(this::toEntity).collect(Collectors.toList());
    }
}