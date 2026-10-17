package makko.dev.infrastructure.persistence.repository.impl;

import makko.dev.domain.entity.Cluster;
import makko.dev.domain.enums.ClusterAlgorithm;
import makko.dev.domain.repository.ClusterRepository;
import makko.dev.infrastructure.persistence.mapper.ClusterMapper;
import makko.dev.infrastructure.persistence.repository.ClusterJpaRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Repository
public class ClusterRepositoryImpl implements ClusterRepository {

    private final ClusterJpaRepository jpa;
    private final ClusterMapper mapper;

    public ClusterRepositoryImpl(ClusterJpaRepository jpa, ClusterMapper mapper) {
        this.jpa = jpa;
        this.mapper = mapper;
    }

    @Override
    public Optional<Cluster> findById(Integer id) {
        return jpa.findById(id).map(mapper::toDomain);
    }

    @Override
    public List<Cluster> findAll() {
        return mapper.toDomainList(jpa.findAll());
    }

    @Override
    public List<Cluster> findAll(int limit, int offset) {
        int p = limit > 0 ? offset / limit : 0;
        return mapper.toDomainList(jpa.findAll(PageRequest.of(p, Math.max(limit, 1))).getContent());
    }

    @Override
    public Cluster save(Cluster d) {
        return mapper.toDomain(jpa.save(mapper.toEntity(d)));
    }

    @Override
    public Cluster update(Cluster d) {
        return mapper.toDomain(jpa.save(mapper.toEntity(d)));
    }

    @Override
    public void deleteById(Integer id) {
        jpa.deleteById(id);
    }

    @Override
    public List<Cluster> findByReportId(Integer id) {
        return mapper.toDomainList(jpa.findByReport_PlagiarismReportsId(id));
    }

    @Override
    public List<Cluster> findByAlgorithm(ClusterAlgorithm algorithm) {
        return findByClusterAlgorithm(algorithm);
    }

    @Override
    public List<Cluster> findByClusterAlgorithm(ClusterAlgorithm a) {
        return mapper.toDomainList(jpa.findByClusterAlgorithm(a));
    }

    @Override
    public List<Cluster> findByIsSuspicious(Boolean s) {
        return mapper.toDomainList(jpa.findByIsSuspicious(s));
    }

    @Override
    public List<Cluster> findSuspiciousClustersByReportId(Integer id) {
        return mapper.toDomainList(jpa.findSuspiciousClustersByReportId(id));
    }

    @Override
    @Transactional
    public void deleteByReportId(Integer id) {
        jpa.deleteByReport_PlagiarismReportsId(id);
    }

    @Override
    public long countByReportId(Integer id) {
        return jpa.countByReport_PlagiarismReportsId(id);
    }

    @Override
    public long count() {
        return jpa.count();
    }
}