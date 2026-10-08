package makko.dev.domain.entity;

import makko.dev.domain.enums.DistanceMetric;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public class FeatureSimilarity {

    private Integer featureSimId;
    private CodeSnippet firstSnippet;
    private CodeSnippet secondSnippet;
    private String featureGroup;
    private String featureName;
    private BigDecimal valueFirst;
    private BigDecimal valueSecond;
    private BigDecimal similarityScore;
    private DistanceMetric distanceMetric;
    private BigDecimal weight;
    private LocalDateTime createdAt;

    public FeatureSimilarity() {}

    public Integer getFeatureSimId() { return featureSimId; }
    public void setFeatureSimId(Integer featureSimId) { this.featureSimId = featureSimId; }

    public CodeSnippet getFirstSnippet() { return firstSnippet; }
    public void setFirstSnippet(CodeSnippet firstSnippet) { this.firstSnippet = firstSnippet; }

    public CodeSnippet getSecondSnippet() { return secondSnippet; }
    public void setSecondSnippet(CodeSnippet secondSnippet) { this.secondSnippet = secondSnippet; }

    public String getFeatureGroup() { return featureGroup; }
    public void setFeatureGroup(String featureGroup) { this.featureGroup = featureGroup; }

    public String getFeatureName() { return featureName; }
    public void setFeatureName(String featureName) { this.featureName = featureName; }

    public BigDecimal getValueFirst() { return valueFirst; }
    public void setValueFirst(BigDecimal valueFirst) { this.valueFirst = valueFirst; }

    public BigDecimal getValueSecond() { return valueSecond; }
    public void setValueSecond(BigDecimal valueSecond) { this.valueSecond = valueSecond; }

    public BigDecimal getSimilarityScore() { return similarityScore; }
    public void setSimilarityScore(BigDecimal similarityScore) { this.similarityScore = similarityScore; }

    public DistanceMetric getDistanceMetric() { return distanceMetric; }
    public void setDistanceMetric(DistanceMetric distanceMetric) { this.distanceMetric = distanceMetric; }

    public BigDecimal getWeight() { return weight; }
    public void setWeight(BigDecimal weight) { this.weight = weight; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}