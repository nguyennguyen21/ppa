package makko.dev.domain.entity;

import makko.dev.domain.enums.ActorType;
import makko.dev.domain.enums.SnippetStatus;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public class SnippetOverviewCache {

    private Integer codeId;
    private CodeSnippet codeSnippet;
    private String language;
    private String detectedLanguage;
    private BigDecimal languageConfidence;
    private String studentName;
    private String algorithmName;
    private SnippetStatus status;
    private LocalDateTime insertedAt;
    private String actorCode;
    private ActorType authorType;
    private Integer tokenCount;
    private Integer functionCountFeat;
    private Integer loopCountFeat;
    private Integer conditionalCount;
    private Integer cyclomaticComplexityFeat;
    private Integer uniqueIdentifierCount;
    private LocalDateTime lastUpdated;

    public SnippetOverviewCache() {}

    public Integer getCodeId() { return codeId; }
    public void setCodeId(Integer codeId) { this.codeId = codeId; }

    public CodeSnippet getCodeSnippet() { return codeSnippet; }
    public void setCodeSnippet(CodeSnippet codeSnippet) { this.codeSnippet = codeSnippet; }

    public String getLanguage() { return language; }
    public void setLanguage(String language) { this.language = language; }

    public String getDetectedLanguage() { return detectedLanguage; }
    public void setDetectedLanguage(String detectedLanguage) { this.detectedLanguage = detectedLanguage; }

    public BigDecimal getLanguageConfidence() { return languageConfidence; }
    public void setLanguageConfidence(BigDecimal languageConfidence) { this.languageConfidence = languageConfidence; }

    public String getStudentName() { return studentName; }
    public void setStudentName(String studentName) { this.studentName = studentName; }

    public String getAlgorithmName() { return algorithmName; }
    public void setAlgorithmName(String algorithmName) { this.algorithmName = algorithmName; }

    public SnippetStatus getStatus() { return status; }
    public void setStatus(SnippetStatus status) { this.status = status; }

    public LocalDateTime getInsertedAt() { return insertedAt; }
    public void setInsertedAt(LocalDateTime insertedAt) { this.insertedAt = insertedAt; }

    public String getActorCode() { return actorCode; }
    public void setActorCode(String actorCode) { this.actorCode = actorCode; }

    public ActorType getAuthorType() { return authorType; }
    public void setAuthorType(ActorType authorType) { this.authorType = authorType; }

    public Integer getTokenCount() { return tokenCount; }
    public void setTokenCount(Integer tokenCount) { this.tokenCount = tokenCount; }

    public Integer getFunctionCountFeat() { return functionCountFeat; }
    public void setFunctionCountFeat(Integer functionCountFeat) { this.functionCountFeat = functionCountFeat; }

    public Integer getLoopCountFeat() { return loopCountFeat; }
    public void setLoopCountFeat(Integer loopCountFeat) { this.loopCountFeat = loopCountFeat; }

    public Integer getConditionalCount() { return conditionalCount; }
    public void setConditionalCount(Integer conditionalCount) { this.conditionalCount = conditionalCount; }

    public Integer getCyclomaticComplexityFeat() { return cyclomaticComplexityFeat; }
    public void setCyclomaticComplexityFeat(Integer cyclomaticComplexityFeat) { this.cyclomaticComplexityFeat = cyclomaticComplexityFeat; }

    public Integer getUniqueIdentifierCount() { return uniqueIdentifierCount; }
    public void setUniqueIdentifierCount(Integer uniqueIdentifierCount) { this.uniqueIdentifierCount = uniqueIdentifierCount; }

    public LocalDateTime getLastUpdated() { return lastUpdated; }
    public void setLastUpdated(LocalDateTime lastUpdated) { this.lastUpdated = lastUpdated; }
}