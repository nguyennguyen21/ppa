package makko.dev.domain.entity;

import makko.dev.domain.enums.ClusterAlgorithm;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public class Cluster {

    private Integer clusterId;
    private PlagiarismReport report;
    private String clusterName;
    private ClusterAlgorithm clusterAlgorithm;
    private BigDecimal averageSimilarity;
    private Integer memberCount;
    private BigDecimal density;
    private Boolean isSuspicious;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    // Relationships
    private List<ClusterMember> members = new ArrayList<>();

    public Cluster() {}

    public Integer getClusterId() { return clusterId; }
    public void setClusterId(Integer clusterId) { this.clusterId = clusterId; }

    public PlagiarismReport getReport() { return report; }
    public void setReport(PlagiarismReport report) { this.report = report; }

    public String getClusterName() { return clusterName; }
    public void setClusterName(String clusterName) { this.clusterName = clusterName; }

    public ClusterAlgorithm getClusterAlgorithm() { return clusterAlgorithm; }
    public void setClusterAlgorithm(ClusterAlgorithm clusterAlgorithm) { this.clusterAlgorithm = clusterAlgorithm; }

    public BigDecimal getAverageSimilarity() { return averageSimilarity; }
    public void setAverageSimilarity(BigDecimal averageSimilarity) { this.averageSimilarity = averageSimilarity; }

    public Integer getMemberCount() { return memberCount; }
    public void setMemberCount(Integer memberCount) { this.memberCount = memberCount; }

    public BigDecimal getDensity() { return density; }
    public void setDensity(BigDecimal density) { this.density = density; }

    public Boolean getIsSuspicious() { return isSuspicious; }
    public void setIsSuspicious(Boolean isSuspicious) { this.isSuspicious = isSuspicious; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }

    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }

    public List<ClusterMember> getMembers() { return members; }
    public void setMembers(List<ClusterMember> members) { this.members = members; }
}