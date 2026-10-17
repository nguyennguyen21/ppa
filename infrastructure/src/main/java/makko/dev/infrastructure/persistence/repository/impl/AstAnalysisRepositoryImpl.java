package makko.dev.infrastructure.persistence.repository.impl;

import makko.dev.domain.entity.AstAnalysis;
import makko.dev.domain.repository.AstAnalysisRepository;
import makko.dev.infrastructure.persistence.mapper.AstAnalysisMapper;
import makko.dev.infrastructure.persistence.repository.AstAnalysisJpaRepository;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Repository
public class AstAnalysisRepositoryImpl implements AstAnalysisRepository {
    private final AstAnalysisJpaRepository jpa;
    private final AstAnalysisMapper mapper;

    public AstAnalysisRepositoryImpl(AstAnalysisJpaRepository jpa, AstAnalysisMapper mapper) {
        this.jpa = jpa;
        this.mapper = mapper;
    }

    @Override public Optional<AstAnalysis> findById(Integer id) { return jpa.findById(id).map(mapper::toDomain); }
    @Override public List<AstAnalysis> findByCodeSnippetId(Integer id) { return mapper.toDomainList(jpa.findByCodeSnippet_CodeId(id)); }
    @Override public Optional<AstAnalysis> findLatestByCodeSnippetId(Integer id) { return jpa.findLatestByCodeSnippetId(id).map(mapper::toDomain); }
    @Override public Optional<AstAnalysis> findByAstHash(String h) { return jpa.findByAstHash(h).map(mapper::toDomain); }
    @Override public List<AstAnalysis> findByIsValid(Boolean v) { return mapper.toDomainList(jpa.findByIsValid(v)); }
    @Override public AstAnalysis save(AstAnalysis d) { return mapper.toDomain(jpa.save(mapper.toEntity(d))); }
    @Override public AstAnalysis update(AstAnalysis d) { return mapper.toDomain(jpa.save(mapper.toEntity(d))); }
    @Override public void deleteById(Integer id) { jpa.deleteById(id); }
    @Override @Transactional public void deleteByCodeSnippetId(Integer id) { jpa.deleteByCodeSnippet_CodeId(id); }
}