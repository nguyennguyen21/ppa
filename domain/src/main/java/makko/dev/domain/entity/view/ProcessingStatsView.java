package makko.dev.domain.entity.view;

import makko.dev.domain.enums.OrchestratorStatus;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Objects;

public class ProcessingStatsView {
    private LocalDate processingDate;
    private OrchestratorStatus status;
    private Long executionCount;
    private BigDecimal avgSnippets;
    private BigDecimal avgExecutionTimeMs;

    public ProcessingStatsView() {}

    public LocalDate getProcessingDate() { return processingDate; }
    public void setProcessingDate(LocalDate processingDate) { this.processingDate = processingDate; }

    public OrchestratorStatus getStatus() { return status; }
    public void setStatus(OrchestratorStatus status) { this.status = status; }

    public Long getExecutionCount() { return executionCount; }
    public void setExecutionCount(Long executionCount) { this.executionCount = executionCount; }

    public BigDecimal getAvgSnippets() { return avgSnippets; }
    public void setAvgSnippets(BigDecimal avgSnippets) { this.avgSnippets = avgSnippets; }

    public BigDecimal getAvgExecutionTimeMs() { return avgExecutionTimeMs; }
    public void setAvgExecutionTimeMs(BigDecimal avgExecutionTimeMs) { this.avgExecutionTimeMs = avgExecutionTimeMs; }

    public static class ProcessingStatsId implements Serializable {
        private LocalDate processingDate;
        private String status;
        public ProcessingStatsId() {}
        public ProcessingStatsId(LocalDate date, String status) {
            this.processingDate = date; this.status = status;
        }
        public LocalDate getProcessingDate() { return processingDate; }
        public void setProcessingDate(LocalDate processingDate) { this.processingDate = processingDate; }
        public String getStatus() { return status; }
        public void setStatus(String status) { this.status = status; }
        @Override public boolean equals(Object o) {
            if (this == o) return true;
            if (!(o instanceof ProcessingStatsId)) return false;
            ProcessingStatsId that = (ProcessingStatsId) o;
            return Objects.equals(processingDate, that.processingDate) && Objects.equals(status, that.status);
        }
        @Override public int hashCode() { return Objects.hash(processingDate, status); }
    }
}