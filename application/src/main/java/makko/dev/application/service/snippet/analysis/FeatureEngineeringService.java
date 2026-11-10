package makko.dev.application.service.snippet.analysis;

import makko.dev.domain.entity.CodeFeatureMetrics;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Feature Engineering Service (ON-THE-FLY).
 *
 * - Chi tinh derived features khi duoc goi (derive()).
 * - KHONG persist xuong DB, KHONG can ALTER TABLE / thay doi entity.
 * - Base metrics null duoc xu ly an toan.
 */
@Service
public class FeatureEngineeringService {

    private static final BigDecimal ZERO = BigDecimal.ZERO;
    private static final BigDecimal ONE = BigDecimal.ONE;
    private static final BigDecimal HALF = new BigDecimal("0.5");
    private static final BigDecimal TEN = new BigDecimal("10");
    private static final BigDecimal EPS_ONE = BigDecimal.ONE;

    // ===================== RESULT RECORD =====================
    public record DerivedFeatures(
            BigDecimal commentDensity,
            BigDecimal commentPerFunction,
            BigDecimal commentPerStatement,
            BigDecimal commentNamingSynergy,
            BigDecimal commentComplexityRatio,
            BigDecimal complexityDensity,
            BigDecimal identifierDensity,
            BigDecimal functionDensity,
            BigDecimal controlDensity,
            BigDecimal variableDensity,
            BigDecimal variablePerFunction,
            BigDecimal paramPerFunction,
            BigDecimal complexityPerFunction,
            BigDecimal controlPerFunction,
            BigDecimal returnPerFunction,
            BigDecimal loopVsConditional,
            BigDecimal controlRatio,
            BigDecimal namingLengthDiff,
            BigDecimal namingLengthRatio,
            int perfectNaming,
            int perfectVarNaming,
            int shortVarNames,
            int shortFuncNames,
            int noBlankLines,
            int highComplexity,
            int deepNesting,
            int hasAnyComment,
            BigDecimal namingQualityScore,
            BigDecimal aiStyleScore
    ) {}

    // ===================== ON-THE-FLY =====================
    public DerivedFeatures derive(CodeFeatureMetrics m) {
        if (m == null) {
            return empty();
        }

        // ---- sanitize base (null-safe) ----
        int commentCount = nz(m.getCommentCountFeat());
        int lineCount = nz(m.getLineCount());
        int functionCount = nz(m.getFunctionCountFeat());
        int statementCount = nz(m.getStatementCount());
        int variableCount = nz(m.getVariableCountFeat());
        int parameterCount = nz(m.getParameterCount());
        int cyclomatic = nz(m.getCyclomaticComplexityFeat());
        int controlStructureCount = nz(m.getControlStructureCount());
        int loopCount = nz(m.getLoopCountFeat());
        int conditionalCount = nz(m.getConditionalCount());
        int returnCount = nz(m.getReturnStatementCount());
        int uniqueIdCount = nz(m.getUniqueIdentifierCount());
        int maxNesting = nz(m.getNestingDepthMax());

        BigDecimal commentRatio = nzBd(m.getCommentRatio());
        BigDecimal functionNaming = nzConsistency(m.getFunctionNamingConsistency());
        BigDecimal variableNaming = nzConsistency(m.getVariableNamingConsistency());
        BigDecimal blankLineRatio = nzBd(m.getBlankLineRatio());
        BigDecimal whitespaceRatio = nzBd(m.getWhitespaceRatio());
        BigDecimal varNameLen = nzBd(m.getVariableNameLengthAvg());
        BigDecimal funcNameLen = nzBd(m.getFunctionNameLengthAvg());

        // ---- TANG 1: Comment Features ----
        BigDecimal commentDensity = div(commentCount, lineCount + 1);
        BigDecimal commentPerFunction = div(commentCount, functionCount + 1);
        BigDecimal commentPerStatement = div(commentCount, statementCount + 1);
        BigDecimal commentNamingSynergy = commentRatio.multiply(functionNaming)
                .setScale(4, RoundingMode.HALF_UP);
        BigDecimal commentComplexityRatio = div(commentCount, cyclomatic + 1);

        // ---- TANG 2: Density Features ----
        BigDecimal complexityDensity = div(cyclomatic, lineCount + 1);
        BigDecimal identifierDensity = div(uniqueIdCount, lineCount + 1);
        BigDecimal functionDensity = div(functionCount, lineCount + 1);
        BigDecimal controlDensity = div(controlStructureCount, lineCount + 1);
        BigDecimal variableDensity = div(variableCount, lineCount + 1);

        // ---- TANG 3: Per-Function Features ----
        BigDecimal variablePerFunction = div(variableCount, functionCount + 1);
        BigDecimal paramPerFunction = div(parameterCount, functionCount + 1);
        BigDecimal complexityPerFunction = div(cyclomatic, functionCount + 1);
        BigDecimal controlPerFunction = div(controlStructureCount, functionCount + 1);
        BigDecimal returnPerFunction = div(returnCount, functionCount + 1);

        // ---- TANG 4: Ratio Features ----
        BigDecimal loopVsConditional = div(loopCount, conditionalCount + 1);
        BigDecimal controlRatio = div(controlStructureCount, statementCount + 1);
        BigDecimal namingLengthDiff = funcNameLen.subtract(varNameLen)
                .setScale(4, RoundingMode.HALF_UP);
        BigDecimal namingLengthRatio = divBd(funcNameLen, varNameLen.add(EPS_ONE));

        // ---- TANG 5: Binary Signals ----
        int perfectNaming = functionNaming.compareTo(ONE) == 0 ? 1 : 0;
        int perfectVarNaming = variableNaming.compareTo(ONE) == 0 ? 1 : 0;
        int shortVarNames = varNameLen.compareTo(new BigDecimal("3")) < 0 ? 1 : 0;
        int shortFuncNames = funcNameLen.compareTo(new BigDecimal("5")) < 0 ? 1 : 0;
        int noBlankLines = blankLineRatio.compareTo(ZERO) == 0 ? 1 : 0;
        int highComplexity = cyclomatic > 10 ? 1 : 0;
        int deepNesting = maxNesting > 3 ? 1 : 0;
        int hasAnyComment = commentCount > 0 ? 1 : 0;

        // ---- TANG 6: Composite Scores ----
        BigDecimal namingQualityScore = functionNaming.multiply(new BigDecimal("0.4"))
                .add(variableNaming.multiply(new BigDecimal("0.3")))
                .add(clip(varNameLen.divide(TEN, 4, RoundingMode.HALF_UP), ZERO, ONE)
                        .multiply(new BigDecimal("0.2")))
                .add(clip(funcNameLen.divide(TEN, 4, RoundingMode.HALF_UP), ZERO, ONE)
                        .multiply(new BigDecimal("0.1")))
                .setScale(4, RoundingMode.HALF_UP);

        BigDecimal aiStyleScore = namingQualityScore.multiply(new BigDecimal("0.5"))
                .add(clip(commentDensity, ZERO, ONE).multiply(new BigDecimal("0.2")))
                .add(clip(whitespaceRatio, ZERO, ONE).multiply(new BigDecimal("0.2")))
                .add(BigDecimal.valueOf(1 - shortVarNames).multiply(new BigDecimal("0.1")))
                .setScale(4, RoundingMode.HALF_UP);

        return new DerivedFeatures(
                commentDensity, commentPerFunction, commentPerStatement, commentNamingSynergy, commentComplexityRatio,
                complexityDensity, identifierDensity, functionDensity, controlDensity, variableDensity,
                variablePerFunction, paramPerFunction, complexityPerFunction, controlPerFunction, returnPerFunction,
                loopVsConditional, controlRatio, namingLengthDiff, namingLengthRatio,
                perfectNaming, perfectVarNaming, shortVarNames, shortFuncNames, noBlankLines, highComplexity, deepNesting, hasAnyComment,
                namingQualityScore, aiStyleScore
        );
    }

    // ===================== HELPERS =====================
    private DerivedFeatures empty() {
        BigDecimal z = ZERO;
        return new DerivedFeatures(
                z, z, z, z, z, z, z, z, z, z, z, z, z, z, z, z, z, z, z,
                0, 0, 0, 0, 0, 0, 0, 0, z, z
        );
    }

    private static int nz(Integer v) {
        return v == null ? 0 : v;
    }

    private static BigDecimal nzBd(BigDecimal v) {
        return v == null ? ZERO : v;
    }

    private static BigDecimal nzConsistency(BigDecimal v) {
        return v == null ? HALF : v;
    }

    private static BigDecimal div(int numerator, int denominator) {
        if (denominator == 0) return ZERO;
        return BigDecimal.valueOf(numerator)
                .divide(BigDecimal.valueOf(denominator), 4, RoundingMode.HALF_UP);
    }

    private static BigDecimal divBd(BigDecimal numerator, BigDecimal denominator) {
        if (denominator == null || denominator.compareTo(ZERO) == 0) return ZERO;
        if (numerator == null) return ZERO;
        return numerator.divide(denominator, 4, RoundingMode.HALF_UP);
    }

    private static BigDecimal clip(BigDecimal v, BigDecimal lo, BigDecimal hi) {
        if (v == null) return lo;
        if (v.compareTo(lo) < 0) return lo;
        if (v.compareTo(hi) > 0) return hi;
        return v;
    }
}
