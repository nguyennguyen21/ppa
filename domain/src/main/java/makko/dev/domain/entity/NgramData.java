package makko.dev.domain.entity;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public class NgramData {

    private Integer ngramId;
    private CodeSnippet codeSnippet;
    private String ngramValue;
    private Integer ngramSize;
    private Integer frequency;
    private BigDecimal wordFrequency;
    private String positions;
    private String ngramHash;
    private LocalDateTime createdAt;

    public NgramData() {}

    public Integer getNgramId() { return ngramId; }
    public void setNgramId(Integer ngramId) { this.ngramId = ngramId; }

    public CodeSnippet getCodeSnippet() { return codeSnippet; }
    public void setCodeSnippet(CodeSnippet codeSnippet) { this.codeSnippet = codeSnippet; }

    public String getNgramValue() { return ngramValue; }
    public void setNgramValue(String ngramValue) { this.ngramValue = ngramValue; }

    public Integer getNgramSize() { return ngramSize; }
    public void setNgramSize(Integer ngramSize) { this.ngramSize = ngramSize; }

    public Integer getFrequency() { return frequency; }
    public void setFrequency(Integer frequency) { this.frequency = frequency; }

    public BigDecimal getWordFrequency() { return wordFrequency; }
    public void setWordFrequency(BigDecimal wordFrequency) { this.wordFrequency = wordFrequency; }

    public String getPositions() { return positions; }
    public void setPositions(String positions) { this.positions = positions; }

    public String getNgramHash() { return ngramHash; }
    public void setNgramHash(String ngramHash) { this.ngramHash = ngramHash; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}