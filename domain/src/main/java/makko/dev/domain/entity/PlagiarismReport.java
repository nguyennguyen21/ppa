package makko.dev.domain.entity;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public class PlagiarismReport {

    private Integer plagiarismReportsId;
    private String reportName;
    private String assignmentId;
    private Integer totalCodesnippetsSubmissions;
    private Long totalCodesnippetsComparisons;
    private Long totalUniqueComparisons;
    private BigDecimal plagiarism;
    private BigDecimal avgPlagiarism;
    private BigDecimal innocent;
    private Integer suspiciousCount;
    private Integer confirmedCount;
    private BigDecimal executionTimeMs;
    private Actor generatedBy;
    private String reportJson;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    // Relationships
    private List<PlagiarismCase> cases = new ArrayList<>();
    private List<Cluster> clusters = new ArrayList<>();

    public PlagiarismReport() {}

    public Integer getPlagiarismReportsId() { return plagiarismReportsId; }
    public void setPlagiarismReportsId(Integer plagiarismReportsId) { this.plagiarismReportsId = plagiarismReportsId; }

    public String getReportName() { return reportName; }
    public void setReportName(String reportName) { this.reportName = reportName; }

    public String getAssignmentId() { return assignmentId; }
    public void setAssignmentId(String assignmentId) { this.assignmentId = assignmentId; }

    public Integer getTotalCodesnippetsSubmissions() { return totalCodesnippetsSubmissions; }
    public void setTotalCodesnippetsSubmissions(Integer totalCodesnippetsSubmissions) { this.totalCodesnippetsSubmissions = totalCodesnippetsSubmissions; }

    public Long getTotalCodesnippetsComparisons() { return totalCodesnippetsComparisons; }
    public void setTotalCodesnippetsComparisons(Long totalCodesnippetsComparisons) { this.totalCodesnippetsComparisons = totalCodesnippetsComparisons; }

    public Long getTotalUniqueComparisons() { return totalUniqueComparisons; }
    public void setTotalUniqueComparisons(Long totalUniqueComparisons) { this.totalUniqueComparisons = totalUniqueComparisons; }

    public BigDecimal getPlagiarism() { return plagiarism; }
    public void setPlagiarism(BigDecimal plagiarism) { this.plagiarism = plagiarism; }

    public BigDecimal getAvgPlagiarism() { return avgPlagiarism; }
    public void setAvgPlagiarism(BigDecimal avgPlagiarism) { this.avgPlagiarism = avgPlagiarism; }

    public BigDecimal getInnocent() { return innocent; }
    public void setInnocent(BigDecimal innocent) { this.innocent = innocent; }

    public Integer getSuspiciousCount() { return suspiciousCount; }
    public void setSuspiciousCount(Integer suspiciousCount) { this.suspiciousCount = suspiciousCount; }

    public Integer getConfirmedCount() { return confirmedCount; }
    public void setConfirmedCount(Integer confirmedCount) { this.confirmedCount = confirmedCount; }

    public BigDecimal getExecutionTimeMs() { return executionTimeMs; }
    public void setExecutionTimeMs(BigDecimal executionTimeMs) { this.executionTimeMs = executionTimeMs; }

    public Actor getGeneratedBy() { return generatedBy; }
    public void setGeneratedBy(Actor generatedBy) { this.generatedBy = generatedBy; }

    public String getReportJson() { return reportJson; }
    public void setReportJson(String reportJson) { this.reportJson = reportJson; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }

    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }

    public List<PlagiarismCase> getCases() { return cases; }
    public void setCases(List<PlagiarismCase> cases) { this.cases = cases; }

    public List<Cluster> getClusters() { return clusters; }
    public void setClusters(List<Cluster> clusters) { this.clusters = clusters; }
}