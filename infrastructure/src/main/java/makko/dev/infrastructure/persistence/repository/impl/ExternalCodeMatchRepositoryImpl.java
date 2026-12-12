package makko.dev.infrastructure.persistence.repository.impl;

import makko.dev.domain.entity.ExternalCodeMatch;
import makko.dev.domain.repository.ExternalCodeMatchRepository;
import makko.dev.infrastructure.persistence.mapper.ExternalCodeMatchMapper;
import makko.dev.infrastructure.persistence.repository.ExternalCodeMatchJpaRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

@Repository
public class ExternalCodeMatchRepositoryImpl implements ExternalCodeMatchRepository {

    private final ExternalCodeMatchJpaRepository jpa;
    private final ExternalCodeMatchMapper mapper;

    public ExternalCodeMatchRepositoryImpl(ExternalCodeMatchJpaRepository jpa,
                                           ExternalCodeMatchMapper mapper) {
        this.jpa = jpa;
        this.mapper = mapper;
    }

    @Override public ExternalCodeMatch save(ExternalCodeMatch match) { return mapper.toDomain(jpa.save(mapper.toEntity(match))); }
    @Override public ExternalCodeMatch update(ExternalCodeMatch match) { return mapper.toDomain(jpa.save(mapper.toEntity(match))); }
    @Override public Optional<ExternalCodeMatch> findById(Long id) { return jpa.findById(id).map(mapper::toDomain); }
    @Override public List<ExternalCodeMatch> findBySearchJobId(Long searchJobId) { return mapper.toDomainList(jpa.findBySearchJob_Id(searchJobId)); }
    @Override public List<ExternalCodeMatch> findBySearchJobIdOrderBySimilarityScoreDesc(Long searchJobId) { return mapper.toDomainList(jpa.findBySearchJob_IdOrderBySimilarityScoreDesc(searchJobId)); }
    @Override public List<ExternalCodeMatch> findTopBySearchJobId(Long searchJobId, int limit) { return mapper.toDomainList(jpa.findBySearchJob_IdOrderBySimilarityScoreDesc(searchJobId, PageRequest.of(0, limit))); }
    @Override public List<ExternalCodeMatch> findBySourceId(Long sourceId) { return mapper.toDomainList(jpa.findBySource_Id(sourceId)); }
    @Override public List<ExternalCodeMatch> findBySimilarityScoreGreaterThan(BigDecimal minScore) { return mapper.toDomainList(jpa.findBySimilarityScoreGreaterThan(minScore)); }
    @Override public long countBySearchJobId(Long searchJobId) { return jpa.countBySearchJob_Id(searchJobId); }
    @Override public void deleteById(Long id) { jpa.deleteById(id); }
    @Override @Transactional public void deleteBySearchJobId(Long searchJobId) { jpa.deleteBySearchJob_Id(searchJobId); }
}
