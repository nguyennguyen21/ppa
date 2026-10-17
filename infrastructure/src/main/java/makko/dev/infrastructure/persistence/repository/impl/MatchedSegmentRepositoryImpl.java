package makko.dev.infrastructure.persistence.repository.impl;

import makko.dev.domain.entity.MatchedSegment;
import makko.dev.domain.enums.MatchType;
import makko.dev.domain.repository.MatchedSegmentRepository;
import makko.dev.infrastructure.persistence.mapper.MatchedSegmentMapper;
import makko.dev.infrastructure.persistence.repository.MatchedSegmentJpaRepository;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

@Repository
public class MatchedSegmentRepositoryImpl implements MatchedSegmentRepository {
    private final MatchedSegmentJpaRepository jpa;
    private final MatchedSegmentMapper mapper;

    public MatchedSegmentRepositoryImpl(MatchedSegmentJpaRepository jpa, MatchedSegmentMapper mapper) {
        this.jpa = jpa;
        this.mapper = mapper;
    }

    @Override public Optional<MatchedSegment> findById(Integer id) { return jpa.findById(id).map(mapper::toDomain); }
    @Override public List<MatchedSegment> findByFirstSnippetId(Integer id) { return mapper.toDomainList(jpa.findByFirstSnippet_CodeId(id)); }
    @Override public List<MatchedSegment> findBySecondSnippetId(Integer id) { return mapper.toDomainList(jpa.findBySecondSnippet_CodeId(id)); }
    @Override public List<MatchedSegment> findBySnippetPair(Integer f, Integer s) { return mapper.toDomainList(jpa.findBySnippetPair(f, s)); }
    @Override public List<MatchedSegment> findByMatchType(MatchType t) { return mapper.toDomainList(jpa.findByMatchType(t)); }
    @Override public List<MatchedSegment> findBySimilarityScoreGreaterThan(BigDecimal m) { return mapper.toDomainList(jpa.findBySimilarityScoreGreaterThan(m)); }
    @Override public List<MatchedSegment> findByIsConfirmed(Boolean c) { return mapper.toDomainList(jpa.findByIsConfirmed(c)); }
    @Override public List<MatchedSegment> findByConfirmedById(Integer id) { return mapper.toDomainList(jpa.findByConfirmedBy_ActorId(id)); }
    @Override public MatchedSegment save(MatchedSegment d) { return mapper.toDomain(jpa.save(mapper.toEntity(d))); }
    @Override public MatchedSegment update(MatchedSegment d) { return mapper.toDomain(jpa.save(mapper.toEntity(d))); }
    @Override public void deleteById(Integer id) { jpa.deleteById(id); }
    @Override @Transactional public void deleteBySnippetId(Integer id) { jpa.deleteByFirstSnippet_CodeIdOrSecondSnippet_CodeId(id, id); }
}