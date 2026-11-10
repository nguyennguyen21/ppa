package makko.dev.infrastructure.persistence.mapper;

import org.springframework.stereotype.Component;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

@Component
public class ActorMapper {

    public ActorMapper() {
    }

    public makko.dev.domain.entity.Actor toDomain(makko.dev.infrastructure.persistence.model.Actor jpa) {
        if (jpa == null) return null;
        makko.dev.domain.entity.Actor d = new makko.dev.domain.entity.Actor();
        d.setActorId(jpa.getActorId());
        d.setActorCode(jpa.getActorCode());
        d.setActorType(jpa.getActorType());
        d.setDescription(jpa.getDescription());
        d.setIsActive(jpa.getIsActive());
        // code_id column removed from actor table (circular FK eliminated).
        // Actor no longer references CodeSnippet directly.
        d.setCreatedAt(jpa.getCreatedAt());
        d.setUpdatedAt(jpa.getUpdatedAt());
        return d;
    }

    public makko.dev.infrastructure.persistence.model.Actor toEntity(makko.dev.domain.entity.Actor d) {
        if (d == null) return null;
        makko.dev.infrastructure.persistence.model.Actor jpa = new makko.dev.infrastructure.persistence.model.Actor();
        jpa.setActorId(d.getActorId());
        jpa.setActorCode(d.getActorCode());
        jpa.setActorType(d.getActorType());
        jpa.setDescription(d.getDescription());
        jpa.setIsActive(d.getIsActive());
        jpa.setCreatedAt(d.getCreatedAt());
        jpa.setUpdatedAt(d.getUpdatedAt());
        return jpa;
    }

    public List<makko.dev.domain.entity.Actor> toDomainList(List<makko.dev.infrastructure.persistence.model.Actor> l) {
        return l == null ? Collections.emptyList() : l.stream().map(this::toDomain).collect(Collectors.toList());
    }

    public List<makko.dev.infrastructure.persistence.model.Actor> toEntityList(List<makko.dev.domain.entity.Actor> l) {
        return l == null ? Collections.emptyList() : l.stream().map(this::toEntity).collect(Collectors.toList());
    }
}