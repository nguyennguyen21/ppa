package makko.dev.domain.entity;

import makko.dev.domain.enums.StepStatus;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public class OrchestratorStep {

    private Integer stepId;
    private Orchestrator orchestrator;
    private String stepName;
    private Integer stepOrder;
    private StepStatus status;
    private LocalDateTime startedAt;
    private LocalDateTime finishedAt;
    private BigDecimal durationMs;
    private Integer itemsProcessed;
    private Integer itemsTotal;
    private String errorMessage;
    private String detailJson;
    private LocalDateTime createdAt;

    public OrchestratorStep() {}

    public Integer getStepId() { return stepId; }
    public void setStepId(Integer stepId) { this.stepId = stepId; }

    public Orchestrator getOrchestrator() { return orchestrator; }
    public void setOrchestrator(Orchestrator orchestrator) { this.orchestrator = orchestrator; }

    public String getStepName() { return stepName; }
    public void setStepName(String stepName) { this.stepName = stepName; }

    public Integer getStepOrder() { return stepOrder; }
    public void setStepOrder(Integer stepOrder) { this.stepOrder = stepOrder; }

    public StepStatus getStatus() { return status; }
    public void setStatus(StepStatus status) { this.status = status; }

    public LocalDateTime getStartedAt() { return startedAt; }
    public void setStartedAt(LocalDateTime startedAt) { this.startedAt = startedAt; }

    public LocalDateTime getFinishedAt() { return finishedAt; }
    public void setFinishedAt(LocalDateTime finishedAt) { this.finishedAt = finishedAt; }

    public BigDecimal getDurationMs() { return durationMs; }
    public void setDurationMs(BigDecimal durationMs) { this.durationMs = durationMs; }

    public Integer getItemsProcessed() { return itemsProcessed; }
    public void setItemsProcessed(Integer itemsProcessed) { this.itemsProcessed = itemsProcessed; }

    public Integer getItemsTotal() { return itemsTotal; }
    public void setItemsTotal(Integer itemsTotal) { this.itemsTotal = itemsTotal; }

    public String getErrorMessage() { return errorMessage; }
    public void setErrorMessage(String errorMessage) { this.errorMessage = errorMessage; }

    public String getDetailJson() { return detailJson; }
    public void setDetailJson(String detailJson) { this.detailJson = detailJson; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}