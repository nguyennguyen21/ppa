package makko.dev.application.service.internetcodesearch.model;

import java.math.BigDecimal;

/**
 * Ket qua doi sanh giua snippet sinh vien va mot tai lieu ben ngoai.
 */
public class ExternalMatchCandidate {
    private ExternalCodeDocument document;
    private Integer localStartLine;
    private Integer localEndLine;
    private Integer sourceStartLine;
    private Integer sourceEndLine;
    private BigDecimal similarityScore; // 0..100
    private String matchingAlgorithm;
    private String matchedExcerpt;

    public ExternalCodeDocument getDocument() { return document; }
    public void setDocument(ExternalCodeDocument document) { this.document = document; }
    public Integer getLocalStartLine() { return localStartLine; }
    public void setLocalStartLine(Integer localStartLine) { this.localStartLine = localStartLine; }
    public Integer getLocalEndLine() { return localEndLine; }
    public void setLocalEndLine(Integer localEndLine) { this.localEndLine = localEndLine; }
    public Integer getSourceStartLine() { return sourceStartLine; }
    public void setSourceStartLine(Integer sourceStartLine) { this.sourceStartLine = sourceStartLine; }
    public Integer getSourceEndLine() { return sourceEndLine; }
    public void setSourceEndLine(Integer sourceEndLine) { this.sourceEndLine = sourceEndLine; }
    public BigDecimal getSimilarityScore() { return similarityScore; }
    public void setSimilarityScore(BigDecimal similarityScore) { this.similarityScore = similarityScore; }
    public String getMatchingAlgorithm() { return matchingAlgorithm; }
    public void setMatchingAlgorithm(String matchingAlgorithm) { this.matchingAlgorithm = matchingAlgorithm; }
    public String getMatchedExcerpt() { return matchedExcerpt; }
    public void setMatchedExcerpt(String matchedExcerpt) { this.matchedExcerpt = matchedExcerpt; }
}
