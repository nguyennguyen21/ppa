package makko.dev.application.service.ml.feature;
import makko.dev.application.service.ml.feature.MlFeatureVectorBuilder;

import makko.dev.application.service.ast.AstFeatureExtractor;
import makko.dev.application.service.ast.AstFeatureExtractor.AstFeatures;
import makko.dev.application.service.snippet.analysis.FeatureEngineeringService;
import makko.dev.domain.entity.AstNode;
import makko.dev.domain.entity.CodeFeatureMetrics;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Chuyen CodeFeatureMetrics (+ derived features) thanh vector double cho ML.
 * Thu tu feature goc duoc co dinh trong FEATURE_NAMES; vector day du (co AST)
 * dung FULL_FEATURE_NAMES de train/test nhat quan.
 *
 * <p><b>Tuong thich nguoc:</b> cac feature cu giu nguyen ten va vi tri. Feature
 * moi duoc noi vao cuoi mang, nen model Weka cu (luu theo ten) van duoc map
 * dung qua {@link #toModelVector(double[], String[])}.</p>
 */
public final class MlFeatureVectorBuilder {

    private static final String[] BASE_FEATURE_NAMES = new String[] {
        // base metrics (giu nguyen thu tu cu)
        "lineCount", "totalLines", "nonWhitespaceLines", "functionCountFeat", "variableCountFeat",
        "parameterCount", "loopCountFeat", "conditionalCount", "averageLineLength", "blankLineRatio",
        "namespaceCount", "expressionStatementCount", "functionLengthAvg", "functionLengthMax",
        "nestingDepthAvg", "nestingDepthMax", "returnStatementCount", "classCountFeat",
        "controlStructureCount", "indentationConsistency", "functionNamingConsistency",
        "variableNamingConsistency", "classNamingConsistency", "constantNamingConsistency",
        "commentRatio", "commentCountFeat", "functionNameLengthAvg", "variableNameLengthAvg",
        "whitespaceRatio", "cyclomaticComplexityFeat", "avgCyclomaticComplexity",
        "uniqueIdentifierCount", "statementCount", "interpolatedStringCount",
        // derived
        "commentDensity", "commentPerFunction", "commentPerStatement", "commentNamingSynergy",
        "commentComplexityRatio", "complexityDensity", "identifierDensity", "functionDensity",
        "controlDensity", "variableDensity", "variablePerFunction", "paramPerFunction",
        "complexityPerFunction", "controlPerFunction", "returnPerFunction", "loopVsConditional",
        "controlRatio", "namingLengthDiff", "namingLengthRatio", "perfectNaming",
        "perfectVarNaming", "shortVarNames", "shortFuncNames", "noBlankLines", "highComplexity",
        "deepNesting", "hasAnyComment", "namingQualityScore", "aiStyleScore",
        // P2: lexical / stylometric (khong dung tree-sitter)
        "identifierEntropy", "commentWordDensity", "inlineCommentRatio", "docCommentRatio",
        "tokenCount", "uniqueTokenRatio", "averageTokenLength", "lineLengthStdDev",
        "maxLineLength", "indentationVariance", "magicNumberRatio", "modernCppFeatureCount",
        "rangeForCount", "ioStatementCount", "functionLengthStdDev"
    };

    /** Danh sach 15 dac trung AST (M2.2). */
    public static final String[] AST_FEATURE_NAMES = AstFeatures.featureNames();

    /**
     * Vector day du = 78 feature goc + 15 feature AST (93 chieu).
     *
     * <p>{@link #FEATURE_NAMES} van giu 78 feature goc de khong lam vo cac
     * consumer cu (research 99 chieu, test baseline). Nhung noi nao train/model
     * can dung AST thi doc {@code FULL_FEATURE_NAMES} va goi
     * {@link #toFullVector(CodeFeatureMetrics, FeatureEngineeringService, double[])}.</p>
     */
    public static final String[] FULL_FEATURE_NAMES = concat(BASE_FEATURE_NAMES, AST_FEATURE_NAMES);

    /** Ten cu: 78 feature goc (khong gom AST). */
    public static final String[] FEATURE_NAMES = BASE_FEATURE_NAMES;

    /**
     * Cac feature chi phan anh KICH THUOC file. Chung khong duoc dua vao danh
     * sach ung vien khi chon feature, de model khong "hoc thuoc" file dai la AI.
     *
     * <p>Van duoc giu trong {@link #FULL_FEATURE_NAMES} va trong file export de
     * tuong thich du lieu cu; chi bi loai khoi candidate set khi train.</p>
     */
    public static final Set<String> SIZE_PROXY_FEATURES = Collections.unmodifiableSet(new LinkedHashSet<>(List.of(
            "lineCount", "totalLines", "nonWhitespaceLines", "functionCountFeat", "variableCountFeat",
            "parameterCount", "loopCountFeat", "conditionalCount", "namespaceCount",
            "expressionStatementCount", "functionLengthAvg", "functionLengthMax",
            "returnStatementCount", "classCountFeat", "controlStructureCount", "commentCountFeat",
            "cyclomaticComplexityFeat", "avgCyclomaticComplexity", "uniqueIdentifierCount",
            "statementCount",
            // AST: cac feature dem kich thuoc cay cung ti le voi do dai file.
            "astNodeCount", "astDepth", "astBranchCount", "astLeafCount", "maxControlDepth"
    )));

    /** Danh sach feature duoc phep chon lam ung vien khi train. */
    public static final String[] MODEL_CANDIDATE_NAMES;

    private static final Map<String, Integer> FEATURE_INDEX;

    static {
        FEATURE_INDEX = new LinkedHashMap<>();
        for (int i = 0; i < FULL_FEATURE_NAMES.length; i++) {
            FEATURE_INDEX.put(FULL_FEATURE_NAMES[i], i);
        }
        List<String> candidates = new ArrayList<>();
        for (String name : FULL_FEATURE_NAMES) {
            if (!SIZE_PROXY_FEATURES.contains(name)) {
                candidates.add(name);
            }
        }
        MODEL_CANDIDATE_NAMES = candidates.toArray(new String[0]);
    }

    private MlFeatureVectorBuilder() {}

    public static int indexOf(String featureName) {
        Integer idx = FEATURE_INDEX.get(featureName);
        return idx == null ? -1 : idx;
    }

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
        v.add(dbl(m.getInterpolatedStringCount()));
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

        // P2: lexical / stylometric
        v.add(bd(m.getIdentifierEntropy()));
        v.add(bd(m.getCommentWordDensity()));
        v.add(bd(m.getInlineCommentRatio()));
        v.add(bd(m.getDocCommentRatio()));
        v.add(dbl(m.getTokenCount()));
        v.add(bd(m.getUniqueTokenRatio()));
        v.add(bd(m.getAverageTokenLength()));
        v.add(bd(m.getLineLengthStdDev()));
        v.add(dbl(m.getMaxLineLength()));
        v.add(bd(m.getIndentationVariance()));
        v.add(bd(m.getMagicNumberRatio()));
        v.add(dbl(m.getModernCppFeatureCount()));
        v.add(dbl(m.getRangeForCount()));
        v.add(dbl(m.getIoStatementCount()));
        v.add(bd(m.getFunctionLengthStdDev()));

        double[] arr = new double[v.size()];
        for (int i = 0; i < v.size(); i++) arr[i] = v.get(i);
        return arr;
    }

    /**
     * Vector 93 chieu: 78 feature goc + 15 feature AST.
     *
     * <p>AST co the null (snippet chua parse duoc / goi cu) - khi do 15 chieu AST
     * nhan 0. Model cu (chi 78 ten) van chay dung vi
     * {@link #toModelVector(double[], String[])} chon theo TEN.</p>
     */
    public static double[] toFullVector(CodeFeatureMetrics m, FeatureEngineeringService fe,
                                        double[] astFeatures) {
        double[] base = toVector(m, fe);
        double[] full = new double[FULL_FEATURE_NAMES.length];
        System.arraycopy(base, 0, full, 0, Math.min(base.length, full.length));
        if (astFeatures != null) {
            int offset = FEATURE_NAMES.length;
            int n = Math.min(astFeatures.length, AST_FEATURE_NAMES.length);
            for (int i = 0; i < n; i++) {
                double v = astFeatures[i];
                full[offset + i] = (Double.isNaN(v) || Double.isInfinite(v)) ? 0.0 : v;
            }
        }
        return full;
    }

    /**
     * Chon cac chieu tu vector day du theo danh sach ten feature cua model.
     *
     * <p>Day la cau noi giua vector 78 chieu hien tai va model cu chi dung 20
     * feature: tim theo TEN thay vi vi tri, nho do khong lam hong model da luu.</p>
     */
    public static double[] toModelVector(double[] fullVector, String[] modelFeatureNames) {
        if (modelFeatureNames == null || modelFeatureNames.length == 0
                || fullVector == null) {
            return fullVector == null ? new double[0] : fullVector;
        }
        double[] out = new double[modelFeatureNames.length];
        for (int i = 0; i < modelFeatureNames.length; i++) {
            int idx = indexOf(modelFeatureNames[i]);
            out[i] = (idx >= 0 && idx < fullVector.length) ? fullVector[idx] : 0.0;
        }
        return out;
    }

    /** Vector chi gom cac candidate feature (dung cho feature selection). */
    public static double[] toCandidateVector(double[] fullVector) {
        return toModelVector(fullVector, MODEL_CANDIDATE_NAMES);
    }

    /** Trich 15 dac trung AST tu cay AST (null neu AST khong hop le). */
    public static double[] extractAstFeatures(AstNode root, boolean isValidAst) {
        AstFeatures f = AstFeatureExtractor.extract(root, isValidAst);
        if (f == null) return null;
        return f.toArray();
    }

    private static double dbl(Integer x) { return x == null ? 0.0 : x.doubleValue(); }
    private static double bd(BigDecimal x) { return x == null ? 0.0 : x.doubleValue(); }

    private static String[] concat(String[] first, String[] second) {
        String[] out = new String[first.length + second.length];
        System.arraycopy(first, 0, out, 0, first.length);
        System.arraycopy(second, 0, out, first.length, second.length);
        return out;
    }
}
