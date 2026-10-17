package makko.dev.infrastructure.persistence.repository.impl;

import makko.dev.domain.entity.SnippetOverviewCache;
import makko.dev.domain.enums.ActorType;
import makko.dev.domain.enums.SnippetStatus;
import makko.dev.domain.repository.SnippetOverviewCacheRepository;
import makko.dev.infrastructure.persistence.mapper.SnippetOverviewCacheMapper;
import makko.dev.infrastructure.persistence.repository.SnippetOverviewCacheJpaRepository;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Repository
public class SnippetOverviewCacheRepositoryImpl implements SnippetOverviewCacheRepository {

    private final SnippetOverviewCacheJpaRepository jpa;
    private final SnippetOverviewCacheMapper mapper;

    public SnippetOverviewCacheRepositoryImpl(SnippetOverviewCacheJpaRepository jpa, SnippetOverviewCacheMapper mapper) {
        this.jpa = jpa;
        this.mapper = mapper;
    }

    @Override
    public Optional<SnippetOverviewCache> findByCodeId(Integer codeId) {
        return jpa.findById(codeId).map(mapper::toDomain);
    }

    @Override
    public List<SnippetOverviewCache> findAll() {
        return mapper.toDomainList(jpa.findAll());
    }

    @Override
    public SnippetOverviewCache save(SnippetOverviewCache d) {
        return mapper.toDomain(jpa.save(mapper.toEntity(d)));
    }

    @Override
    public SnippetOverviewCache update(SnippetOverviewCache d) {
        return mapper.toDomain(jpa.save(mapper.toEntity(d)));
    }

    @Override
    public void deleteByCodeId(Integer codeId) {
        jpa.deleteById(codeId);
    }

    @Override
    @Transactional
    public void refresh() {
        jpa.refreshCache();
    }

    @Override
    public List<SnippetOverviewCache> findByStatus(SnippetStatus s) {
        return mapper.toDomainList(jpa.findByStatus(s));
    }

    @Override
    public List<SnippetOverviewCache> findByAuthorType(ActorType t) {
        return mapper.toDomainList(jpa.findByAuthorType(t));
    }

    @Override
    public List<SnippetOverviewCache> findByLanguage(String language) {
        return mapper.toDomainList(jpa.findByLanguage(language));
    }

    @Override
    public long count() {
        return jpa.count();
    }
}