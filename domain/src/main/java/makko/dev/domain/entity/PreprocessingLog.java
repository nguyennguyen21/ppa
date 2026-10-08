package makko.dev.domain.entity;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public class PreprocessingLog {

    private Integer logId;
    private CodeSnippet codeSnippet;
    private Integer originalLines;
    private Integer processedLines;
    private Integer originalChars;
    private Integer processedChars;
    private Integer tokenCount;
    private Integer uniqueTokenCount;
    private Integer commentLinesRemoved;
    private Boolean whitespaceNormalized;
    private Boolean identifiersNormalized;
    private String programStyle;
    private BigDecimal processingTimeMs;
    private String preprocessingVersion;
    private String notes;
    private LocalDateTime createdAt;

    public PreprocessingLog() {}

    public Integer getLogId() { return logId; }
    public void setLogId(Integer logId) { this.logId = logId; }

    public CodeSnippet getCodeSnippet() { return codeSnippet; }
    public void setCodeSnippet(CodeSnippet codeSnippet) { this.codeSnippet = codeSnippet; }

    public Integer getOriginalLines() { return originalLines; }
    public void setOriginalLines(Integer originalLines) { this.originalLines = originalLines; }

    public Integer getProcessedLines() { return processedLines; }
    public void setProcessedLines(Integer processedLines) { this.processedLines = processedLines; }

    public Integer getOriginalChars() { return originalChars; }
    public void setOriginalChars(Integer originalChars) { this.originalChars = originalChars; }

    public Integer getProcessedChars() { return processedChars; }
    public void setProcessedChars(Integer processedChars) { this.processedChars = processedChars; }

    public Integer getTokenCount() { return tokenCount; }
    public void setTokenCount(Integer tokenCount) { this.tokenCount = tokenCount; }

    public Integer getUniqueTokenCount() { return uniqueTokenCount; }
    public void setUniqueTokenCount(Integer uniqueTokenCount) { this.uniqueTokenCount = uniqueTokenCount; }

    public Integer getCommentLinesRemoved() { return commentLinesRemoved; }
    public void setCommentLinesRemoved(Integer commentLinesRemoved) { this.commentLinesRemoved = commentLinesRemoved; }

    public Boolean getWhitespaceNormalized() { return whitespaceNormalized; }
    public void setWhitespaceNormalized(Boolean whitespaceNormalized) { this.whitespaceNormalized = whitespaceNormalized; }

    public Boolean getIdentifiersNormalized() { return identifiersNormalized; }
    public void setIdentifiersNormalized(Boolean identifiersNormalized) { this.identifiersNormalized = identifiersNormalized; }

    public String getProgramStyle() { return programStyle; }
    public void setProgramStyle(String programStyle) { this.programStyle = programStyle; }

    public BigDecimal getProcessingTimeMs() { return processingTimeMs; }
    public void setProcessingTimeMs(BigDecimal processingTimeMs) { this.processingTimeMs = processingTimeMs; }

    public String getPreprocessingVersion() { return preprocessingVersion; }
    public void setPreprocessingVersion(String preprocessingVersion) { this.preprocessingVersion = preprocessingVersion; }

    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}