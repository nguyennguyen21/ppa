package makko.dev.infrastructure.persistence.repository.impl;

import makko.dev.domain.entity.CodeFeatureMetrics;
import makko.dev.domain.repository.CodeFeatureMetricsRepository;
import makko.dev.infrastructure.persistence.mapper.CodeFeatureMetricsMapper;
import makko.dev.infrastructure.persistence.repository.CodeFeatureMetricsJpaRepository;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

@Repository
public class CodeFeatureMetricsRepositoryImpl implements CodeFeatureMetricsRepository {
    private final CodeFeatureMetricsJpaRepository jpa;
    private final CodeFeatureMetricsMapper mapper;

    public CodeFeatureMetricsRepositoryImpl(CodeFeatureMetricsJpaRepository jpa, CodeFeatureMetricsMapper mapper) {
        this.jpa = jpa;
        this.mapper = mapper;
    }

    @Override public Optional<CodeFeatureMetrics> findById(Integer id) { return jpa.findById(id).map(mapper::toDomain); }
    @Override
    @Transactional(readOnly = true)
    public Optional<CodeFeatureMetrics> findByCodeSnippetId(Integer id) {
        // mapping trong transaction de proxy CodeSnippet cua metrics duoc khoi tao
        return jpa.findByCodeSnippet_CodeId(id).map(mapper::toDomain);
    }
    @Override public List<CodeFeatureMetrics> findAllByCodeSnippetIdIn(List<Integer> ids) {
        if (ids == null || ids.isEmpty()) return List.of();
        return mapper.toDomainList(jpa.findAllByCodeSnippet_CodeIdIn(ids));
    }
    @Override public List<CodeFeatureMetrics> findAll() { return mapper.toDomainList(jpa.findAll()); }
    @Override public List<CodeFeatureMetrics> findByCyclomaticComplexityGreaterThan(Integer min) { return mapper.toDomainList(jpa.findByCyclomaticComplexityFeatGreaterThan(min)); }
    @Override public List<CodeFeatureMetrics> findByNamingConsistencyGreaterThan(BigDecimal min) { return mapper.toDomainList(jpa.findByFunctionNamingConsistencyGreaterThan(min)); }
    @Override public List<CodeFeatureMetrics> findByCommentRatioGreaterThan(BigDecimal min) { return mapper.toDomainList(jpa.findByCommentRatioGreaterThan(min)); }
    @Override public CodeFeatureMetrics save(CodeFeatureMetrics d) { return mapper.toDomain(jpa.save(mapper.toEntity(d))); }
    @Override public CodeFeatureMetrics update(CodeFeatureMetrics d) { return mapper.toDomain(jpa.save(mapper.toEntity(d))); }
    @Override public void deleteById(Integer id) { jpa.deleteById(id); }
    @Override @Transactional public void deleteByCodeSnippetId(Integer id) { jpa.deleteByCodeSnippet_CodeId(id); }
    @Override public long count() { return jpa.count(); }
}