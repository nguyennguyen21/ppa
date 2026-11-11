package makko.dev.infrastructure.persistence.repository.impl;

import makko.dev.domain.entity.Actor;
import makko.dev.domain.enums.ActorType;
import makko.dev.domain.repository.ActorRepository;
import makko.dev.infrastructure.persistence.mapper.ActorMapper;
import makko.dev.infrastructure.persistence.repository.ActorJpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public class ActorRepositoryImpl implements ActorRepository {
    private final ActorJpaRepository jpa;
    private final ActorMapper mapper;

    public ActorRepositoryImpl(ActorJpaRepository jpa, ActorMapper mapper) {
        this.jpa = jpa;
        this.mapper = mapper;
    }

    @Override public Optional<Actor> findById(Integer id) { return jpa.findById(id).map(mapper::toDomain); }
    @Override public Optional<Actor> findByIdWithCodeSnippet(Integer id) { return jpa.findWithCodeSnippetByActorId(id).map(mapper::toDomainWithCodeSnippet); }
    @Override public Optional<Actor> findByActorCode(String code) { return jpa.findByActorCode(code).map(mapper::toDomain); }
    @Override public List<Actor> findAll() { return mapper.toDomainList(jpa.findAll()); }
    @Override public List<Actor> findByActorType(ActorType t) { return mapper.toDomainList(jpa.findByActorType(t)); }
    @Override public List<Actor> findByIsActive(Boolean a) { return mapper.toDomainList(jpa.findByIsActive(a)); }
    @Override public Actor save(Actor d) { return mapper.toDomain(jpa.save(mapper.toEntity(d))); }
    @Override public Actor update(Actor d) { return mapper.toDomain(jpa.save(mapper.toEntity(d))); }
    @Override public void deleteById(Integer id) { jpa.deleteById(id); }
    @Override public long count() { return jpa.count(); }
    @Override public boolean existsByActorCode(String code) { return jpa.existsByActorCode(code); }
}