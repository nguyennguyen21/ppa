package makko.dev.domain.entity;

import makko.dev.domain.enums.EditMatchType;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public class EditDistance {

    private Integer distanceId;
    private CodeSnippet firstSnippet;
    private CodeSnippet secondSnippet;
    private Integer editDistanceValue;
    private BigDecimal similarityScore;
    private Integer minEditDistance;
    private Integer maxPossibleDistance;
    private EditMatchType matchType;
    private String operationsJson;
    private BigDecimal executionTimeMs;
    private LocalDateTime createdAt;

    public EditDistance() {}

    public Integer getDistanceId() { return distanceId; }
    public void setDistanceId(Integer distanceId) { this.distanceId = distanceId; }

    public CodeSnippet getFirstSnippet() { return firstSnippet; }
    public void setFirstSnippet(CodeSnippet firstSnippet) { this.firstSnippet = firstSnippet; }

    public CodeSnippet getSecondSnippet() { return secondSnippet; }
    public void setSecondSnippet(CodeSnippet secondSnippet) { this.secondSnippet = secondSnippet; }

    public Integer getEditDistanceValue() { return editDistanceValue; }
    public void setEditDistanceValue(Integer editDistanceValue) { this.editDistanceValue = editDistanceValue; }

    public BigDecimal getSimilarityScore() { return similarityScore; }
    public void setSimilarityScore(BigDecimal similarityScore) { this.similarityScore = similarityScore; }

    public Integer getMinEditDistance() { return minEditDistance; }
    public void setMinEditDistance(Integer minEditDistance) { this.minEditDistance = minEditDistance; }

    public Integer getMaxPossibleDistance() { return maxPossibleDistance; }
    public void setMaxPossibleDistance(Integer maxPossibleDistance) { this.maxPossibleDistance = maxPossibleDistance; }

    public EditMatchType getMatchType() { return matchType; }
    public void setMatchType(EditMatchType matchType) { this.matchType = matchType; }

    public String getOperationsJson() { return operationsJson; }
    public void setOperationsJson(String operationsJson) { this.operationsJson = operationsJson; }

    public BigDecimal getExecutionTimeMs() { return executionTimeMs; }
    public void setExecutionTimeMs(BigDecimal executionTimeMs) { this.executionTimeMs = executionTimeMs; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}