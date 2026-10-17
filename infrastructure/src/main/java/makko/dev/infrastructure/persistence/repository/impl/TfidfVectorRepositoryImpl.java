package makko.dev.infrastructure.persistence.repository.impl;

import makko.dev.domain.entity.TfidfVector;
import makko.dev.domain.repository.TfidfVectorRepository;
import makko.dev.infrastructure.persistence.mapper.TfidfVectorMapper;
import makko.dev.infrastructure.persistence.repository.TfidfVectorJpaRepository;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

@Repository
public class TfidfVectorRepositoryImpl implements TfidfVectorRepository {

    private final TfidfVectorJpaRepository jpa;
    private final TfidfVectorMapper mapper;

    public TfidfVectorRepositoryImpl(TfidfVectorJpaRepository jpa, TfidfVectorMapper mapper) {
        this.jpa = jpa;
        this.mapper = mapper;
    }

    @Override
    public Optional<TfidfVector> findById(Integer id) {
        return jpa.findById(id).map(mapper::toDomain);
    }

    @Override
    public TfidfVector save(TfidfVector d) {
        return mapper.toDomain(jpa.save(mapper.toEntity(d)));
    }

    @Override
    public List<TfidfVector> saveAll(List<TfidfVector> vectors) {
        return mapper.toDomainList(jpa.saveAll(mapper.toEntityList(vectors)));
    }

    @Override
    public void deleteById(Integer id) {
        jpa.deleteById(id);
    }

    @Override
    public List<TfidfVector> findByCodeSnippetId(Integer id) {
        return mapper.toDomainList(jpa.findByCodeSnippet_CodeId(id));
    }

    @Override
    public List<TfidfVector> findByCodeSnippetIdOrderByScoreDesc(Integer id) {
        return mapper.toDomainList(jpa.findByCodeSnippet_CodeIdOrderByTfidfScoreDesc(id));
    }

    @Override
    public List<TfidfVector> findByTerm(String term) {
        return mapper.toDomainList(jpa.findByTerm(term));
    }

    @Override
    public List<TfidfVector> findByTfidfScoreGreaterThan(BigDecimal minScore) {
        return mapper.toDomainList(jpa.findByTfidfScoreGreaterThan(minScore));
    }

    @Override
    @Transactional
    public void deleteByCodeSnippetId(Integer id) {
        jpa.deleteByCodeSnippet_CodeId(id);
    }

    @Override
    public long countDistinctTerms() {
        return jpa.countDistinctTerms();
    }

    @Override
    public long countDistinctCodeSnippets() {
        return jpa.countDistinctCodeSnippets();
    }
}