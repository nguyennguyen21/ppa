package makko.dev.domain.entity;

import makko.dev.domain.enums.Severity;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public class PlagiarismMatch {

    private Integer plagiarismMatchesId;
    private CodeSnippet firstSnippet;
    private CodeSnippet secondSnippet;
    private Integer totalTokensFirst;
    private Integer totalTokensSecond;
    private BigDecimal similarityPercentage;
    private BigDecimal similarityFirstPercentage;
    private BigDecimal similaritySecondPercentage;
    private Integer matchedTokens;
    private String matchMethodsUsed;
    private Severity severityLevel;
    private Boolean isReviewed;
    private Actor reviewedBy;
    private String reviewNotes;
    private LocalDateTime comparedAt;
    private LocalDateTime createdAt;

    public PlagiarismMatch() {}

    public Integer getPlagiarismMatchesId() { return plagiarismMatchesId; }
    public void setPlagiarismMatchesId(Integer plagiarismMatchesId) { this.plagiarismMatchesId = plagiarismMatchesId; }

    public CodeSnippet getFirstSnippet() { return firstSnippet; }
    public void setFirstSnippet(CodeSnippet firstSnippet) { this.firstSnippet = firstSnippet; }

    public CodeSnippet getSecondSnippet() { return secondSnippet; }
    public void setSecondSnippet(CodeSnippet secondSnippet) { this.secondSnippet = secondSnippet; }

    public Integer getTotalTokensFirst() { return totalTokensFirst; }
    public void setTotalTokensFirst(Integer totalTokensFirst) { this.totalTokensFirst = totalTokensFirst; }

    public Integer getTotalTokensSecond() { return totalTokensSecond; }
    public void setTotalTokensSecond(Integer totalTokensSecond) { this.totalTokensSecond = totalTokensSecond; }

    public BigDecimal getSimilarityPercentage() { return similarityPercentage; }
    public void setSimilarityPercentage(BigDecimal similarityPercentage) { this.similarityPercentage = similarityPercentage; }

    public BigDecimal getSimilarityFirstPercentage() { return similarityFirstPercentage; }
    public void setSimilarityFirstPercentage(BigDecimal similarityFirstPercentage) { this.similarityFirstPercentage = similarityFirstPercentage; }

    public BigDecimal getSimilaritySecondPercentage() { return similaritySecondPercentage; }
    public void setSimilaritySecondPercentage(BigDecimal similaritySecondPercentage) { this.similaritySecondPercentage = similaritySecondPercentage; }

    public Integer getMatchedTokens() { return matchedTokens; }
    public void setMatchedTokens(Integer matchedTokens) { this.matchedTokens = matchedTokens; }

    public String getMatchMethodsUsed() { return matchMethodsUsed; }
    public void setMatchMethodsUsed(String matchMethodsUsed) { this.matchMethodsUsed = matchMethodsUsed; }

    public Severity getSeverityLevel() { return severityLevel; }
    public void setSeverityLevel(Severity severityLevel) { this.severityLevel = severityLevel; }

    public Boolean getIsReviewed() { return isReviewed; }
    public void setIsReviewed(Boolean isReviewed) { this.isReviewed = isReviewed; }

    public Actor getReviewedBy() { return reviewedBy; }
    public void setReviewedBy(Actor reviewedBy) { this.reviewedBy = reviewedBy; }

    public String getReviewNotes() { return reviewNotes; }
    public void setReviewNotes(String reviewNotes) { this.reviewNotes = reviewNotes; }

    public LocalDateTime getComparedAt() { return comparedAt; }
    public void setComparedAt(LocalDateTime comparedAt) { this.comparedAt = comparedAt; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}