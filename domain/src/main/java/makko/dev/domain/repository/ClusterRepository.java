package makko.dev.domain.repository;

import makko.dev.domain.entity.Cluster;
import makko.dev.domain.enums.ClusterAlgorithm;
import java.util.List;
import java.util.Optional;

public interface ClusterRepository {
    Optional<Cluster> findById(Integer clusterId);
    List<Cluster> findByReportId(Integer reportId);
    List<Cluster> findByAlgorithm(ClusterAlgorithm algorithm);

    List<Cluster> findByClusterAlgorithm(ClusterAlgorithm a);

    List<Cluster> findByIsSuspicious(Boolean isSuspicious);
    List<Cluster> findSuspiciousClustersByReportId(Integer reportId);

    List<Cluster> findAll();

    List<Cluster> findAll(int limit, int offset);

    Cluster save(Cluster cluster);
    Cluster update(Cluster cluster);
    void deleteById(Integer clusterId);
    void deleteByReportId(Integer reportId);
    long countByReportId(Integer reportId);

    long count();
}