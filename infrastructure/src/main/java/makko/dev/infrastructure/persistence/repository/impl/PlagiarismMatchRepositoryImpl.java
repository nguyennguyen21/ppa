package makko.dev.infrastructure.persistence.repository.impl;

import makko.dev.domain.entity.PlagiarismMatch;
import makko.dev.domain.enums.Severity;
import makko.dev.domain.repository.PlagiarismMatchRepository;
import makko.dev.infrastructure.persistence.mapper.PlagiarismMatchMapper;
import makko.dev.infrastructure.persistence.repository.PlagiarismMatchJpaRepository;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

@Repository
public class PlagiarismMatchRepositoryImpl implements PlagiarismMatchRepository {

    private final PlagiarismMatchJpaRepository jpa;
    private final PlagiarismMatchMapper mapper;

    public PlagiarismMatchRepositoryImpl(PlagiarismMatchJpaRepository jpa, PlagiarismMatchMapper mapper) {
        this.jpa = jpa;
        this.mapper = mapper;
    }

    @Override
    public Optional<PlagiarismMatch> findById(Integer id) {
        return jpa.findById(id).map(mapper::toDomain);
    }

    @Override
    public PlagiarismMatch save(PlagiarismMatch d) {
        return mapper.toDomain(jpa.save(mapper.toEntity(d)));
    }

    @Override
    public PlagiarismMatch update(PlagiarismMatch d) {
        return mapper.toDomain(jpa.save(mapper.toEntity(d)));
    }

    @Override
    public void deleteById(Integer id) {
        jpa.deleteById(id);
    }

    @Override
    @Transactional
    public void deleteBySnippetId(Integer snippetId) {
        jpa.deleteByFirstSnippet_CodeIdOrSecondSnippet_CodeId(snippetId, snippetId);
    }

    @Override
    public List<PlagiarismMatch> findByFirstSnippetId(Integer id) {
        return mapper.toDomainList(jpa.findByFirstSnippet_CodeId(id));
    }

    @Override
    public List<PlagiarismMatch> findBySecondSnippetId(Integer id) {
        return mapper.toDomainList(jpa.findBySecondSnippet_CodeId(id));
    }

    @Override
    public List<PlagiarismMatch> findBySeverity(Severity severity) {
        return mapper.toDomainList(jpa.findBySeverityLevel(severity));
    }

    @Override
    public List<PlagiarismMatch> findByIsReviewed(Boolean r) {
        return mapper.toDomainList(jpa.findByIsReviewed(r));
    }

    @Override
    public List<PlagiarismMatch> findBySimilarityPercentageGreaterThan(BigDecimal m) {
        return mapper.toDomainList(jpa.findBySimilarityPercentageGreaterThan(m));
    }

    @Override
    public Optional<PlagiarismMatch> findBySnippetPair(Integer f, Integer s) {
        return jpa.findBySnippetPair(f, s).map(mapper::toDomain);
    }

    @Override
    public List<PlagiarismMatch> findSuspicious(BigDecimal t) {
        return mapper.toDomainList(jpa.findSuspicious(t));
    }

    @Override
    public List<PlagiarismMatch> findByReviewedById(Integer reviewerId) {
        return mapper.toDomainList(jpa.findByReviewedBy_ActorId(reviewerId));
    }

    @Override
    public long countByIsReviewed(Boolean r) {
        return jpa.countByIsReviewed(r);
    }

    @Override
    public long count() {
        return jpa.count();
    }

    @Override
    public long countBySeverity(Severity severity) {
        return jpa.countBySeverityLevel(severity);
    }
}