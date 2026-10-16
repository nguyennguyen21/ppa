package makko.dev.domain.entity.view;

import makko.dev.domain.enums.ActorType;
import java.math.BigDecimal;
import java.time.LocalDateTime;

public class FeatureMetricsFullView {
    private Integer featureId;
    private Integer codeId;
    private String language;
    private String studentName;
    private ActorType authorType;
    private Integer codesnippetsId;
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
    private String featureVersion;
    private BigDecimal calculationTimeMs;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public FeatureMetricsFullView() {}

    public Integer getFeatureId() { return featureId; }
    public void setFeatureId(Integer featureId) { this.featureId = featureId; }

    public Integer getCodeId() { return codeId; }
    public void setCodeId(Integer codeId) { this.codeId = codeId; }

    public String getLanguage() { return language; }
    public void setLanguage(String language) { this.language = language; }

    public String getStudentName() { return studentName; }
    public void setStudentName(String studentName) { this.studentName = studentName; }

    public ActorType getAuthorType() { return authorType; }
    public void setAuthorType(ActorType authorType) { this.authorType = authorType; }

    public Integer getCodesnippetsId() { return codesnippetsId; }
    public void setCodesnippetsId(Integer codesnippetsId) { this.codesnippetsId = codesnippetsId; }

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

    public String getFeatureVersion() { return featureVersion; }
    public void setFeatureVersion(String featureVersion) { this.featureVersion = featureVersion; }

    public BigDecimal getCalculationTimeMs() { return calculationTimeMs; }
    public void setCalculationTimeMs(BigDecimal calculationTimeMs) { this.calculationTimeMs = calculationTimeMs; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }

    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}