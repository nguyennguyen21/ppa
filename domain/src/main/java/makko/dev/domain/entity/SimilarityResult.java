package makko.dev.domain.entity;

import makko.dev.domain.enums.MethodType;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public class SimilarityResult {

    private Integer resultId;
    private CodeSnippet firstSnippet;
    private CodeSnippet secondSnippet;
    private MethodType methodType;
    private BigDecimal simScore;
    private Boolean thresholdPassed;
    private BigDecimal thresholdValue;
    private String weightConfig;
    private BigDecimal executionTimeMs;
    private String detailJson;
    private LocalDateTime createdAt;

    public SimilarityResult() {}

    public Integer getResultId() { return resultId; }
    public void setResultId(Integer resultId) { this.resultId = resultId; }

    public CodeSnippet getFirstSnippet() { return firstSnippet; }
    public void setFirstSnippet(CodeSnippet firstSnippet) { this.firstSnippet = firstSnippet; }

    public CodeSnippet getSecondSnippet() { return secondSnippet; }
    public void setSecondSnippet(CodeSnippet secondSnippet) { this.secondSnippet = secondSnippet; }

    public MethodType getMethodType() { return methodType; }
    public void setMethodType(MethodType methodType) { this.methodType = methodType; }

    public BigDecimal getSimScore() { return simScore; }
    public void setSimScore(BigDecimal simScore) { this.simScore = simScore; }

    public Boolean getThresholdPassed() { return thresholdPassed; }
    public void setThresholdPassed(Boolean thresholdPassed) { this.thresholdPassed = thresholdPassed; }

    public BigDecimal getThresholdValue() { return thresholdValue; }
    public void setThresholdValue(BigDecimal thresholdValue) { this.thresholdValue = thresholdValue; }

    public String getWeightConfig() { return weightConfig; }
    public void setWeightConfig(String weightConfig) { this.weightConfig = weightConfig; }

    public BigDecimal getExecutionTimeMs() { return executionTimeMs; }
    public void setExecutionTimeMs(BigDecimal executionTimeMs) { this.executionTimeMs = executionTimeMs; }

    public String getDetailJson() { return detailJson; }
    public void setDetailJson(String detailJson) { this.detailJson = detailJson; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}