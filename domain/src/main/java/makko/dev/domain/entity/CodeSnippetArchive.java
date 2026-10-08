package makko.dev.domain.entity;

import java.time.LocalDateTime;

public class CodeSnippetArchive {

    private Integer codeId;
    private String language;
    private String studentName;
    private String fileName;
    private String assignmentId;
    private String status;
    private LocalDateTime archivedAt;
    private LocalDateTime originalCreatedAt;

    public CodeSnippetArchive() {}

    public Integer getCodeId() { return codeId; }
    public void setCodeId(Integer codeId) { this.codeId = codeId; }

    public String getLanguage() { return language; }
    public void setLanguage(String language) { this.language = language; }

    public String getStudentName() { return studentName; }
    public void setStudentName(String studentName) { this.studentName = studentName; }

    public String getFileName() { return fileName; }
    public void setFileName(String fileName) { this.fileName = fileName; }

    public String getAssignmentId() { return assignmentId; }
    public void setAssignmentId(String assignmentId) { this.assignmentId = assignmentId; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public LocalDateTime getArchivedAt() { return archivedAt; }
    public void setArchivedAt(LocalDateTime archivedAt) { this.archivedAt = archivedAt; }

    public LocalDateTime getOriginalCreatedAt() { return originalCreatedAt; }
    public void setOriginalCreatedAt(LocalDateTime originalCreatedAt) { this.originalCreatedAt = originalCreatedAt; }
}