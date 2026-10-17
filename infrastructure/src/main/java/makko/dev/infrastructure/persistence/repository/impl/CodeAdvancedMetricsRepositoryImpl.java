package makko.dev.infrastructure.persistence.repository.impl;

import makko.dev.domain.entity.CodeAdvancedMetrics;
import makko.dev.domain.repository.CodeAdvancedMetricsRepository;
import makko.dev.infrastructure.persistence.mapper.CodeAdvancedMetricsMapper;
import makko.dev.infrastructure.persistence.repository.CodeAdvancedMetricsJpaRepository;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Repository
public class CodeAdvancedMetricsRepositoryImpl implements CodeAdvancedMetricsRepository {
    private final CodeAdvancedMetricsJpaRepository jpa;
    private final CodeAdvancedMetricsMapper mapper;

    public CodeAdvancedMetricsRepositoryImpl(CodeAdvancedMetricsJpaRepository jpa, CodeAdvancedMetricsMapper mapper) {
        this.jpa = jpa;
        this.mapper = mapper;
    }

    @Override public Optional<CodeAdvancedMetrics> findById(Integer id) { return jpa.findById(id).map(mapper::toDomain); }
    @Override public List<CodeAdvancedMetrics> findByCodeSnippetId(Integer id) { return mapper.toDomainList(jpa.findByCodeSnippet_CodeId(id)); }
    @Override public Optional<CodeAdvancedMetrics> findLatestByCodeSnippetId(Integer id) { return jpa.findLatestByCodeSnippetId(id).map(mapper::toDomain); }
    @Override public CodeAdvancedMetrics save(CodeAdvancedMetrics d) { return mapper.toDomain(jpa.save(mapper.toEntity(d))); }
    @Override public void deleteById(Integer id) { jpa.deleteById(id); }
    @Override @Transactional public void deleteByCodeSnippetId(Integer id) { jpa.deleteByCodeSnippet_CodeId(id); }
}