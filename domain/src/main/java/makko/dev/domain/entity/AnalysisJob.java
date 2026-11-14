package makko.dev.domain.entity;

import makko.dev.domain.enums.AnalysisJobStatus;
import makko.dev.domain.enums.AnalysisJobType;

import java.time.LocalDateTime;

/**
 * Job phan tich bat dong bo o mien nghiep vu.
 *
 * <p>Khong dung lai {@link ProcessingQueue} vi bang do gan chat voi
 * {@code codesnippets_id} (NOT NULL) va chi phuc vu tung snippet. Job o day
 * lam viec o muc assignment va co the chua ket qua JSON cua ca lan phan tich.
 * {@code ProcessingQueue} duoc giu nguyen, khong bi thay doi.</p>
 */
public class AnalysisJob {

    private String jobId;
    private String assignmentId;
    private AnalysisJobType type;
    private AnalysisJobStatus status;
    private Integer attempts;
    private Double threshold;
    private String resultJson;
    private String errorMessage;
    private LocalDateTime createdAt;
    private LocalDateTime startedAt;
    private LocalDateTime finishedAt;
    private LocalDateTime updatedAt;

    public AnalysisJob() {
    }

    public String getJobId() { return jobId; }
    public void setJobId(String jobId) { this.jobId = jobId; }

    public String getAssignmentId() { return assignmentId; }
    public void setAssignmentId(String assignmentId) { this.assignmentId = assignmentId; }

    public AnalysisJobType getType() { return type; }
    public void setType(AnalysisJobType type) { this.type = type; }

    public AnalysisJobStatus getStatus() { return status; }
    public void setStatus(AnalysisJobStatus status) { this.status = status; }

    public Integer getAttempts() { return attempts; }
    public void setAttempts(Integer attempts) { this.attempts = attempts; }

    public Double getThreshold() { return threshold; }
    public void setThreshold(Double threshold) { this.threshold = threshold; }

    public String getResultJson() { return resultJson; }
    public void setResultJson(String resultJson) { this.resultJson = resultJson; }

    public String getErrorMessage() { return errorMessage; }
    public void setErrorMessage(String errorMessage) { this.errorMessage = errorMessage; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }

    public LocalDateTime getStartedAt() { return startedAt; }
    public void setStartedAt(LocalDateTime startedAt) { this.startedAt = startedAt; }

    public LocalDateTime getFinishedAt() { return finishedAt; }
    public void setFinishedAt(LocalDateTime finishedAt) { this.finishedAt = finishedAt; }

    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }

    /** Trang thai da ket thuc (khong con chay tiep). */
    public boolean isTerminal() {
        return status != null && status.isTerminal();
    }
}
