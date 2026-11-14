package makko.dev.infrastructure.persistence.mapper;

import org.springframework.stereotype.Component;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

@Component
public class CodeFeatureMetricsMapper {
    private final CodeSnippetMapper codeSnippetMapper;

    public CodeFeatureMetricsMapper(CodeSnippetMapper codeSnippetMapper) {
        this.codeSnippetMapper = codeSnippetMapper;
    }

    public makko.dev.domain.entity.CodeFeatureMetrics toDomain(makko.dev.infrastructure.persistence.model.CodeFeatureMetrics jpa) {
        if (jpa == null) return null;
        makko.dev.domain.entity.CodeFeatureMetrics d = new makko.dev.domain.entity.CodeFeatureMetrics();
        d.setFeatureId(jpa.getFeatureId());
        if (jpa.getCodeSnippet() != null) d.setCodeSnippet(codeSnippetMapper.toDomain(jpa.getCodeSnippet()));
        d.setInterpolatedStringCount(jpa.getInterpolatedStringCount());
        d.setStatementCount(jpa.getStatementCount());
        d.setLineCount(jpa.getLineCount());
        d.setTotalLines(jpa.getTotalLines());
        d.setNonWhitespaceLines(jpa.getNonWhitespaceLines());
        d.setFunctionCountFeat(jpa.getFunctionCountFeat());
        d.setVariableCountFeat(jpa.getVariableCountFeat());
        d.setParameterCount(jpa.getParameterCount());
        d.setLoopCountFeat(jpa.getLoopCountFeat());
        d.setConditionalCount(jpa.getConditionalCount());
        d.setAverageLineLength(jpa.getAverageLineLength());
        d.setBlankLineRatio(jpa.getBlankLineRatio());
        d.setNamespaceCount(jpa.getNamespaceCount());
        d.setExpressionStatementCount(jpa.getExpressionStatementCount());
        d.setFunctionLengthAvg(jpa.getFunctionLengthAvg());
        d.setFunctionLengthMax(jpa.getFunctionLengthMax());
        d.setNestingDepthAvg(jpa.getNestingDepthAvg());
        d.setNestingDepthMax(jpa.getNestingDepthMax());
        d.setReturnStatementCount(jpa.getReturnStatementCount());
        d.setClassCountFeat(jpa.getClassCountFeat());
        d.setControlStructureCount(jpa.getControlStructureCount());
        d.setIndentationConsistency(jpa.getIndentationConsistency());
        d.setFunctionNamingConsistency(jpa.getFunctionNamingConsistency());
        d.setVariableNamingConsistency(jpa.getVariableNamingConsistency());
        d.setClassNamingConsistency(jpa.getClassNamingConsistency());
        d.setConstantNamingConsistency(jpa.getConstantNamingConsistency());
        d.setCommentRatio(jpa.getCommentRatio());
        d.setCommentCountFeat(jpa.getCommentCountFeat());
        d.setFunctionNameLengthAvg(jpa.getFunctionNameLengthAvg());
        d.setVariableNameLengthAvg(jpa.getVariableNameLengthAvg());
        d.setWhitespaceRatio(jpa.getWhitespaceRatio());
        d.setCyclomaticComplexityFeat(jpa.getCyclomaticComplexityFeat());
        d.setAvgCyclomaticComplexity(jpa.getAvgCyclomaticComplexity());
        d.setUniqueIdentifierCount(jpa.getUniqueIdentifierCount());
        d.setIdentifierEntropy(jpa.getIdentifierEntropy());
        d.setCommentWordDensity(jpa.getCommentWordDensity());
        d.setInlineCommentRatio(jpa.getInlineCommentRatio());
        d.setDocCommentRatio(jpa.getDocCommentRatio());
        d.setTokenCount(jpa.getTokenCount());
        d.setUniqueTokenRatio(jpa.getUniqueTokenRatio());
        d.setAverageTokenLength(jpa.getAverageTokenLength());
        d.setLineLengthStdDev(jpa.getLineLengthStdDev());
        d.setMaxLineLength(jpa.getMaxLineLength());
        d.setIndentationVariance(jpa.getIndentationVariance());
        d.setMagicNumberRatio(jpa.getMagicNumberRatio());
        d.setModernCppFeatureCount(jpa.getModernCppFeatureCount());
        d.setRangeForCount(jpa.getRangeForCount());
        d.setIoStatementCount(jpa.getIoStatementCount());
        d.setFunctionLengthStdDev(jpa.getFunctionLengthStdDev());
        d.setFeatureVersion(jpa.getFeatureVersion());
        d.setCalculationTimeMs(jpa.getCalculationTimeMs());
        d.setCreatedAt(jpa.getCreatedAt());
        d.setUpdatedAt(jpa.getUpdatedAt());
        return d;
    }

    public makko.dev.infrastructure.persistence.model.CodeFeatureMetrics toEntity(makko.dev.domain.entity.CodeFeatureMetrics d) {
        if (d == null) return null;
        makko.dev.infrastructure.persistence.model.CodeFeatureMetrics jpa = new makko.dev.infrastructure.persistence.model.CodeFeatureMetrics();
        jpa.setFeatureId(d.getFeatureId());
        if (d.getCodeSnippet() != null) jpa.setCodeSnippet(codeSnippetMapper.toEntity(d.getCodeSnippet()));
        jpa.setInterpolatedStringCount(d.getInterpolatedStringCount());
        jpa.setStatementCount(d.getStatementCount());
        jpa.setLineCount(d.getLineCount());
        jpa.setTotalLines(d.getTotalLines());
        jpa.setNonWhitespaceLines(d.getNonWhitespaceLines());
        jpa.setFunctionCountFeat(d.getFunctionCountFeat());
        jpa.setVariableCountFeat(d.getVariableCountFeat());
        jpa.setParameterCount(d.getParameterCount());
        jpa.setLoopCountFeat(d.getLoopCountFeat());
        jpa.setConditionalCount(d.getConditionalCount());
        jpa.setAverageLineLength(d.getAverageLineLength());
        jpa.setBlankLineRatio(d.getBlankLineRatio());
        jpa.setNamespaceCount(d.getNamespaceCount());
        jpa.setExpressionStatementCount(d.getExpressionStatementCount());
        jpa.setFunctionLengthAvg(d.getFunctionLengthAvg());
        jpa.setFunctionLengthMax(d.getFunctionLengthMax());
        jpa.setNestingDepthAvg(d.getNestingDepthAvg());
        jpa.setNestingDepthMax(d.getNestingDepthMax());
        jpa.setReturnStatementCount(d.getReturnStatementCount());
        jpa.setClassCountFeat(d.getClassCountFeat());
        jpa.setControlStructureCount(d.getControlStructureCount());
        jpa.setIndentationConsistency(d.getIndentationConsistency());
        jpa.setFunctionNamingConsistency(d.getFunctionNamingConsistency());
        jpa.setVariableNamingConsistency(d.getVariableNamingConsistency());
        jpa.setClassNamingConsistency(d.getClassNamingConsistency());
        jpa.setConstantNamingConsistency(d.getConstantNamingConsistency());
        jpa.setCommentRatio(d.getCommentRatio());
        jpa.setCommentCountFeat(d.getCommentCountFeat());
        jpa.setFunctionNameLengthAvg(d.getFunctionNameLengthAvg());
        jpa.setVariableNameLengthAvg(d.getVariableNameLengthAvg());
        jpa.setWhitespaceRatio(d.getWhitespaceRatio());
        jpa.setCyclomaticComplexityFeat(d.getCyclomaticComplexityFeat());
        jpa.setAvgCyclomaticComplexity(d.getAvgCyclomaticComplexity());
        jpa.setUniqueIdentifierCount(d.getUniqueIdentifierCount());
        jpa.setIdentifierEntropy(d.getIdentifierEntropy());
        jpa.setCommentWordDensity(d.getCommentWordDensity());
        jpa.setInlineCommentRatio(d.getInlineCommentRatio());
        jpa.setDocCommentRatio(d.getDocCommentRatio());
        jpa.setTokenCount(d.getTokenCount());
        jpa.setUniqueTokenRatio(d.getUniqueTokenRatio());
        jpa.setAverageTokenLength(d.getAverageTokenLength());
        jpa.setLineLengthStdDev(d.getLineLengthStdDev());
        jpa.setMaxLineLength(d.getMaxLineLength());
        jpa.setIndentationVariance(d.getIndentationVariance());
        jpa.setMagicNumberRatio(d.getMagicNumberRatio());
        jpa.setModernCppFeatureCount(d.getModernCppFeatureCount());
        jpa.setRangeForCount(d.getRangeForCount());
        jpa.setIoStatementCount(d.getIoStatementCount());
        jpa.setFunctionLengthStdDev(d.getFunctionLengthStdDev());
        jpa.setFeatureVersion(d.getFeatureVersion());
        jpa.setCalculationTimeMs(d.getCalculationTimeMs());
        jpa.setCreatedAt(d.getCreatedAt());
        jpa.setUpdatedAt(d.getUpdatedAt());
        return jpa;
    }

    public List<makko.dev.domain.entity.CodeFeatureMetrics> toDomainList(List<makko.dev.infrastructure.persistence.model.CodeFeatureMetrics> l) {
        return l == null ? Collections.emptyList() : l.stream().map(this::toDomain).collect(Collectors.toList());
    }

    public List<makko.dev.infrastructure.persistence.model.CodeFeatureMetrics> toEntityList(List<makko.dev.domain.entity.CodeFeatureMetrics> l) {
        return l == null ? Collections.emptyList() : l.stream().map(this::toEntity).collect(Collectors.toList());
    }
}