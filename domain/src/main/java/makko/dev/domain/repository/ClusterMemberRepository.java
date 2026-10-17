package makko.dev.domain.repository;

import makko.dev.domain.entity.ClusterMember;
import makko.dev.domain.enums.ClusterRole;
import java.util.List;
import java.util.Optional;

public interface ClusterMemberRepository {
    Optional<ClusterMember> findById(Integer clusterMemberId);
    List<ClusterMember> findByClusterId(Integer clusterId);
    List<ClusterMember> findBySnippetId(Integer snippetId);
    List<ClusterMember> findByClusterIdAndRole(Integer clusterId, ClusterRole role);
    Optional<ClusterMember> findOriginalOfCluster(Integer clusterId);
    List<ClusterMember> findSuspectsOfCluster(Integer clusterId);

    List<ClusterMember> findAll();

    List<ClusterMember> findAll(int limit, int offset);

    ClusterMember save(ClusterMember member);
    List<ClusterMember> saveAll(List<ClusterMember> members);

    ClusterMember update(ClusterMember d);

    void deleteById(Integer clusterMemberId);
    void deleteByClusterId(Integer clusterId);
    long countByClusterId(Integer clusterId);

    long count();
}