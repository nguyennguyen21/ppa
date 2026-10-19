package makko.dev.domain.entity;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.NoArgsConstructor;
import makko.dev.domain.enums.AlgorithmUsed;

import java.math.BigDecimal;
import java.time.LocalDateTime;
@AllArgsConstructor
@Builder
public class StscIlcsResult {

    private Integer stscIlcsId;
    private CodeSnippet firstSnippet;
    private CodeSnippet secondSnippet;
    private AlgorithmUsed algorithmUsed;
    private String longestCommonSubstring;
    private Integer lcsLength;
    private BigDecimal similarityScore;
    private BigDecimal executionTimeMs;
    private Integer iterationCount;
    private LocalDateTime createdAt;

    public StscIlcsResult() {}


    public Integer getStscIlcsId() { return stscIlcsId; }
    public void setStscIlcsId(Integer stscIlcsId) { this.stscIlcsId = stscIlcsId; }

    public CodeSnippet getFirstSnippet() { return firstSnippet; }
    public void setFirstSnippet(CodeSnippet firstSnippet) { this.firstSnippet = firstSnippet; }

    public CodeSnippet getSecondSnippet() { return secondSnippet; }
    public void setSecondSnippet(CodeSnippet secondSnippet) { this.secondSnippet = secondSnippet; }

    public AlgorithmUsed getAlgorithmUsed() { return algorithmUsed; }
    public void setAlgorithmUsed(AlgorithmUsed algorithmUsed) { this.algorithmUsed = algorithmUsed; }

    public String getLongestCommonSubstring() { return longestCommonSubstring; }
    public void setLongestCommonSubstring(String longestCommonSubstring) { this.longestCommonSubstring = longestCommonSubstring; }

    public Integer getLcsLength() { return lcsLength; }
    public void setLcsLength(Integer lcsLength) { this.lcsLength = lcsLength; }

    public BigDecimal getSimilarityScore() { return similarityScore; }
    public void setSimilarityScore(BigDecimal similarityScore) { this.similarityScore = similarityScore; }

    public BigDecimal getExecutionTimeMs() { return executionTimeMs; }
    public void setExecutionTimeMs(BigDecimal executionTimeMs) { this.executionTimeMs = executionTimeMs; }

    public Integer getIterationCount() { return iterationCount; }
    public void setIterationCount(Integer iterationCount) { this.iterationCount = iterationCount; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}