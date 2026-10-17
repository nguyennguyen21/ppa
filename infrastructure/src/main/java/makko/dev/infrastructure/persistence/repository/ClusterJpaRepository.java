package makko.dev.infrastructure.persistence.repository;

import makko.dev.domain.enums.ClusterAlgorithm;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import java.util.List;

@Repository
public interface ClusterJpaRepository extends JpaRepository<makko.dev.infrastructure.persistence.model.Cluster, Integer> {
    List<makko.dev.infrastructure.persistence.model.Cluster> findByReport_PlagiarismReportsId(Integer id);
    List<makko.dev.infrastructure.persistence.model.Cluster> findByClusterAlgorithm(ClusterAlgorithm a);
    List<makko.dev.infrastructure.persistence.model.Cluster> findByIsSuspicious(Boolean s);

    @Query("SELECT c FROM makko.dev.infrastructure.persistence.model.Cluster c WHERE c.report.plagiarismReportsId = :id AND c.isSuspicious = true")
    List<makko.dev.infrastructure.persistence.model.Cluster> findSuspiciousClustersByReportId(@Param("id") Integer id);

    void deleteByReport_PlagiarismReportsId(Integer id);
    long countByReport_PlagiarismReportsId(Integer id);
}