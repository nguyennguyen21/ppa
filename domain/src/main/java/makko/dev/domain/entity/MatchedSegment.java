package makko.dev.domain.entity;

import makko.dev.domain.enums.MatchType;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public class MatchedSegment {

    private Integer segmentId;
    private CodeSnippet firstSnippet;
    private CodeSnippet secondSnippet;
    private Integer startLineFirst;
    private Integer endLineFirst;
    private Integer startLineSecond;
    private Integer endLineSecond;
    private Integer startColumnFirst;
    private Integer endColumnFirst;
    private Integer startColumnSecond;
    private Integer endColumnSecond;
    private Integer matchedLength;
    private MatchType matchType;
    private BigDecimal similarityScore;
    private Integer segmentOrder;
    private Integer segmentOrderSecondary;
    private Boolean isConfirmed;
    private Actor confirmedBy;
    private String notes;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public MatchedSegment() {}

    public Integer getSegmentId() { return segmentId; }
    public void setSegmentId(Integer segmentId) { this.segmentId = segmentId; }

    public CodeSnippet getFirstSnippet() { return firstSnippet; }
    public void setFirstSnippet(CodeSnippet firstSnippet) { this.firstSnippet = firstSnippet; }

    public CodeSnippet getSecondSnippet() { return secondSnippet; }
    public void setSecondSnippet(CodeSnippet secondSnippet) { this.secondSnippet = secondSnippet; }

    public Integer getStartLineFirst() { return startLineFirst; }
    public void setStartLineFirst(Integer startLineFirst) { this.startLineFirst = startLineFirst; }

    public Integer getEndLineFirst() { return endLineFirst; }
    public void setEndLineFirst(Integer endLineFirst) { this.endLineFirst = endLineFirst; }

    public Integer getStartLineSecond() { return startLineSecond; }
    public void setStartLineSecond(Integer startLineSecond) { this.startLineSecond = startLineSecond; }

    public Integer getEndLineSecond() { return endLineSecond; }
    public void setEndLineSecond(Integer endLineSecond) { this.endLineSecond = endLineSecond; }

    public Integer getStartColumnFirst() { return startColumnFirst; }
    public void setStartColumnFirst(Integer startColumnFirst) { this.startColumnFirst = startColumnFirst; }

    public Integer getEndColumnFirst() { return endColumnFirst; }
    public void setEndColumnFirst(Integer endColumnFirst) { this.endColumnFirst = endColumnFirst; }

    public Integer getStartColumnSecond() { return startColumnSecond; }
    public void setStartColumnSecond(Integer startColumnSecond) { this.startColumnSecond = startColumnSecond; }

    public Integer getEndColumnSecond() { return endColumnSecond; }
    public void setEndColumnSecond(Integer endColumnSecond) { this.endColumnSecond = endColumnSecond; }

    public Integer getMatchedLength() { return matchedLength; }
    public void setMatchedLength(Integer matchedLength) { this.matchedLength = matchedLength; }

    public MatchType getMatchType() { return matchType; }
    public void setMatchType(MatchType matchType) { this.matchType = matchType; }

    public BigDecimal getSimilarityScore() { return similarityScore; }
    public void setSimilarityScore(BigDecimal similarityScore) { this.similarityScore = similarityScore; }

    public Integer getSegmentOrder() { return segmentOrder; }
    public void setSegmentOrder(Integer segmentOrder) { this.segmentOrder = segmentOrder; }

    public Integer getSegmentOrderSecondary() { return segmentOrderSecondary; }
    public void setSegmentOrderSecondary(Integer segmentOrderSecondary) { this.segmentOrderSecondary = segmentOrderSecondary; }

    public Boolean getIsConfirmed() { return isConfirmed; }
    public void setIsConfirmed(Boolean isConfirmed) { this.isConfirmed = isConfirmed; }

    public Actor getConfirmedBy() { return confirmedBy; }
    public void setConfirmedBy(Actor confirmedBy) { this.confirmedBy = confirmedBy; }

    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }

    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}