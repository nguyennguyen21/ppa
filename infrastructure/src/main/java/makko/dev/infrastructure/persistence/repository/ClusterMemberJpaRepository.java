package makko.dev.infrastructure.persistence.repository;

import makko.dev.domain.enums.ClusterRole;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import java.util.List;
import java.util.Optional;

@Repository
public interface ClusterMemberJpaRepository extends JpaRepository<makko.dev.infrastructure.persistence.model.ClusterMember, Integer> {
    List<makko.dev.infrastructure.persistence.model.ClusterMember> findByCluster_ClusterId(Integer id);
    List<makko.dev.infrastructure.persistence.model.ClusterMember> findBySnippet_CodeId(Integer id);
    List<makko.dev.infrastructure.persistence.model.ClusterMember> findByCluster_ClusterIdAndRoleInCluster(Integer id, ClusterRole r);

    @Query("SELECT m FROM makko.dev.infrastructure.persistence.model.ClusterMember m WHERE m.cluster.clusterId = :id AND m.roleInCluster = :role")
    Optional<makko.dev.infrastructure.persistence.model.ClusterMember> findOriginalOfCluster(@Param("id") Integer id, @Param("role") ClusterRole role);

    @Query("SELECT m FROM makko.dev.infrastructure.persistence.model.ClusterMember m WHERE m.cluster.clusterId = :id AND m.roleInCluster = :role")
    List<makko.dev.infrastructure.persistence.model.ClusterMember> findSuspectsOfCluster(@Param("id") Integer id, @Param("role") ClusterRole role);

    void deleteByCluster_ClusterId(Integer id);
    long countByCluster_ClusterId(Integer id);
}