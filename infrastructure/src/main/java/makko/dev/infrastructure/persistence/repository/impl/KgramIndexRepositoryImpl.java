package makko.dev.infrastructure.persistence.repository.impl;

import makko.dev.domain.entity.KgramIndex;
import makko.dev.domain.repository.KgramIndexRepository;
import makko.dev.infrastructure.persistence.mapper.KgramIndexMapper;
import makko.dev.infrastructure.persistence.repository.KgramIndexJpaRepository;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Repository
public class KgramIndexRepositoryImpl implements KgramIndexRepository {
    private final KgramIndexJpaRepository jpa;
    private final KgramIndexMapper mapper;

    public KgramIndexRepositoryImpl(KgramIndexJpaRepository jpa, KgramIndexMapper mapper) {
        this.jpa = jpa;
        this.mapper = mapper;
    }

    @Override public Optional<KgramIndex> findById(Integer id) { return jpa.findById(id).map(mapper::toDomain); }
    @Override public List<KgramIndex> findByCodeSnippetId(Integer id) { return mapper.toDomainList(jpa.findByCodeSnippet_CodeId(id)); }
    @Override public List<KgramIndex> findByKgramHash(String h) { return mapper.toDomainList(jpa.findByKgramHash(h)); }
    @Override public List<KgramIndex> findByKgramHashAndSize(String h, Integer s) { return mapper.toDomainList(jpa.findByKgramHashAndKgram_KgramSize(h, s)); }
    @Override public List<KgramIndex> findByKgramSize(Integer s) { return mapper.toDomainList(jpa.findByKgram_KgramSize(s)); }
    @Override public KgramIndex save(KgramIndex d) { return mapper.toDomain(jpa.save(mapper.toEntity(d))); }
    @Override public List<KgramIndex> saveAll(List<KgramIndex> list) { return mapper.toDomainList(jpa.saveAll(mapper.toEntityList(list))); }
    @Override public void deleteById(Integer id) { jpa.deleteById(id); }
    @Override @Transactional public void deleteByCodeSnippetId(Integer id) { jpa.deleteByCodeSnippet_CodeId(id); }
    @Override public long countByCodeSnippetId(Integer id) { return jpa.countByCodeSnippet_CodeId(id); }
    @Override public long countByKgramHash(String h) { return jpa.countByKgramHash(h); }
}