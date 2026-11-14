package makko.dev.infrastructure.persistence.repository.impl;

import makko.dev.domain.entity.SimilarityResult;
import makko.dev.domain.enums.MethodType;
import makko.dev.domain.repository.SimilarityResultRepository;
import makko.dev.infrastructure.persistence.mapper.SimilarityResultMapper;
import makko.dev.infrastructure.persistence.repository.SimilarityResultJpaRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

@Repository
public class SimilarityResultRepositoryImpl implements SimilarityResultRepository {
    private final SimilarityResultJpaRepository jpa;
    private final SimilarityResultMapper mapper;

    public SimilarityResultRepositoryImpl(SimilarityResultJpaRepository jpa, SimilarityResultMapper mapper) {
        this.jpa = jpa;
        this.mapper = mapper;
    }

    @Override public Optional<SimilarityResult> findById(Integer id) { return jpa.findById(id).map(mapper::toDomain); }
    @Override public List<SimilarityResult> findByFirstSnippetId(Integer id) { return mapper.toDomainList(jpa.findByFirstSnippet_CodeId(id)); }
    @Override public List<SimilarityResult> findBySecondSnippetId(Integer id) { return mapper.toDomainList(jpa.findBySecondSnippet_CodeId(id)); }
    @Override public List<SimilarityResult> findBySnippetPair(Integer f, Integer s) { return mapper.toDomainList(jpa.findBySnippetPair(f, s)); }
    @Override public Optional<SimilarityResult> findBySnippetPairAndMethod(Integer f, Integer s, MethodType m) { return jpa.findBySnippetPairAndMethod(f, s, m).map(mapper::toDomain); }
    @Override public List<SimilarityResult> findByMethodType(MethodType m) { return mapper.toDomainList(jpa.findByMethodType(m)); }
    @Override public List<SimilarityResult> findBySimScoreGreaterThan(BigDecimal m) { return mapper.toDomainList(jpa.findBySimScoreGreaterThan(m)); }
    @Override public List<SimilarityResult> findByThresholdPassed(Boolean p) { return mapper.toDomainList(jpa.findByThresholdPassed(p)); }
    @Override public List<SimilarityResult> findTopBySimScore(int limit) { return mapper.toDomainList(jpa.findTopBySimScore(PageRequest.of(0, limit)).getContent()); }
    @Override public List<SimilarityResult> findByAssignmentId(String assignmentId) { return mapper.toDomainList(jpa.findByAssignmentId(assignmentId)); }
    @Override public SimilarityResult save(SimilarityResult d) { return mapper.toDomain(jpa.save(mapper.toEntity(d))); }
    @Override public SimilarityResult update(SimilarityResult d) { return mapper.toDomain(jpa.save(mapper.toEntity(d))); }
    @Override public void deleteById(Integer id) { jpa.deleteById(id); }
    @Override @Transactional public void deleteBySnippetId(Integer id) { jpa.deleteByFirstSnippet_CodeIdOrSecondSnippet_CodeId(id, id); }
    @Override public long count() { return jpa.count(); }
}