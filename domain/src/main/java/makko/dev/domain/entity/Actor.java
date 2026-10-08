package makko.dev.domain.entity;

import makko.dev.domain.enums.ActorType;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public class Actor {

    private Integer actorId;
    private String actorCode;
    private ActorType actorType;
    private String description;
    private Boolean isActive;
    private CodeSnippet codeSnippet;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    // Relationships
    private List<CodeSnippet> authoredSnippets = new ArrayList<>();
    private List<MatchedSegment> confirmedSegments = new ArrayList<>();
    private List<PlagiarismMatch> reviewedPlagiarismMatches = new ArrayList<>();
    private List<PlagiarismReport> generatedReports = new ArrayList<>();
    private List<PlagiarismCase> assignedCases = new ArrayList<>();
    private List<ThresholdConfig> createdThresholds = new ArrayList<>();
    private List<Orchestrator> triggeredOrchestrators = new ArrayList<>();
    private List<SystemConfig> updatedConfigs = new ArrayList<>();
    private List<AuditLog> auditLogs = new ArrayList<>();

    public Actor() {}

    public Integer getActorId() { return actorId; }
    public void setActorId(Integer actorId) { this.actorId = actorId; }

    public String getActorCode() { return actorCode; }
    public void setActorCode(String actorCode) { this.actorCode = actorCode; }

    public ActorType getActorType() { return actorType; }
    public void setActorType(ActorType actorType) { this.actorType = actorType; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public Boolean getIsActive() { return isActive; }
    public void setIsActive(Boolean isActive) { this.isActive = isActive; }

    public CodeSnippet getCodeSnippet() { return codeSnippet; }
    public void setCodeSnippet(CodeSnippet codeSnippet) { this.codeSnippet = codeSnippet; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }

    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }

    public List<CodeSnippet> getAuthoredSnippets() { return authoredSnippets; }
    public void setAuthoredSnippets(List<CodeSnippet> authoredSnippets) { this.authoredSnippets = authoredSnippets; }

    public List<MatchedSegment> getConfirmedSegments() { return confirmedSegments; }
    public void setConfirmedSegments(List<MatchedSegment> confirmedSegments) { this.confirmedSegments = confirmedSegments; }

    public List<PlagiarismMatch> getReviewedPlagiarismMatches() { return reviewedPlagiarismMatches; }
    public void setReviewedPlagiarismMatches(List<PlagiarismMatch> reviewedPlagiarismMatches) { this.reviewedPlagiarismMatches = reviewedPlagiarismMatches; }

    public List<PlagiarismReport> getGeneratedReports() { return generatedReports; }
    public void setGeneratedReports(List<PlagiarismReport> generatedReports) { this.generatedReports = generatedReports; }

    public List<PlagiarismCase> getAssignedCases() { return assignedCases; }
    public void setAssignedCases(List<PlagiarismCase> assignedCases) { this.assignedCases = assignedCases; }

    public List<ThresholdConfig> getCreatedThresholds() { return createdThresholds; }
    public void setCreatedThresholds(List<ThresholdConfig> createdThresholds) { this.createdThresholds = createdThresholds; }

    public List<Orchestrator> getTriggeredOrchestrators() { return triggeredOrchestrators; }
    public void setTriggeredOrchestrators(List<Orchestrator> triggeredOrchestrators) { this.triggeredOrchestrators = triggeredOrchestrators; }

    public List<SystemConfig> getUpdatedConfigs() { return updatedConfigs; }
    public void setUpdatedConfigs(List<SystemConfig> updatedConfigs) { this.updatedConfigs = updatedConfigs; }

    public List<AuditLog> getAuditLogs() { return auditLogs; }
    public void setAuditLogs(List<AuditLog> auditLogs) { this.auditLogs = auditLogs; }
}