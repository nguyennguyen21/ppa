package makko.dev.infrastructure.persistence.repository;

import makko.dev.domain.enums.ClusterAlgorithm;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import java.util.List;

@Repository
public interface ClusterJpaRepository extends JpaRepository<makko.dev.infrastructure.persistence.model.Cluster, Integer> {
    List<makko.dev.infrastructure.persistence.model.Cluster> findByClusterAlgorithm(ClusterAlgorithm a);
    List<makko.dev.infrastructure.persistence.model.Cluster> findByIsSuspicious(Boolean s);
}