package makko.dev.domain.repository;

import makko.dev.domain.entity.Actor;
import makko.dev.domain.enums.ActorType;
import java.util.List;
import java.util.Optional;

public interface ActorRepository {
    Optional<Actor> findById(Integer actorId);
    Optional<Actor> findByIdWithCodeSnippet(Integer actorId);
    Optional<Actor> findByActorCode(String actorCode);
    List<Actor> findAll();
    List<Actor> findByActorType(ActorType type);
    List<Actor> findByIsActive(Boolean isActive);
    Actor save(Actor actor);
    Actor update(Actor actor);
    void deleteById(Integer actorId);
    long count();
    boolean existsByActorCode(String actorCode);
}