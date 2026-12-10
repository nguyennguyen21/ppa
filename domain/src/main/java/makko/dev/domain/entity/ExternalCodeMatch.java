package makko.dev.domain.entity;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Mot doan code cua sinh vien trung voi mot nguon ma nguon Internet.
 *
 * <p>Tuong ung bang {@code external_code_matches}. Bang trung gian N-1 giua
 * {@link InternetSearchJob} va {@link ExternalCodeSource}.</p>
 */
public class ExternalCodeMatch {

    private Long id;
    private InternetSearchJob searchJob;
    private ExternalCodeSource source;
    private Integer localStartLine;
    private Integer localEndLine;
    private Integer sourceStartLine;
    private Integer sourceEndLine;

    /** Ty le tuong dong theo phan tram (0..100). */
    private BigDecimal similarityScore;

    private String matchingAlgorithm;
    private String matchedExcerpt;
    private LocalDateTime createdAt;

    public ExternalCodeMatch() {}

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public InternetSearchJob getSearchJob() { return searchJob; }
    public void setSearchJob(InternetSearchJob searchJob) { this.searchJob = searchJob; }

    public ExternalCodeSource getSource() { return source; }
    public void setSource(ExternalCodeSource source) { this.source = source; }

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

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
