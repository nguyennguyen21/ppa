package makko.dev.domain.entity;

import makko.dev.domain.enums.TokenType;

import java.time.LocalDateTime;

public class CodeSnippetToken {

    private Integer tokenId;
    private CodeSnippet codeSnippet;
    private String tokenData;
    private Integer tokenPosition;
    private TokenType tokenType;
    private Integer tokenLength;
    private Integer lineNumber;
    private Integer columnNumber;
    private Integer tokenCount;
    private Integer totalTokenCount;
    private Boolean isStopWord;
    private Integer tokenVersion;
    private LocalDateTime createdAt;

    public CodeSnippetToken() {}

    public Integer getTokenId() { return tokenId; }
    public void setTokenId(Integer tokenId) { this.tokenId = tokenId; }

    public CodeSnippet getCodeSnippet() { return codeSnippet; }
    public void setCodeSnippet(CodeSnippet codeSnippet) { this.codeSnippet = codeSnippet; }

    public String getTokenData() { return tokenData; }
    public void setTokenData(String tokenData) { this.tokenData = tokenData; }

    public Integer getTokenPosition() { return tokenPosition; }
    public void setTokenPosition(Integer tokenPosition) { this.tokenPosition = tokenPosition; }

    public TokenType getTokenType() { return tokenType; }
    public void setTokenType(TokenType tokenType) { this.tokenType = tokenType; }

    public Integer getTokenLength() { return tokenLength; }
    public void setTokenLength(Integer tokenLength) { this.tokenLength = tokenLength; }

    public Integer getLineNumber() { return lineNumber; }
    public void setLineNumber(Integer lineNumber) { this.lineNumber = lineNumber; }

    public Integer getColumnNumber() { return columnNumber; }
    public void setColumnNumber(Integer columnNumber) { this.columnNumber = columnNumber; }

    public Integer getTokenCount() { return tokenCount; }
    public void setTokenCount(Integer tokenCount) { this.tokenCount = tokenCount; }

    public Integer getTotalTokenCount() { return totalTokenCount; }
    public void setTotalTokenCount(Integer totalTokenCount) { this.totalTokenCount = totalTokenCount; }

    public Boolean getIsStopWord() { return isStopWord; }
    public void setIsStopWord(Boolean isStopWord) { this.isStopWord = isStopWord; }

    public Integer getTokenVersion() { return tokenVersion; }
    public void setTokenVersion(Integer tokenVersion) { this.tokenVersion = tokenVersion; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}