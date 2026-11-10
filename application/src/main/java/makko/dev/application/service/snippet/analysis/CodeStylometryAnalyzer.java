package makko.dev.application.service.snippet.analysis;

import lombok.RequiredArgsConstructor;
import makko.dev.domain.entity.CodeFeatureMetrics;
import makko.dev.domain.entity.CodeSnippet;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;

/**
 * Facade Service: dieu phoi va gom nhom ket qua tu 7 service phan tich dac trung.
 * (Da sua: khong cast sang Map; tra ve CodeFeatureMetrics truc tiep.)
 */
@Service
@RequiredArgsConstructor
public class CodeStylometryAnalyzer {

    private final CodeMetricsCalculationService metricsService;
    private final CodeStructureAnalysisService structureService;
    private final ComplexityAnalysisService complexityService;
    private final FormattingAnalysisService formattingService;
    private final IdentifierAnalysisService identifierService;
    private final NamingConsistencyService namingService;
    private final ReadabilityAnalysisService readabilityService;

    public CodeFeatureMetrics analyzeAndBuildMetrics(CodeSnippet snippet) {
        CodeFeatureMetrics metrics = new CodeFeatureMetrics();
        if (snippet == null) return metrics;
        metrics.setCodeSnippet(snippet);

        // 1. Code Metrics (tra ve entity truc tiep)
        CodeFeatureMetrics mData = metricsService.calculateMetrics(snippet);
        copyMetrics(metrics, mData);

        // 2..7: cac service khac tra ve Map<String,Object> -> ap dung an toan
        applyStructure(metrics, structureService.analyzeStructure(snippet));
        applyComplexity(metrics, complexityService.analyzeComplexity(snippet));
        applyFormatting(metrics, formattingService.analyzeFormatting(snippet));
        applyIdentifiers(metrics, identifierService.analyzeIdentifiers(snippet));
        applyNaming(metrics, namingService.analyzeNamingConsistency(snippet));
        applyReadability(metrics, readabilityService.analyzeReadability(snippet));

        return metrics;
    }

    private void copyMetrics(CodeFeatureMetrics target, CodeFeatureMetrics src) {
        if (src == null) return;
        target.setLineCount(src.getLineCount());
        target.setTotalLines(src.getTotalLines());
        target.setFunctionCountFeat(src.getFunctionCountFeat());
        target.setVariableCountFeat(src.getVariableCountFeat());
        target.setLoopCountFeat(src.getLoopCountFeat());
        target.setConditionalCount(src.getConditionalCount());
        target.setClassCountFeat(src.getClassCountFeat());
        target.setStatementCount(src.getStatementCount());
        target.setControlStructureCount(src.getControlStructureCount());
        target.setReturnStatementCount(src.getReturnStatementCount());
        target.setCyclomaticComplexityFeat(src.getCyclomaticComplexityFeat());
        target.setAvgCyclomaticComplexity(src.getAvgCyclomaticComplexity());
        target.setNestingDepthMax(src.getNestingDepthMax());
        target.setNestingDepthAvg(src.getNestingDepthAvg());
        target.setUniqueIdentifierCount(src.getUniqueIdentifierCount());
        target.setVariableNameLengthAvg(src.getVariableNameLengthAvg());
        target.setFunctionNamingConsistency(src.getFunctionNamingConsistency());
        target.setVariableNamingConsistency(src.getVariableNamingConsistency());
        target.setClassNamingConsistency(src.getClassNamingConsistency());
        target.setConstantNamingConsistency(src.getConstantNamingConsistency());
        target.setCommentCountFeat(src.getCommentCountFeat());
        target.setCommentRatio(src.getCommentRatio());
        target.setWhitespaceRatio(src.getWhitespaceRatio());
        target.setParameterCount(src.getParameterCount());
        target.setNamespaceCount(src.getNamespaceCount());
        target.setExpressionStatementCount(src.getExpressionStatementCount());
        target.setFunctionLengthAvg(src.getFunctionLengthAvg());
        target.setFunctionLengthMax(src.getFunctionLengthMax());
        target.setFunctionNameLengthAvg(src.getFunctionNameLengthAvg());
        target.setAverageLineLength(src.getAverageLineLength());
        target.setBlankLineRatio(src.getBlankLineRatio());
        target.setIndentationConsistency(src.getIndentationConsistency());
        target.setInterpolatedStringCount(src.getInterpolatedStringCount());
        target.setTotalLines(src.getTotalLines());
        target.setNonWhitespaceLines(src.getNonWhitespaceLines());
    }

    @SuppressWarnings("unchecked")
    private Integer getInt(Object v) {
        if (v instanceof Number) return ((Number) v).intValue();
        return null;
    }
    @SuppressWarnings("unchecked")
    private BigDecimal getBd(Object v) {
        if (v instanceof BigDecimal) return (BigDecimal) v;
        if (v instanceof Number) return BigDecimal.valueOf(((Number) v).doubleValue());
        return null;
    }

    private void applyStructure(CodeFeatureMetrics m, java.util.Map<String, Object> d) {
        if (d == null) return;
        if (d.containsKey("namespaceCount")) m.setNamespaceCount(getInt(d.get("namespaceCount")));
        if (d.containsKey("maxNestingDepth")) m.setNestingDepthMax(getInt(d.get("maxNestingDepth")));
        if (d.containsKey("expressionStatementCount")) m.setExpressionStatementCount(getInt(d.get("expressionStatementCount")));
    }

    private void applyComplexity(CodeFeatureMetrics m, java.util.Map<String, Object> d) {
        if (d == null) return;
        if (d.containsKey("totalCyclomaticComplexity")) m.setCyclomaticComplexityFeat(getInt(d.get("totalCyclomaticComplexity")));
        if (d.containsKey("averageCyclomaticComplexity")) m.setAvgCyclomaticComplexity(getBd(d.get("averageCyclomaticComplexity")));
    }

    private void applyFormatting(CodeFeatureMetrics m, java.util.Map<String, Object> d) {
        if (d == null) return;
        if (d.containsKey("whitespaceRatio")) m.setWhitespaceRatio(getBd(d.get("whitespaceRatio")));
    }

    private void applyIdentifiers(CodeFeatureMetrics m, java.util.Map<String, Object> d) {
        if (d == null) return;
        if (d.containsKey("uniqueIdentifierCount")) m.setUniqueIdentifierCount(getInt(d.get("uniqueIdentifierCount")));
    }

    private void applyNaming(CodeFeatureMetrics m, java.util.Map<String, Object> d) {
        if (d == null) return;
        if (d.containsKey("variableNamingConsistency")) m.setVariableNamingConsistency(getBd(d.get("variableNamingConsistency")));
        if (d.containsKey("functionNamingConsistency")) m.setFunctionNamingConsistency(getBd(d.get("functionNamingConsistency")));
        if (d.containsKey("classNamingConsistency")) m.setClassNamingConsistency(getBd(d.get("classNamingConsistency")));
        if (d.containsKey("constantNamingConsistency")) m.setConstantNamingConsistency(getBd(d.get("constantNamingConsistency")));
    }

    private void applyReadability(CodeFeatureMetrics m, java.util.Map<String, Object> d) {
        if (d == null) return;
        if (d.containsKey("commentCount")) m.setCommentCountFeat(getInt(d.get("commentCount")));
        if (d.containsKey("commentRatio")) m.setCommentRatio(getBd(d.get("commentRatio")));
        if (d.containsKey("averageVariableNameLength")) m.setVariableNameLengthAvg(getBd(d.get("averageVariableNameLength")));
    }
}
