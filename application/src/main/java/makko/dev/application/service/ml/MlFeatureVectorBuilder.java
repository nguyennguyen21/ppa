package makko.dev.application.service.ml;

import makko.dev.application.service.snippet.analysis.FeatureEngineeringService;
import makko.dev.domain.entity.CodeFeatureMetrics;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * Chuyen CodeFeatureMetrics (+ derived features) thanh vector double cho ML.
 * Thu tu feature duoc co dinh trong FEATURE_NAMES de train/test nhat quan.
 */
public final class MlFeatureVectorBuilder {

    public static final String[] FEATURE_NAMES = new String[] {
        // base metrics
        "lineCount", "totalLines", "nonWhitespaceLines", "functionCountFeat", "variableCountFeat",
        "parameterCount", "loopCountFeat", "conditionalCount", "averageLineLength", "blankLineRatio",
        "namespaceCount", "expressionStatementCount", "functionLengthAvg", "functionLengthMax",
        "nestingDepthAvg", "nestingDepthMax", "returnStatementCount", "classCountFeat",
        "controlStructureCount", "indentationConsistency", "functionNamingConsistency",
        "variableNamingConsistency", "classNamingConsistency", "constantNamingConsistency",
        "commentRatio", "commentCountFeat", "functionNameLengthAvg", "variableNameLengthAvg",
        "whitespaceRatio", "cyclomaticComplexityFeat", "avgCyclomaticComplexity",
        "uniqueIdentifierCount", "statementCount",
        // derived
        "commentDensity", "commentPerFunction", "commentPerStatement", "commentNamingSynergy",
        "commentComplexityRatio", "complexityDensity", "identifierDensity", "functionDensity",
        "controlDensity", "variableDensity", "variablePerFunction", "paramPerFunction",
        "complexityPerFunction", "controlPerFunction", "returnPerFunction", "loopVsConditional",
        "controlRatio", "namingLengthDiff", "namingLengthRatio", "perfectNaming",
        "perfectVarNaming", "shortVarNames", "shortFuncNames", "noBlankLines", "highComplexity",
        "deepNesting", "hasAnyComment", "namingQualityScore", "aiStyleScore"
    };

    private MlFeatureVectorBuilder() {}

    public static double[] toVector(CodeFeatureMetrics m, FeatureEngineeringService fe) {
        if (m == null) return new double[FEATURE_NAMES.length];
        FeatureEngineeringService.DerivedFeatures d = (fe != null) ? fe.derive(m) : null;

        List<Double> v = new ArrayList<>();
        // base
        v.add(dbl(m.getLineCount()));
        v.add(dbl(m.getTotalLines()));
        v.add(dbl(m.getNonWhitespaceLines()));
        v.add(dbl(m.getFunctionCountFeat()));
        v.add(dbl(m.getVariableCountFeat()));
        v.add(dbl(m.getParameterCount()));
        v.add(dbl(m.getLoopCountFeat()));
        v.add(dbl(m.getConditionalCount()));
        v.add(bd(m.getAverageLineLength()));
        v.add(bd(m.getBlankLineRatio()));
        v.add(dbl(m.getNamespaceCount()));
        v.add(dbl(m.getExpressionStatementCount()));
        v.add(bd(m.getFunctionLengthAvg()));
        v.add(dbl(m.getFunctionLengthMax()));
        v.add(bd(m.getNestingDepthAvg()));
        v.add(dbl(m.getNestingDepthMax()));
        v.add(dbl(m.getReturnStatementCount()));
        v.add(dbl(m.getClassCountFeat()));
        v.add(dbl(m.getControlStructureCount()));
        v.add(bd(m.getIndentationConsistency()));
        v.add(bd(m.getFunctionNamingConsistency()));
        v.add(bd(m.getVariableNamingConsistency()));
        v.add(bd(m.getClassNamingConsistency()));
        v.add(bd(m.getConstantNamingConsistency()));
        v.add(bd(m.getCommentRatio()));
        v.add(dbl(m.getCommentCountFeat()));
        v.add(bd(m.getFunctionNameLengthAvg()));
        v.add(bd(m.getVariableNameLengthAvg()));
        v.add(bd(m.getWhitespaceRatio()));
        v.add(dbl(m.getCyclomaticComplexityFeat()));
        v.add(bd(m.getAvgCyclomaticComplexity()));
        v.add(dbl(m.getUniqueIdentifierCount()));
        v.add(dbl(m.getStatementCount()));
        // derived
        if (d != null) {
            v.add(bd(d.commentDensity()));
            v.add(bd(d.commentPerFunction()));
            v.add(bd(d.commentPerStatement()));
            v.add(bd(d.commentNamingSynergy()));
            v.add(bd(d.commentComplexityRatio()));
            v.add(bd(d.complexityDensity()));
            v.add(bd(d.identifierDensity()));
            v.add(bd(d.functionDensity()));
            v.add(bd(d.controlDensity()));
            v.add(bd(d.variableDensity()));
            v.add(bd(d.variablePerFunction()));
            v.add(bd(d.paramPerFunction()));
            v.add(bd(d.complexityPerFunction()));
            v.add(bd(d.controlPerFunction()));
            v.add(bd(d.returnPerFunction()));
            v.add(bd(d.loopVsConditional()));
            v.add(bd(d.controlRatio()));
            v.add(bd(d.namingLengthDiff()));
            v.add(bd(d.namingLengthRatio()));
            v.add((double) d.perfectNaming());
            v.add((double) d.perfectVarNaming());
            v.add((double) d.shortVarNames());
            v.add((double) d.shortFuncNames());
            v.add((double) d.noBlankLines());
            v.add((double) d.highComplexity());
            v.add((double) d.deepNesting());
            v.add((double) d.hasAnyComment());
            v.add(bd(d.namingQualityScore()));
            v.add(bd(d.aiStyleScore()));
        } else {
            for (int i = 0; i < 29; i++) v.add(0.0);
        }

        double[] arr = new double[v.size()];
        for (int i = 0; i < v.size(); i++) arr[i] = v.get(i);
        return arr;
    }

    private static double dbl(Integer x) { return x == null ? 0.0 : x.doubleValue(); }
    private static double bd(BigDecimal x) { return x == null ? 0.0 : x.doubleValue(); }
}
