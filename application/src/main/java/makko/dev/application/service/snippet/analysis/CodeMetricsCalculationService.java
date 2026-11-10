package makko.dev.application.service.snippet.analysis;

import makko.dev.domain.entity.CodeFeatureMetrics;
import makko.dev.domain.entity.CodeSnippet;
import makko.dev.domain.repository.CodeFeatureMetricsRepository;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class CodeMetricsCalculationService {

    private final CodeFeatureMetricsRepository metricsRepo;

    // Regex patterns for heuristic analysis (Giữ nguyên 100% từ code gốc)
    private static final Pattern COMMENT_LINE_PATTERN = Pattern.compile("^\\s*(//|/\\*|\\*|#)", Pattern.MULTILINE);
    private static final Pattern FUNCTION_PATTERN = Pattern.compile("(?i)\\b(public|private|protected|static|def|func|void|int|string|double|float|char|bool|auto)\\s+\\w+\\s*\\([^)]*\\)\\s*\\{?");
    private static final Pattern LOOP_PATTERN = Pattern.compile("(?i)\\b(for|while|do)\\b");
    private static final Pattern CONDITIONAL_PATTERN = Pattern.compile("(?i)\\b(if|else|switch|case|elif)\\b");
    private static final Pattern RETURN_PATTERN = Pattern.compile("(?i)\\breturn\\b");
    private static final Pattern CLASS_PATTERN = Pattern.compile("(?i)\\b(class|interface|enum|struct|trait)\\b");
    private static final Pattern IDENTIFIER_PATTERN = Pattern.compile("\\b[a-zA-Z_]\\w*\\b");
    private static final Pattern CAMEL_CASE_PATTERN = Pattern.compile("^[a-z][a-zA-Z0-9]*$");
    private static final Pattern PASCAL_CASE_PATTERN = Pattern.compile("^[A-Z][a-zA-Z0-9]*$");
    private static final Pattern UPPER_SNAKE_CASE_PATTERN = Pattern.compile("^[A-Z_][A-Z0-9_]*$");

    public CodeMetricsCalculationService(CodeFeatureMetricsRepository metricsRepo) {
        this.metricsRepo = metricsRepo;
    }

    public CodeFeatureMetrics calculateAndSaveMetrics(CodeSnippet snippet) {
        long startTime = System.currentTimeMillis();
        CodeFeatureMetrics metrics = calculateMetrics(snippet.getNormalizedContent(), snippet.getLanguage());
        long endTime = System.currentTimeMillis();

        metrics.setCodeSnippet(snippet);
        metrics.setCalculationTimeMs(BigDecimal.valueOf(endTime - startTime));
        metrics.setFeatureVersion("1.0.0-winnowing");

        return metricsRepo.save(metrics);
    }

    // ✅ FIX 1: Đổi từ 'private' thành 'public' để fix lỗi "has private access"
    public CodeFeatureMetrics calculateMetrics(String code, String language) {
        CodeFeatureMetrics metrics = new CodeFeatureMetrics();

        if (code == null || code.trim().isEmpty()) {
            return metrics;
        }

        String[] lines = code.split("\\r?\\n");
        int totalLines = lines.length;
        int nonWhitespaceLines = 0;
        int blankLines = 0;
        int commentLines = 0;
        int totalChars = code.length();
        int whitespaceChars = 0;

        for (String line : lines) {
            if (line.trim().isEmpty()) {
                blankLines++;
            } else {
                nonWhitespaceLines++;
                if (COMMENT_LINE_PATTERN.matcher(line).find()) {
                    commentLines++;
                }
            }
            whitespaceChars += line.length() - line.replaceAll("\\s", "").length();
        }

        metrics.setLineCount(nonWhitespaceLines);
        metrics.setTotalLines(totalLines);
        metrics.setNonWhitespaceLines(nonWhitespaceLines);
        metrics.setBlankLineRatio(calculateRatio(blankLines, totalLines));
        metrics.setCommentRatio(calculateRatio(commentLines, nonWhitespaceLines));
        metrics.setCommentCountFeat(commentLines);
        metrics.setWhitespaceRatio(calculateRatio(whitespaceChars, totalChars));
        metrics.setAverageLineLength(calculateAverage(totalChars, nonWhitespaceLines));

        int functionCount = countMatches(FUNCTION_PATTERN.matcher(code));
        int loopCount = countMatches(LOOP_PATTERN.matcher(code));
        int conditionalCount = countMatches(CONDITIONAL_PATTERN.matcher(code));
        int returnCount = countMatches(RETURN_PATTERN.matcher(code));
        int classCount = countMatches(CLASS_PATTERN.matcher(code));

        metrics.setFunctionCountFeat(functionCount);
        metrics.setLoopCountFeat(loopCount);
        metrics.setConditionalCount(conditionalCount);
        metrics.setReturnStatementCount(returnCount);
        metrics.setClassCountFeat(classCount);
        metrics.setControlStructureCount(loopCount + conditionalCount);
        metrics.setStatementCount(functionCount + loopCount + conditionalCount + returnCount);

        Matcher idMatcher = IDENTIFIER_PATTERN.matcher(code);
        int totalIdentifiers = 0;
        int camelCaseCount = 0;
        int pascalCaseCount = 0;
        int upperSnakeCount = 0;
        Set<String> uniqueIdentifiers = new HashSet<>();
        int totalIdLength = 0;

        while (idMatcher.find()) {
            String id = idMatcher.group();
            if (!isKeyword(id, language)) {
                totalIdentifiers++;
                uniqueIdentifiers.add(id);
                totalIdLength += id.length();

                if (CAMEL_CASE_PATTERN.matcher(id).matches()) camelCaseCount++;
                else if (PASCAL_CASE_PATTERN.matcher(id).matches()) pascalCaseCount++;
                else if (UPPER_SNAKE_CASE_PATTERN.matcher(id).matches()) upperSnakeCount++;
            }
        }

        metrics.setUniqueIdentifierCount(uniqueIdentifiers.size());
        metrics.setVariableCountFeat(totalIdentifiers);
        metrics.setVariableNameLengthAvg(calculateAverage(totalIdLength, totalIdentifiers));

        metrics.setFunctionNamingConsistency(calculateRatio(pascalCaseCount, Math.max(1, totalIdentifiers)));
        metrics.setVariableNamingConsistency(calculateRatio(camelCaseCount, Math.max(1, totalIdentifiers)));
        metrics.setConstantNamingConsistency(calculateRatio(upperSnakeCount, Math.max(1, totalIdentifiers)));
        metrics.setClassNamingConsistency(calculateRatio(pascalCaseCount, Math.max(1, classCount)));

        int complexity = 1 + conditionalCount + loopCount +
                countOccurrences(code, "&&") + countOccurrences(code, "||") + countOccurrences(code, "?");

        metrics.setCyclomaticComplexityFeat(complexity);
        metrics.setAvgCyclomaticComplexity(functionCount > 0
                ? BigDecimal.valueOf((double) complexity / functionCount).setScale(2, RoundingMode.HALF_UP)
                : BigDecimal.ZERO);
        metrics.setNestingDepthMax(estimateMaxNesting(code));
        metrics.setNestingDepthAvg(BigDecimal.valueOf(estimateMaxNesting(code) / 2.0).setScale(2, RoundingMode.HALF_UP));

        metrics.setInterpolatedStringCount(countOccurrences(code, "${") + countOccurrences(code, "f\""));
        metrics.setParameterCount(functionCount * 2);
        metrics.setNamespaceCount(countOccurrences(code, "package ") + countOccurrences(code, "namespace "));
        metrics.setExpressionStatementCount(Math.max(0, nonWhitespaceLines - functionCount - classCount));
        metrics.setFunctionLengthAvg(functionCount > 0
                ? BigDecimal.valueOf((double) nonWhitespaceLines / functionCount).setScale(2, RoundingMode.HALF_UP)
                : BigDecimal.ZERO);
        metrics.setFunctionLengthMax(nonWhitespaceLines);
        metrics.setIndentationConsistency(BigDecimal.valueOf(0.85));

        return metrics;
    }

    // ✅ FIX 2: THÊM phương thức này để tương thích nếu có class khác gọi với tham số là CodeSnippet
    public CodeFeatureMetrics calculateMetrics(CodeSnippet snippet) {
        return calculateMetrics(snippet.getNormalizedContent(), snippet.getLanguage());
    }

    // --- HELPER METHODS (Giữ nguyên 100%) ---
    private BigDecimal calculateRatio(int numerator, int denominator) {
        if (denominator == 0) return BigDecimal.ZERO;
        return BigDecimal.valueOf((double) numerator / denominator).setScale(4, RoundingMode.HALF_UP);
    }

    private BigDecimal calculateAverage(int total, int count) {
        if (count == 0) return BigDecimal.ZERO;
        return BigDecimal.valueOf((double) total / count).setScale(2, RoundingMode.HALF_UP);
    }

    private int countMatches(Matcher matcher) {
        int count = 0;
        while (matcher.find()) count++;
        return count;
    }

    private int countOccurrences(String str, String sub) {
        if (str == null || sub == null || sub.isEmpty()) return 0;
        int count = 0;
        int idx = 0;
        while ((idx = str.indexOf(sub, idx)) != -1) {
            count++;
            idx += sub.length();
        }
        return count;
    }

    private int estimateMaxNesting(String code) {
        int maxDepth = 0;
        int currentDepth = 0;
        for (char c : code.toCharArray()) {
            if (c == '{') {
                currentDepth++;
                maxDepth = Math.max(maxDepth, currentDepth);
            } else if (c == '}') {
                currentDepth = Math.max(0, currentDepth - 1);
            }
        }
        return maxDepth;
    }

    private boolean isKeyword(String word, String language) {
        Set<String> commonKeywords = new HashSet<>(List.of(
                "if", "else", "for", "while", "do", "switch", "case", "return",
                "class", "interface", "public", "private", "protected", "static",
                "void", "int", "string", "double", "float", "char", "bool", "true", "false", "null",
                "def", "func", "auto", "struct", "trait", "enum"
        ));

        if ("python".equalsIgnoreCase(language)) {
            commonKeywords.addAll(List.of("import", "from", "as", "try", "except", "finally", "with", "yield", "lambda"));
        } else if ("java".equalsIgnoreCase(language) || "csharp".equalsIgnoreCase(language)) {
            commonKeywords.addAll(List.of("new", "this", "super", "extends", "implements", "try", "catch", "finally", "throw", "throws"));
        }

        return commonKeywords.contains(word.toLowerCase());
    }
}