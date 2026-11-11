package makko.dev.infrastructure.persistence.repository;

import makko.dev.domain.enums.ActorType;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.List;
import java.util.Optional;

@Repository
public interface ActorJpaRepository extends JpaRepository<makko.dev.infrastructure.persistence.model.Actor, Integer> {
    Optional<makko.dev.infrastructure.persistence.model.Actor> findByActorCode(String actorCode);
    List<makko.dev.infrastructure.persistence.model.Actor> findByActorType(ActorType type);
    List<makko.dev.infrastructure.persistence.model.Actor> findByIsActive(Boolean isActive);
    boolean existsByActorCode(String actorCode);

    // The old actor.code_id FK was removed when the circular actor <-> snippet
    // relationship was eliminated. Actor now owns the relationship through the
    // inverse `authoredSnippets` collection, so the graph must use that attribute.
    @EntityGraph(attributePaths = "authoredSnippets")
    Optional<makko.dev.infrastructure.persistence.model.Actor> findWithCodeSnippetByActorId(Integer actorId);
}