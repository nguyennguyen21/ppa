package makko.dev.domain.entity;

import makko.dev.domain.enums.ClusterRole;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public class ClusterMember {

    private Integer clusterMemberId;
    private Cluster cluster;
    private CodeSnippet snippet;
    private ClusterRole roleInCluster;
    private BigDecimal similarityToCenter;
    private LocalDateTime joinedAt;

    public ClusterMember() {}

    public Integer getClusterMemberId() { return clusterMemberId; }
    public void setClusterMemberId(Integer clusterMemberId) { this.clusterMemberId = clusterMemberId; }

    public Cluster getCluster() { return cluster; }
    public void setCluster(Cluster cluster) { this.cluster = cluster; }

    public CodeSnippet getSnippet() { return snippet; }
    public void setSnippet(CodeSnippet snippet) { this.snippet = snippet; }

    public ClusterRole getRoleInCluster() { return roleInCluster; }
    public void setRoleInCluster(ClusterRole roleInCluster) { this.roleInCluster = roleInCluster; }

    public BigDecimal getSimilarityToCenter() { return similarityToCenter; }
    public void setSimilarityToCenter(BigDecimal similarityToCenter) { this.similarityToCenter = similarityToCenter; }

    public LocalDateTime getJoinedAt() { return joinedAt; }
    public void setJoinedAt(LocalDateTime joinedAt) { this.joinedAt = joinedAt; }
}