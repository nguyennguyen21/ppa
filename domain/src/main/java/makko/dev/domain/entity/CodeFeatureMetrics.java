package makko.dev.domain.entity;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public class CodeFeatureMetrics {

    private Integer featureId;
    private CodeSnippet codeSnippet;
    private Integer interpolatedStringCount;
    private Integer statementCount;
    private Integer lineCount;
    private Integer totalLines;
    private Integer nonWhitespaceLines;
    private Integer functionCountFeat;
    private Integer variableCountFeat;
    private Integer parameterCount;
    private Integer loopCountFeat;
    private Integer conditionalCount;
    private BigDecimal averageLineLength;
    private BigDecimal blankLineRatio;
    private Integer namespaceCount;
    private Integer expressionStatementCount;
    private BigDecimal functionLengthAvg;
    private Integer functionLengthMax;
    private BigDecimal nestingDepthAvg;
    private Integer nestingDepthMax;
    private Integer returnStatementCount;
    private Integer classCountFeat;
    private Integer controlStructureCount;
    private BigDecimal indentationConsistency;
    private BigDecimal functionNamingConsistency;
    private BigDecimal variableNamingConsistency;
    private BigDecimal classNamingConsistency;
    private BigDecimal constantNamingConsistency;
    private BigDecimal commentRatio;
    private Integer commentCountFeat;
    private BigDecimal functionNameLengthAvg;
    private BigDecimal variableNameLengthAvg;
    private BigDecimal whitespaceRatio;
    private Integer cyclomaticComplexityFeat;
    private BigDecimal avgCyclomaticComplexity;
    private Integer uniqueIdentifierCount;

    // ===== P2: lexical / stylometric features (khong dung tree-sitter) =====
    /** Do bat thuong cua phan bo ten identifier (Shannon entropy, 0..1). */
    private BigDecimal identifierEntropy;
    /** So tu trung binh tren moi dong comment. */
    private BigDecimal commentWordDensity;
    /** Ty le dong vua co code vua co comment trailing. */
    private BigDecimal inlineCommentRatio;
    /** Ty le comment dang docstring/doc-comment tren tong comment. */
    private BigDecimal docCommentRatio;
    /** So token (identifier + so + toan tu) uoc luong. */
    private Integer tokenCount;
    /** Ty le token khac nhau tren tong token. */
    private BigDecimal uniqueTokenRatio;
    /** Do dai trung binh cua token. */
    private BigDecimal averageTokenLength;
    /** Do lech chuan do dai dong (style on dinh hay khong). */
    private BigDecimal lineLengthStdDev;
    /** Do dai dong lon nhat. */
    private Integer maxLineLength;
    /** Phuong sai do sau thut le (thut le deu hay lon xon). */
    private BigDecimal indentationVariance;
    /** Ty le magic number tren tong numeric literal. */
    private BigDecimal magicNumberRatio;
    /** So dau hieu C++ hien dai: auto, std::, nullptr, constexpr, smart pointer. */
    private Integer modernCppFeatureCount;
    /** So vong for dang range-based. */
    private Integer rangeForCount;
    /** So cau lenh I/O (cin/cout/scanf/printf/getline). */
    private Integer ioStatementCount;
    /** Do lech chuan do dai cac ham. */
    private BigDecimal functionLengthStdDev;

    private String featureVersion;
    private BigDecimal calculationTimeMs;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public CodeFeatureMetrics() {}

    public Integer getFeatureId() { return featureId; }
    public void setFeatureId(Integer featureId) { this.featureId = featureId; }

    public CodeSnippet getCodeSnippet() { return codeSnippet; }
    public void setCodeSnippet(CodeSnippet codeSnippet) { this.codeSnippet = codeSnippet; }

    public Integer getInterpolatedStringCount() { return interpolatedStringCount; }
    public void setInterpolatedStringCount(Integer interpolatedStringCount) { this.interpolatedStringCount = interpolatedStringCount; }

    public Integer getStatementCount() { return statementCount; }
    public void setStatementCount(Integer statementCount) { this.statementCount = statementCount; }

    public Integer getLineCount() { return lineCount; }
    public void setLineCount(Integer lineCount) { this.lineCount = lineCount; }

    public Integer getTotalLines() { return totalLines; }
    public void setTotalLines(Integer totalLines) { this.totalLines = totalLines; }

    public Integer getNonWhitespaceLines() { return nonWhitespaceLines; }
    public void setNonWhitespaceLines(Integer nonWhitespaceLines) { this.nonWhitespaceLines = nonWhitespaceLines; }

    public Integer getFunctionCountFeat() { return functionCountFeat; }
    public void setFunctionCountFeat(Integer functionCountFeat) { this.functionCountFeat = functionCountFeat; }

    public Integer getVariableCountFeat() { return variableCountFeat; }
    public void setVariableCountFeat(Integer variableCountFeat) { this.variableCountFeat = variableCountFeat; }

    public Integer getParameterCount() { return parameterCount; }
    public void setParameterCount(Integer parameterCount) { this.parameterCount = parameterCount; }

    public Integer getLoopCountFeat() { return loopCountFeat; }
    public void setLoopCountFeat(Integer loopCountFeat) { this.loopCountFeat = loopCountFeat; }

    public Integer getConditionalCount() { return conditionalCount; }
    public void setConditionalCount(Integer conditionalCount) { this.conditionalCount = conditionalCount; }

    public BigDecimal getAverageLineLength() { return averageLineLength; }
    public void setAverageLineLength(BigDecimal averageLineLength) { this.averageLineLength = averageLineLength; }

    public BigDecimal getBlankLineRatio() { return blankLineRatio; }
    public void setBlankLineRatio(BigDecimal blankLineRatio) { this.blankLineRatio = blankLineRatio; }

    public Integer getNamespaceCount() { return namespaceCount; }
    public void setNamespaceCount(Integer namespaceCount) { this.namespaceCount = namespaceCount; }

    public Integer getExpressionStatementCount() { return expressionStatementCount; }
    public void setExpressionStatementCount(Integer expressionStatementCount) { this.expressionStatementCount = expressionStatementCount; }

    public BigDecimal getFunctionLengthAvg() { return functionLengthAvg; }
    public void setFunctionLengthAvg(BigDecimal functionLengthAvg) { this.functionLengthAvg = functionLengthAvg; }

    public Integer getFunctionLengthMax() { return functionLengthMax; }
    public void setFunctionLengthMax(Integer functionLengthMax) { this.functionLengthMax = functionLengthMax; }

    public BigDecimal getNestingDepthAvg() { return nestingDepthAvg; }
    public void setNestingDepthAvg(BigDecimal nestingDepthAvg) { this.nestingDepthAvg = nestingDepthAvg; }

    public Integer getNestingDepthMax() { return nestingDepthMax; }
    public void setNestingDepthMax(Integer nestingDepthMax) { this.nestingDepthMax = nestingDepthMax; }

    public Integer getReturnStatementCount() { return returnStatementCount; }
    public void setReturnStatementCount(Integer returnStatementCount) { this.returnStatementCount = returnStatementCount; }

    public Integer getClassCountFeat() { return classCountFeat; }
    public void setClassCountFeat(Integer classCountFeat) { this.classCountFeat = classCountFeat; }

    public Integer getControlStructureCount() { return controlStructureCount; }
    public void setControlStructureCount(Integer controlStructureCount) { this.controlStructureCount = controlStructureCount; }

    public BigDecimal getIndentationConsistency() { return indentationConsistency; }
    public void setIndentationConsistency(BigDecimal indentationConsistency) { this.indentationConsistency = indentationConsistency; }

    public BigDecimal getFunctionNamingConsistency() { return functionNamingConsistency; }
    public void setFunctionNamingConsistency(BigDecimal functionNamingConsistency) { this.functionNamingConsistency = functionNamingConsistency; }

    public BigDecimal getVariableNamingConsistency() { return variableNamingConsistency; }
    public void setVariableNamingConsistency(BigDecimal variableNamingConsistency) { this.variableNamingConsistency = variableNamingConsistency; }

    public BigDecimal getClassNamingConsistency() { return classNamingConsistency; }
    public void setClassNamingConsistency(BigDecimal classNamingConsistency) { this.classNamingConsistency = classNamingConsistency; }

    public BigDecimal getConstantNamingConsistency() { return constantNamingConsistency; }
    public void setConstantNamingConsistency(BigDecimal constantNamingConsistency) { this.constantNamingConsistency = constantNamingConsistency; }

    public BigDecimal getCommentRatio() { return commentRatio; }
    public void setCommentRatio(BigDecimal commentRatio) { this.commentRatio = commentRatio; }

    public Integer getCommentCountFeat() { return commentCountFeat; }
    public void setCommentCountFeat(Integer commentCountFeat) { this.commentCountFeat = commentCountFeat; }

    public BigDecimal getFunctionNameLengthAvg() { return functionNameLengthAvg; }
    public void setFunctionNameLengthAvg(BigDecimal functionNameLengthAvg) { this.functionNameLengthAvg = functionNameLengthAvg; }

    public BigDecimal getVariableNameLengthAvg() { return variableNameLengthAvg; }
    public void setVariableNameLengthAvg(BigDecimal variableNameLengthAvg) { this.variableNameLengthAvg = variableNameLengthAvg; }

    public BigDecimal getWhitespaceRatio() { return whitespaceRatio; }
    public void setWhitespaceRatio(BigDecimal whitespaceRatio) { this.whitespaceRatio = whitespaceRatio; }

    public Integer getCyclomaticComplexityFeat() { return cyclomaticComplexityFeat; }
    public void setCyclomaticComplexityFeat(Integer cyclomaticComplexityFeat) { this.cyclomaticComplexityFeat = cyclomaticComplexityFeat; }

    public BigDecimal getAvgCyclomaticComplexity() { return avgCyclomaticComplexity; }
    public void setAvgCyclomaticComplexity(BigDecimal avgCyclomaticComplexity) { this.avgCyclomaticComplexity = avgCyclomaticComplexity; }

    public Integer getUniqueIdentifierCount() { return uniqueIdentifierCount; }
    public void setUniqueIdentifierCount(Integer uniqueIdentifierCount) { this.uniqueIdentifierCount = uniqueIdentifierCount; }

    public BigDecimal getIdentifierEntropy() { return identifierEntropy; }
    public void setIdentifierEntropy(BigDecimal identifierEntropy) { this.identifierEntropy = identifierEntropy; }

    public BigDecimal getCommentWordDensity() { return commentWordDensity; }
    public void setCommentWordDensity(BigDecimal commentWordDensity) { this.commentWordDensity = commentWordDensity; }

    public BigDecimal getInlineCommentRatio() { return inlineCommentRatio; }
    public void setInlineCommentRatio(BigDecimal inlineCommentRatio) { this.inlineCommentRatio = inlineCommentRatio; }

    public BigDecimal getDocCommentRatio() { return docCommentRatio; }
    public void setDocCommentRatio(BigDecimal docCommentRatio) { this.docCommentRatio = docCommentRatio; }

    public Integer getTokenCount() { return tokenCount; }
    public void setTokenCount(Integer tokenCount) { this.tokenCount = tokenCount; }

    public BigDecimal getUniqueTokenRatio() { return uniqueTokenRatio; }
    public void setUniqueTokenRatio(BigDecimal uniqueTokenRatio) { this.uniqueTokenRatio = uniqueTokenRatio; }

    public BigDecimal getAverageTokenLength() { return averageTokenLength; }
    public void setAverageTokenLength(BigDecimal averageTokenLength) { this.averageTokenLength = averageTokenLength; }

    public BigDecimal getLineLengthStdDev() { return lineLengthStdDev; }
    public void setLineLengthStdDev(BigDecimal lineLengthStdDev) { this.lineLengthStdDev = lineLengthStdDev; }

    public Integer getMaxLineLength() { return maxLineLength; }
    public void setMaxLineLength(Integer maxLineLength) { this.maxLineLength = maxLineLength; }

    public BigDecimal getIndentationVariance() { return indentationVariance; }
    public void setIndentationVariance(BigDecimal indentationVariance) { this.indentationVariance = indentationVariance; }

    public BigDecimal getMagicNumberRatio() { return magicNumberRatio; }
    public void setMagicNumberRatio(BigDecimal magicNumberRatio) { this.magicNumberRatio = magicNumberRatio; }

    public Integer getModernCppFeatureCount() { return modernCppFeatureCount; }
    public void setModernCppFeatureCount(Integer modernCppFeatureCount) { this.modernCppFeatureCount = modernCppFeatureCount; }

    public Integer getRangeForCount() { return rangeForCount; }
    public void setRangeForCount(Integer rangeForCount) { this.rangeForCount = rangeForCount; }

    public Integer getIoStatementCount() { return ioStatementCount; }
    public void setIoStatementCount(Integer ioStatementCount) { this.ioStatementCount = ioStatementCount; }

    public BigDecimal getFunctionLengthStdDev() { return functionLengthStdDev; }
    public void setFunctionLengthStdDev(BigDecimal functionLengthStdDev) { this.functionLengthStdDev = functionLengthStdDev; }

    public String getFeatureVersion() { return featureVersion; }
    public void setFeatureVersion(String featureVersion) { this.featureVersion = featureVersion; }

    public BigDecimal getCalculationTimeMs() { return calculationTimeMs; }
    public void setCalculationTimeMs(BigDecimal calculationTimeMs) { this.calculationTimeMs = calculationTimeMs; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }

    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}