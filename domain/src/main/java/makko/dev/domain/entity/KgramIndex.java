package makko.dev.domain.entity;

import java.time.LocalDateTime;

public class KgramIndex {

    private Integer kgramId;
    private CodeSnippet codeSnippet;
    private String kgramHash;
    private String kgramValue;
    private Integer kgramSize;
    private String positions;
    private String tokenSequence;
    private LocalDateTime createdAt;

    public KgramIndex() {}

    public Integer getKgramId() { return kgramId; }
    public void setKgramId(Integer kgramId) { this.kgramId = kgramId; }

    public CodeSnippet getCodeSnippet() { return codeSnippet; }
    public void setCodeSnippet(CodeSnippet codeSnippet) { this.codeSnippet = codeSnippet; }

    public String getKgramHash() { return kgramHash; }
    public void setKgramHash(String kgramHash) { this.kgramHash = kgramHash; }

    public String getKgramValue() { return kgramValue; }
    public void setKgramValue(String kgramValue) { this.kgramValue = kgramValue; }

    public Integer getKgramSize() { return kgramSize; }
    public void setKgramSize(Integer kgramSize) { this.kgramSize = kgramSize; }

    public String getPositions() { return positions; }
    public void setPositions(String positions) { this.positions = positions; }

    public String getTokenSequence() { return tokenSequence; }
    public void setTokenSequence(String tokenSequence) { this.tokenSequence = tokenSequence; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}