package makko.dev.domain.entity;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public class AstAnalysis {

    private Integer astId;
    private CodeSnippet codeSnippet;
    private Integer astNodeCount;
    private Integer astDepth;
    private Integer astLeafCount;
    private Integer astBranchCount;
    private String astJson;
    private String astHash;
    private String parserUsed;
    private String parserVersion;
    private BigDecimal parsingTimeMs;
    private Boolean isValid;
    private String parseErrors;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    // Relationships
    private List<AstNode> nodes = new ArrayList<>();

    public AstAnalysis() {}

    public Integer getAstId() { return astId; }
    public void setAstId(Integer astId) { this.astId = astId; }

    public CodeSnippet getCodeSnippet() { return codeSnippet; }
    public void setCodeSnippet(CodeSnippet codeSnippet) { this.codeSnippet = codeSnippet; }

    public Integer getAstNodeCount() { return astNodeCount; }
    public void setAstNodeCount(Integer astNodeCount) { this.astNodeCount = astNodeCount; }

    public Integer getAstDepth() { return astDepth; }
    public void setAstDepth(Integer astDepth) { this.astDepth = astDepth; }

    public Integer getAstLeafCount() { return astLeafCount; }
    public void setAstLeafCount(Integer astLeafCount) { this.astLeafCount = astLeafCount; }

    public Integer getAstBranchCount() { return astBranchCount; }
    public void setAstBranchCount(Integer astBranchCount) { this.astBranchCount = astBranchCount; }

    public String getAstJson() { return astJson; }
    public void setAstJson(String astJson) { this.astJson = astJson; }

    public String getAstHash() { return astHash; }
    public void setAstHash(String astHash) { this.astHash = astHash; }

    public String getParserUsed() { return parserUsed; }
    public void setParserUsed(String parserUsed) { this.parserUsed = parserUsed; }

    public String getParserVersion() { return parserVersion; }
    public void setParserVersion(String parserVersion) { this.parserVersion = parserVersion; }

    public BigDecimal getParsingTimeMs() { return parsingTimeMs; }
    public void setParsingTimeMs(BigDecimal parsingTimeMs) { this.parsingTimeMs = parsingTimeMs; }

    public Boolean getIsValid() { return isValid; }
    public void setIsValid(Boolean isValid) { this.isValid = isValid; }

    public String getParseErrors() { return parseErrors; }
    public void setParseErrors(String parseErrors) { this.parseErrors = parseErrors; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }

    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }

    public List<AstNode> getNodes() { return nodes; }
    public void setNodes(List<AstNode> nodes) { this.nodes = nodes; }
}