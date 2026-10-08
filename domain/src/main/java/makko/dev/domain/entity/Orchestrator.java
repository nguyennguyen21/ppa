package makko.dev.domain.entity;

import makko.dev.domain.enums.OrchestratorStatus;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public class Orchestrator {

    private Integer orchestratorId;
    private String executionId;
    private BigDecimal executionTime;
    private OrchestratorStatus status;
    private Integer totalSnippets;
    private Long totalComparisons;
    private Long completedComparisons;
    private BigDecimal progressPercentage;
    private LocalDateTime startedAt;
    private LocalDateTime finishedAt;
    private String configJson;
    private String errorLog;
    private String warningLog;
    private Actor triggeredBy;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    // Relationships
    private List<OrchestratorStep> steps = new ArrayList<>();

    public Orchestrator() {}

    public Integer getOrchestratorId() { return orchestratorId; }
    public void setOrchestratorId(Integer orchestratorId) { this.orchestratorId = orchestratorId; }

    public String getExecutionId() { return executionId; }
    public void setExecutionId(String executionId) { this.executionId = executionId; }

    public BigDecimal getExecutionTime() { return executionTime; }
    public void setExecutionTime(BigDecimal executionTime) { this.executionTime = executionTime; }

    public OrchestratorStatus getStatus() { return status; }
    public void setStatus(OrchestratorStatus status) { this.status = status; }

    public Integer getTotalSnippets() { return totalSnippets; }
    public void setTotalSnippets(Integer totalSnippets) { this.totalSnippets = totalSnippets; }

    public Long getTotalComparisons() { return totalComparisons; }
    public void setTotalComparisons(Long totalComparisons) { this.totalComparisons = totalComparisons; }

    public Long getCompletedComparisons() { return completedComparisons; }
    public void setCompletedComparisons(Long completedComparisons) { this.completedComparisons = completedComparisons; }

    public BigDecimal getProgressPercentage() { return progressPercentage; }
    public void setProgressPercentage(BigDecimal progressPercentage) { this.progressPercentage = progressPercentage; }

    public LocalDateTime getStartedAt() { return startedAt; }
    public void setStartedAt(LocalDateTime startedAt) { this.startedAt = startedAt; }

    public LocalDateTime getFinishedAt() { return finishedAt; }
    public void setFinishedAt(LocalDateTime finishedAt) { this.finishedAt = finishedAt; }

    public String getConfigJson() { return configJson; }
    public void setConfigJson(String configJson) { this.configJson = configJson; }

    public String getErrorLog() { return errorLog; }
    public void setErrorLog(String errorLog) { this.errorLog = errorLog; }

    public String getWarningLog() { return warningLog; }
    public void setWarningLog(String warningLog) { this.warningLog = warningLog; }

    public Actor getTriggeredBy() { return triggeredBy; }
    public void setTriggeredBy(Actor triggeredBy) { this.triggeredBy = triggeredBy; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }

    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }

    public List<OrchestratorStep> getSteps() { return steps; }
    public void setSteps(List<OrchestratorStep> steps) { this.steps = steps; }
}