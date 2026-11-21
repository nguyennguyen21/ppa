package makko.dev.application.service.snippet.analysis;

import static makko.dev.application.service.snippet.analysis.FeatureMetricsCalculationService.*;

import makko.dev.domain.entity.CodeAdvancedMetrics;
import makko.dev.domain.entity.CodeFeatureMetrics;
import makko.dev.domain.entity.CodeSnippet;
import makko.dev.domain.repository.CodeAdvancedMetricsRepository;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Tinh va luu advanced metrics (Halstead, MI, Cognitive Complexity, code smells).
 *
 * <p>Duoc tach tu SnippetMetricsService de tach trach nhiem tinh toan khoi phan
 * backfill / truy van du lieu. Cong thuc giu nguyen 100%.</p>
 */
@Service
public class AdvancedMetricsCalculationService {

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(AdvancedMetricsCalculationService.class);

    private final makko.dev.domain.repository.CodeAdvancedMetricsRepository advancedMetricsRepo;

    public AdvancedMetricsCalculationService(makko.dev.domain.repository.CodeAdvancedMetricsRepository advancedMetricsRepo) {
        this.advancedMetricsRepo = advancedMetricsRepo;
    }

    // static import shared patterns/helpers tu FeatureMetricsCalculationService

    private static final Pattern COMMENT_LINE_PATTERN = Pattern.compile("^\\s*(//|/\\*|\\*|#)", Pattern.MULTILINE);


    /** ToÃƒÂ¡n tÃ¡Â»Â­ Halstead (Ã†Â°u tiÃƒÂªn toÃƒÂ¡n tÃ¡Â»Â­ nhiÃ¡Â»Âu kÃƒÂ½ tÃ¡Â»Â± trÃ†Â°Ã¡Â»â€ºc). */
    private static final Pattern HALSTEAD_OPERATOR_PATTERN = Pattern.compile(
            "==|!=|<=|>=|&&|\\|\\||\\+\\+|--|\\+=|-=|\\*=|/=|%=|<<=|>>=|<<|>>|->|::|=>|\\?\\?"
                    + "|[+\\-*/%=<>!&|^~?:;,.(){}\\[\\]]");
    /** ToÃƒÂ¡n hÃ¡ÂºÂ¡ng Halstead: identifier hoÃ¡ÂºÂ·c sÃ¡Â»â€˜. */
    private static final Pattern HALSTEAD_OPERAND_PATTERN = Pattern.compile(
            "\\b[A-Za-z_]\\w*\\b|\\b\\d+(?:\\.\\d+)?\\b");
    /** CÃ¡ÂºÂ¥u trÃƒÂºc Ã„â€˜iÃ¡Â»Âu khiÃ¡Â»Æ’n dÃƒÂ¹ng cho cognitive complexity. */
    private static final Pattern COGNITIVE_CONTROL_PATTERN = Pattern.compile(
            "^(?:if|for|while|switch|catch|do)\\b");
    private static final Pattern COGNITIVE_ELSE_PATTERN = Pattern.compile("^(?:else|elif)\\b");
    /** SÃ¡Â»â€˜ "magic" (sÃ¡Â»â€˜ cÃƒÂ³ tÃ¡Â»Â« 2 chÃ¡Â»Â¯ sÃ¡Â»â€˜ trÃ¡Â»Å¸ lÃƒÂªn) dÃƒÂ¹ng cho code smell. */
    private static final Pattern MAGIC_NUMBER_PATTERN = Pattern.compile("\\b\\d{2,}\\b");

    private static final BigDecimal MAX_HALSTEAD_VALUE = new BigDecimal("99999999.99");
    private static final BigDecimal MAX_SMELL_FUNCTION_LENGTH = BigDecimal.valueOf(30);
    private static final BigDecimal MAX_SMELL_LINE_LENGTH = BigDecimal.valueOf(120);
    private static final BigDecimal MIN_SMELL_COMMENT_RATIO = new BigDecimal("0.05");
    private static final BigDecimal MAX_SMELL_DUPLICATION_RATIO = new BigDecimal("0.10");
    private static final BigDecimal MAX_SMELL_HALSTEAD_DIFFICULTY = BigDecimal.valueOf(20);

    public void calculateAndSaveAdvancedMetrics(CodeSnippet snippet, CodeFeatureMetrics featureMetrics) {
        if (snippet == null || snippet.getCodeId() == null) {
            log.warn("Cannot calculate advanced metrics: snippet or codeId is null");
            return;
        }

        String code = snippet.getNormalizedContent();
        String[] lines = (code == null || code.isEmpty())
                ? new String[0]
                : LINE_SEPARATOR.split(code);

        int linesOfCode = 0;
        int linesOfComment = 0;
        int linesOfBlank = 0;

        for (String line : lines) {
            if (line.isBlank()) {
                linesOfBlank++;
            } else if (COMMENT_LINE_PATTERN.matcher(line).find()) {
                linesOfComment++;
            } else {
                linesOfCode++;
            }
        }

        CodeAdvancedMetrics advanced = new CodeAdvancedMetrics();
        advanced.setCodeSnippet(snippet);
        advanced.setLinesOfCode(linesOfCode);
        advanced.setLinesOfComment(linesOfComment);
        advanced.setLinesOfBlank(linesOfBlank);

        int cyclomatic = featureMetrics != null && featureMetrics.getCyclomaticComplexityFeat() != null
                ? featureMetrics.getCyclomaticComplexityFeat()
                : 1;
        advanced.setCyclomaticComplexity(cyclomatic);

        HalsteadMetrics halstead = calculateHalsteadMetrics(code);
        advanced.setHalsteadVolume(halstead.volume());
        advanced.setHalsteadDifficulty(halstead.difficulty());
        advanced.setHalsteadEffort(halstead.effort());
        advanced.setMaintainabilityIndex(
                calculateMaintainabilityIndex(halstead.volume(), cyclomatic, linesOfCode));
        advanced.setCognitiveComplexity(calculateCognitiveComplexity(code));
        advanced.setDuplicationRatio(calculateDuplicationRatio(lines));
        advanced.setCodeSmellCount(countCodeSmells(
                code, featureMetrics, cyclomatic, linesOfCode, halstead, advanced.getDuplicationRatio()));
        advanced.setCreatedAt(LocalDateTime.now());

        persistAdvancedMetrics(snippet.getCodeId(), advanced);
    }

    /**
     * LÃ†Â°u advanced metrics, Ã†Â°u tiÃƒÂªn cÃ¡ÂºÂ­p nhÃ¡ÂºÂ­t bÃ¡ÂºÂ£n ghi mÃ¡Â»â€ºi nhÃ¡ÂºÂ¥t nÃ¡ÂºÂ¿u snippet Ã„â€˜ÃƒÂ£ tÃ¡Â»Â«ng Ã„â€˜Ã†Â°Ã¡Â»Â£c xÃ¡Â»Â­ lÃƒÂ½
     * Ã„â€˜Ã¡Â»Æ’ trÃƒÂ¡nh sinh thÃƒÂªm dÃƒÂ²ng trÃƒÂ¹ng lÃ¡ÂºÂ·p.
     */
    private void persistAdvancedMetrics(Integer snippetId, CodeAdvancedMetrics metrics) {
        try {
            advancedMetricsRepo.findLatestByCodeSnippetId(snippetId)
                    .ifPresent(existing -> metrics.setMetricId(existing.getMetricId()));
        } catch (Exception e) {
            log.warn("Could not look up existing advanced metrics for snippet {}: {}",
                    snippetId, e.getMessage());
            try {
                List<CodeAdvancedMetrics> existing = advancedMetricsRepo.findByCodeSnippetId(snippetId);
                if (!existing.isEmpty()) {
                    metrics.setMetricId(existing.get(existing.size() - 1).getMetricId());
                }
            } catch (Exception fallbackError) {
                log.warn("Fallback lookup of advanced metrics failed for snippet {}: {}",
                        snippetId, fallbackError.getMessage());
            }
        }

        CodeAdvancedMetrics saved = advancedMetricsRepo.save(metrics);
        log.info("Ã¢Å“â€¦ Saved advanced metrics for snippet ID: {} | metricId: {} | LOC: {} | CC: {} | MI: {} | smells: {} | duplication: {}",
                snippetId,
                saved != null ? saved.getMetricId() : null,
                metrics.getLinesOfCode(),
                metrics.getCyclomaticComplexity(),
                metrics.getMaintainabilityIndex(),
                metrics.getCodeSmellCount(),
                metrics.getDuplicationRatio());
    }

    /**
     * KÃ¡ÂºÂ¿t quÃ¡ÂºÂ£ trung gian cÃ¡Â»Â§a phÃƒÂ©p tÃƒÂ­nh Halstead.
     */
    private record HalsteadMetrics(BigDecimal volume, BigDecimal difficulty, BigDecimal effort) {
        private static final HalsteadMetrics EMPTY =
                new HalsteadMetrics(BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO);
    }

    /**
     * TÃƒÂ­nh cÃƒÂ¡c Ã„â€˜Ã¡ÂºÂ¡i lÃ†Â°Ã¡Â»Â£ng Halstead tÃ¡Â»Â« chuÃ¡Â»â€”i mÃƒÂ£ nguÃ¡Â»â€œn:
     * Volume = N * log2(n), Difficulty = (n1 / 2) * (N2 / n2), Effort = Difficulty * Volume.
     */
    private HalsteadMetrics calculateHalsteadMetrics(String code) {
        if (code == null || code.isBlank()) {
            return HalsteadMetrics.EMPTY;
        }

        String sanitized = STRING_OR_COMMENT_PATTERN.matcher(code).replaceAll(" ");

        Map<String, Integer> operatorCounts = new HashMap<>();
        Matcher operatorMatcher = HALSTEAD_OPERATOR_PATTERN.matcher(sanitized);
        while (operatorMatcher.find()) {
            operatorCounts.merge(operatorMatcher.group(), 1, Integer::sum);
        }

        Map<String, Integer> operandCounts = new HashMap<>();
        Matcher operandMatcher = HALSTEAD_OPERAND_PATTERN.matcher(sanitized);
        while (operandMatcher.find()) {
            String operand = operandMatcher.group();
            if (operand.matches("[A-Za-z_]\\w*") && isKeyword(operand, null)) {
                continue;
            }
            operandCounts.merge(operand, 1, Integer::sum);
        }

        int distinctOperators = operatorCounts.size();
        int distinctOperands = operandCounts.size();
        int totalOperators = operatorCounts.values().stream().mapToInt(Integer::intValue).sum();
        int totalOperands = operandCounts.values().stream().mapToInt(Integer::intValue).sum();

        int vocabulary = distinctOperators + distinctOperands;
        int length = totalOperators + totalOperands;

        if (vocabulary <= 0 || length <= 0) {
            return HalsteadMetrics.EMPTY;
        }

        double volume = length * (Math.log(vocabulary) / Math.log(2));
        double difficulty = distinctOperands == 0
                ? 0.0
                : ((double) distinctOperators / 2.0) * ((double) totalOperands / distinctOperands);
        double effort = difficulty * volume;

        return new HalsteadMetrics(
                scaleHalstead(volume),
                scaleHalstead(difficulty),
                scaleHalstead(effort));
    }

    /**
     * LÃƒÂ m trÃƒÂ²n giÃƒÂ¡ trÃ¡Â»â€¹ Halstead vÃ¡Â»Â 2 chÃ¡Â»Â¯ sÃ¡Â»â€˜ thÃ¡ÂºÂ­p phÃƒÂ¢n vÃƒÂ  giÃ¡Â»â€ºi hÃ¡ÂºÂ¡n theo Ã„â€˜Ã¡Â»â„¢ chÃƒÂ­nh xÃƒÂ¡c cÃ¡Â»Â§a cÃ¡Â»â„¢t DB.
     */
    private BigDecimal scaleHalstead(double value) {
        if (!Double.isFinite(value) || value < 0) {
            return BigDecimal.ZERO;
        }

        BigDecimal scaled = BigDecimal.valueOf(value).setScale(2, RoundingMode.HALF_UP);
        return scaled.compareTo(MAX_HALSTEAD_VALUE) > 0 ? MAX_HALSTEAD_VALUE : scaled;
    }

    /**
     * Maintainability Index chuÃ¡ÂºÂ©n hÃƒÂ³a vÃ¡Â»Â thang 0..100.
     */
    private BigDecimal calculateMaintainabilityIndex(BigDecimal volume, int cyclomatic, int linesOfCode) {
        double halsteadVolume = volume == null ? 0.0 : volume.doubleValue();
        double loc = Math.max(1, linesOfCode);

        double rawIndex = 171.0
                - 5.2 * Math.log(Math.max(1.0, halsteadVolume))
                - 0.23 * cyclomatic
                - 16.2 * Math.log(loc);
        double normalized = (rawIndex * 100.0) / 171.0;

        if (!Double.isFinite(normalized)) {
            return BigDecimal.ZERO;
        }

        normalized = Math.max(0.0, Math.min(100.0, normalized));
        return BigDecimal.valueOf(normalized).setScale(2, RoundingMode.HALF_UP);
    }

    /**
     * Ã†Â¯Ã¡Â»â€ºc lÃ†Â°Ã¡Â»Â£ng cognitive complexity: cÃ¡Â»â„¢ng 1 + Ã„â€˜Ã¡Â»â„¢ lÃ¡Â»â€œng cho mÃ¡Â»â€”i cÃ¡ÂºÂ¥u trÃƒÂºc Ã„â€˜iÃ¡Â»Âu khiÃ¡Â»Æ’n,
     * cÃ¡Â»â„¢ng 1 cho mÃ¡Â»â€”i {@code else/elif} vÃƒÂ  toÃƒÂ¡n tÃ¡Â»Â­ ba ngÃƒÂ´i.
     */
    private int calculateCognitiveComplexity(String code) {
        if (code == null || code.isBlank()) {
            return 0;
        }

        String sanitized = STRING_OR_COMMENT_PATTERN.matcher(code).replaceAll(" ");
        String[] lines = LINE_SEPARATOR.split(sanitized);

        int complexity = 0;
        int depth = 0;

        for (String rawLine : lines) {
            String line = rawLine.trim();

            while (line.startsWith("}")) {
                depth = Math.max(0, depth - 1);
                line = line.substring(1).trim();
            }

            if (COGNITIVE_CONTROL_PATTERN.matcher(line).find()) {
                complexity += 1 + depth;
            } else if (COGNITIVE_ELSE_PATTERN.matcher(line).find()) {
                complexity += 1;
            }

            complexity += countOccurrences(line, "?");

            depth += countOccurrences(line, "{");
            depth -= countOccurrences(line, "}");
            depth = Math.max(0, depth);
        }

        return complexity;
    }

    /**
     * TÃ¡Â»â€° lÃ¡Â»â€¡ dÃƒÂ²ng trÃƒÂ¹ng lÃ¡ÂºÂ·p trÃƒÂªn tÃ¡Â»â€¢ng sÃ¡Â»â€˜ dÃƒÂ²ng cÃƒÂ³ nghÃ„Â©a (bÃ¡Â»Â dÃƒÂ²ng trÃ¡Â»â€˜ng/comment/dÃƒÂ²ng quÃƒÂ¡ ngÃ¡ÂºÂ¯n).
     * GiÃƒÂ¡ trÃ¡Â»â€¹ nÃ¡ÂºÂ±m trong khoÃ¡ÂºÂ£ng 0..1.
     */
    private BigDecimal calculateDuplicationRatio(String[] lines) {
        if (lines == null || lines.length == 0) {
            return BigDecimal.ZERO;
        }

        Map<String, Integer> occurrences = new HashMap<>();
        int meaningfulLines = 0;

        for (String line : lines) {
            String normalized = line.trim().replaceAll("\\s+", " ");
            if (normalized.length() < 4 || COMMENT_LINE_PATTERN.matcher(normalized).find()) {
                continue;
            }

            meaningfulLines++;
            occurrences.merge(normalized, 1, Integer::sum);
        }

        if (meaningfulLines == 0) {
            return BigDecimal.ZERO;
        }

        int duplicatedLines = 0;
        for (Integer count : occurrences.values()) {
            if (count > 1) {
                duplicatedLines += count - 1;
            }
        }

        return calculateRatio(duplicatedLines, meaningfulLines);
    }

    /**
     * Ã„ÂÃ¡ÂºÂ¿m heuristic cÃƒÂ¡c code smell phÃ¡Â»â€¢ biÃ¡ÂºÂ¿n: hÃƒÂ m quÃƒÂ¡ dÃƒÂ i, lÃ¡Â»â€œng quÃƒÂ¡ sÃƒÂ¢u, quÃƒÂ¡ nhiÃ¡Â»Âu tham sÃ¡Â»â€˜,
     * thiÃ¡ÂºÂ¿u comment, dÃƒÂ²ng quÃƒÂ¡ dÃƒÂ i, Ã„â€˜Ã¡Â»â„¢ phÃ¡Â»Â©c tÃ¡ÂºÂ¡p cao, Halstead difficulty cao,
     * trÃƒÂ¹ng lÃ¡ÂºÂ·p nhiÃ¡Â»Âu vÃƒÂ  cÃƒÂ³ magic number.
     */
    private int countCodeSmells(String code,
                                CodeFeatureMetrics featureMetrics,
                                int cyclomatic,
                                int linesOfCode,
                                HalsteadMetrics halstead,
                                BigDecimal duplicationRatio) {
        int smells = 0;

        if (featureMetrics != null) {
            int functionCount = safeInt(featureMetrics.getFunctionCountFeat());
            int maxNesting = safeInt(featureMetrics.getNestingDepthMax());
            int parameterCount = safeInt(featureMetrics.getParameterCount());
            BigDecimal functionLengthAvg = featureMetrics.getFunctionLengthAvg();
            BigDecimal commentRatio = featureMetrics.getCommentRatio();
            BigDecimal averageLineLength = featureMetrics.getAverageLineLength();

            if (functionLengthAvg != null
                    && functionLengthAvg.compareTo(MAX_SMELL_FUNCTION_LENGTH) > 0) {
                smells++;
            }
            if (maxNesting > 4) {
                smells++;
            }
            if (functionCount > 0
                    && (parameterCount / (double) functionCount) > 5.0) {
                smells++;
            }
            if (commentRatio != null
                    && linesOfCode > 20
                    && commentRatio.compareTo(MIN_SMELL_COMMENT_RATIO) < 0) {
                smells++;
            }
            if (averageLineLength != null
                    && averageLineLength.compareTo(MAX_SMELL_LINE_LENGTH) > 0) {
                smells++;
            }
        }

        if (cyclomatic > 10) {
            smells++;
        }
        if (halstead != null
                && halstead.difficulty().compareTo(MAX_SMELL_HALSTEAD_DIFFICULTY) > 0) {
            smells++;
        }
        if (duplicationRatio != null
                && duplicationRatio.compareTo(MAX_SMELL_DUPLICATION_RATIO) > 0) {
            smells++;
        }
        if (hasMagicNumber(code)) {
            smells++;
        }

        return smells;
    }

    /**
     * KiÃ¡Â»Æ’m tra mÃƒÂ£ nguÃ¡Â»â€œn cÃƒÂ³ chÃ¡Â»Â©a "magic number" (sÃ¡Â»â€˜ >= 10 vÃƒÂ  khÃƒÂ´ng thuÃ¡Â»â„¢c comment/string) hay khÃƒÂ´ng.
     */
    private boolean hasMagicNumber(String code) {
        if (code == null || code.isBlank()) {
            return false;
        }

        String sanitized = STRING_OR_COMMENT_PATTERN.matcher(code).replaceAll(" ");
        return MAGIC_NUMBER_PATTERN.matcher(sanitized).find();
    }
}