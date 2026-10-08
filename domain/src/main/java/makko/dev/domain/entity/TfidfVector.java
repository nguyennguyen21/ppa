package makko.dev.domain.entity;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public class TfidfVector {

    private Integer tfidfId;
    private CodeSnippet codeSnippet;
    private String term;
    private BigDecimal tf;
    private BigDecimal idf;
    private BigDecimal tfidfScore;
    private Integer documentFrequency;
    private Integer totalDocuments;
    private String termType;
    private LocalDateTime createdAt;

    public TfidfVector() {}

    public Integer getTfidfId() { return tfidfId; }
    public void setTfidfId(Integer tfidfId) { this.tfidfId = tfidfId; }

    public CodeSnippet getCodeSnippet() { return codeSnippet; }
    public void setCodeSnippet(CodeSnippet codeSnippet) { this.codeSnippet = codeSnippet; }

    public String getTerm() { return term; }
    public void setTerm(String term) { this.term = term; }

    public BigDecimal getTf() { return tf; }
    public void setTf(BigDecimal tf) { this.tf = tf; }

    public BigDecimal getIdf() { return idf; }
    public void setIdf(BigDecimal idf) { this.idf = idf; }

    public BigDecimal getTfidfScore() { return tfidfScore; }
    public void setTfidfScore(BigDecimal tfidfScore) { this.tfidfScore = tfidfScore; }

    public Integer getDocumentFrequency() { return documentFrequency; }
    public void setDocumentFrequency(Integer documentFrequency) { this.documentFrequency = documentFrequency; }

    public Integer getTotalDocuments() { return totalDocuments; }
    public void setTotalDocuments(Integer totalDocuments) { this.totalDocuments = totalDocuments; }

    public String getTermType() { return termType; }
    public void setTermType(String termType) { this.termType = termType; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}