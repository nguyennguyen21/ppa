package makko.dev.domain.entity;

import makko.dev.domain.enums.CaseStatus;
import makko.dev.domain.enums.CaseType;
import makko.dev.domain.enums.Severity;

import java.time.LocalDateTime;

public class PlagiarismCase {

    private Integer caseId;
    private PlagiarismReport report;
    private PlagiarismMatch plagiarismMatch;
    private CaseType caseType;
    private String evidenceJson;
    private Severity severity;
    private CaseStatus status;
    private Actor assignedTo;
    private String notes;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public PlagiarismCase() {}

    public Integer getCaseId() { return caseId; }
    public void setCaseId(Integer caseId) { this.caseId = caseId; }

    public PlagiarismReport getReport() { return report; }
    public void setReport(PlagiarismReport report) { this.report = report; }

    public PlagiarismMatch getPlagiarismMatch() { return plagiarismMatch; }
    public void setPlagiarismMatch(PlagiarismMatch plagiarismMatch) { this.plagiarismMatch = plagiarismMatch; }

    public CaseType getCaseType() { return caseType; }
    public void setCaseType(CaseType caseType) { this.caseType = caseType; }

    public String getEvidenceJson() { return evidenceJson; }
    public void setEvidenceJson(String evidenceJson) { this.evidenceJson = evidenceJson; }

    public Severity getSeverity() { return severity; }
    public void setSeverity(Severity severity) { this.severity = severity; }

    public CaseStatus getStatus() { return status; }
    public void setStatus(CaseStatus status) { this.status = status; }

    public Actor getAssignedTo() { return assignedTo; }
    public void setAssignedTo(Actor assignedTo) { this.assignedTo = assignedTo; }

    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }

    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}