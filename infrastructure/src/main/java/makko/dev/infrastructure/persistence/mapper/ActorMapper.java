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

    /**
     * Maps an actor whose {@code authoredSnippets} were eagerly fetched.
     *
     * <p>Actors no longer own a {@code code_id} column, so the legacy
     * {@code ActorResponse.codeId} contract is resolved from the inverse
     * relation instead. Only the snippet id is mapped (as a stub) to avoid the
     * previous actor &lt;-&gt; snippet recursion; the latest authored snippet wins
     * when an actor has more than one submission.</p>
     */
    public makko.dev.domain.entity.Actor toDomainWithCodeSnippet(makko.dev.infrastructure.persistence.model.Actor jpa) {
        makko.dev.domain.entity.Actor d = toDomain(jpa);
        if (d == null || jpa.getAuthoredSnippets() == null || jpa.getAuthoredSnippets().isEmpty()) {
            return d;
        }
        jpa.getAuthoredSnippets().stream()
                .map(makko.dev.infrastructure.persistence.model.CodeSnippet::getCodeId)
                .filter(java.util.Objects::nonNull)
                .max(Integer::compareTo)
                .ifPresent(codeId -> {
                    makko.dev.domain.entity.CodeSnippet stub = new makko.dev.domain.entity.CodeSnippet();
                    stub.setCodeId(codeId);
                    d.setCodeSnippet(stub);
                });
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