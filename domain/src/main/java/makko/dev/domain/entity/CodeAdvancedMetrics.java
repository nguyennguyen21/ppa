package makko.dev.domain.entity;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public class CodeAdvancedMetrics {

    private Integer metricId;
    private CodeSnippet codeSnippet;
    private Integer linesOfCode;
    private Integer linesOfComment;
    private Integer linesOfBlank;
    private Integer cyclomaticComplexity;
    private BigDecimal halsteadVolume;
    private BigDecimal halsteadDifficulty;
    private BigDecimal halsteadEffort;
    private BigDecimal maintainabilityIndex;
    private Integer cognitiveComplexity;
    private Integer codeSmellCount;
    private BigDecimal duplicationRatio;
    private LocalDateTime createdAt;

    public CodeAdvancedMetrics() {}

    public Integer getMetricId() { return metricId; }
    public void setMetricId(Integer metricId) { this.metricId = metricId; }

    public CodeSnippet getCodeSnippet() { return codeSnippet; }
    public void setCodeSnippet(CodeSnippet codeSnippet) { this.codeSnippet = codeSnippet; }

    public Integer getLinesOfCode() { return linesOfCode; }
    public void setLinesOfCode(Integer linesOfCode) { this.linesOfCode = linesOfCode; }

    public Integer getLinesOfComment() { return linesOfComment; }
    public void setLinesOfComment(Integer linesOfComment) { this.linesOfComment = linesOfComment; }

    public Integer getLinesOfBlank() { return linesOfBlank; }
    public void setLinesOfBlank(Integer linesOfBlank) { this.linesOfBlank = linesOfBlank; }

    public Integer getCyclomaticComplexity() { return cyclomaticComplexity; }
    public void setCyclomaticComplexity(Integer cyclomaticComplexity) { this.cyclomaticComplexity = cyclomaticComplexity; }

    public BigDecimal getHalsteadVolume() { return halsteadVolume; }
    public void setHalsteadVolume(BigDecimal halsteadVolume) { this.halsteadVolume = halsteadVolume; }

    public BigDecimal getHalsteadDifficulty() { return halsteadDifficulty; }
    public void setHalsteadDifficulty(BigDecimal halsteadDifficulty) { this.halsteadDifficulty = halsteadDifficulty; }

    public BigDecimal getHalsteadEffort() { return halsteadEffort; }
    public void setHalsteadEffort(BigDecimal halsteadEffort) { this.halsteadEffort = halsteadEffort; }

    public BigDecimal getMaintainabilityIndex() { return maintainabilityIndex; }
    public void setMaintainabilityIndex(BigDecimal maintainabilityIndex) { this.maintainabilityIndex = maintainabilityIndex; }

    public Integer getCognitiveComplexity() { return cognitiveComplexity; }
    public void setCognitiveComplexity(Integer cognitiveComplexity) { this.cognitiveComplexity = cognitiveComplexity; }

    public Integer getCodeSmellCount() { return codeSmellCount; }
    public void setCodeSmellCount(Integer codeSmellCount) { this.codeSmellCount = codeSmellCount; }

    public BigDecimal getDuplicationRatio() { return duplicationRatio; }
    public void setDuplicationRatio(BigDecimal duplicationRatio) { this.duplicationRatio = duplicationRatio; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}