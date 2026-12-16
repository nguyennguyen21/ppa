package makko.dev.application.service.snippet.analysis;

import makko.dev.domain.entity.CodeFeatureMetrics;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Tinh feature metrics (lexical / stylometric / structure) tu ma nguon.
 *
 * <p>Duoc tach tu SnippetMetricsService de tach trach nhiem tinh toan khoi phan
 * backfill / truy van du lieu. Cong thuc va thu tu tinh giu nguyen 100%.</p>
 */
@Service
public class FeatureMetricsCalculationService {

    static final Pattern LINE_SEPARATOR = Pattern.compile("\\r?\\n");

    static final Pattern FUNCTION_PATTERN = Pattern.compile(
            "(?i)\\b(public|private|protected|static|def|func|void|int|string|double|float|char|bool|auto)\\s+\\w+\\s*\\([^)]*\\)\\s*\\{?");
    static final Pattern LOOP_PATTERN = Pattern.compile("(?i)\\b(for|while|do)\\b");
    static final Pattern CONDITIONAL_PATTERN = Pattern.compile("(?i)\\b(if|else|switch|case|elif)\\b");
    static final Pattern RETURN_PATTERN = Pattern.compile("(?i)\\breturn\\b");
    static final Pattern CLASS_PATTERN = Pattern.compile("(?i)\\b(class|interface|enum|struct|trait)\\b");
    static final Pattern CLASS_NAME_PATTERN = Pattern.compile(
            "(?i)\\b(?:class|interface|enum|struct|trait)\\s+([A-Za-z_]\\w*)");
    static final Pattern IDENTIFIER_PATTERN = Pattern.compile("\\b[a-zA-Z_]\\w*\\b");
    static final Pattern CAMEL_CASE_PATTERN = Pattern.compile("^[a-z][a-zA-Z0-9]*$");
    static final Pattern PASCAL_CASE_PATTERN = Pattern.compile("^[A-Z][a-zA-Z0-9]*$");
    static final Pattern UPPER_SNAKE_CASE_PATTERN = Pattern.compile("^[A-Z_][A-Z0-9_]*$");

    // --- Pattern bo sung cho P2 lexical / stylometric features ---
    /** Token: identifier, so, toan tu, dau cau. */
    static final Pattern TOKEN_PATTERN = Pattern.compile(
            "\\b[A-Za-z_]\\w*\\b|\\b\\d+(?:\\.\\d+)?\\b"
                    + "|==|!=|<=|>=|&&|\\|\\||\\+\\+|--|->|::|<<|>>"
                    + "|[+\\-*/%=<>!&|^~?:;,.(){}\\[\\]]");
    /** Khai bao bien: type + ten (khong tinh function signature). */
    static final Pattern VARIABLE_DECLARATION_PATTERN = Pattern.compile(
            "\\b(?:int|long|short|byte|char|float|double|boolean|bool|String|string|auto|var|let|"
                    + "unsigned|signed|size_t|std::\\w+|[A-Z][A-Za-z0-9_]*)\\s+"
                    + "(?:[*&]\\s*)?([a-zA-Z_]\\w*)\\s*(?=[=;,)\\[{])");
    /**
     * Khai bao bien kieu C/C++ ma pattern cu bo sot: template
     * ({@code vector<int> a}), kieu nhieu tu ({@code long long x},
     * {@code unsigned long long y}) va kieu nguoi dung co namespace.
     */
    static final Pattern CPP_VARIABLE_DECLARATION_PATTERN = Pattern.compile(
            "(?<![\\w>])(?:std::)?[A-Za-z_][\\w]*(?:::[A-Za-z_][\\w]*)*\\s*<[^;{}()]*>\\s*"
                    + "(?:[*&]\\s*)*([A-Za-z_]\\w*)\\s*(?=[=;,)\\[{])"
                    + "|\\b(?:unsigned|signed|long|short|const|volatile)\\s+"
                    + "(?:(?:unsigned|signed|long|short|int|char|double|float)\\s+)+"
                    + "([A-Za-z_]\\w*)\\s*(?=[=;,)\\[{])");
    /** Khai bao con tro/tham chieu kieu nguoi dung: {@code Node* p}, {@code Tree& t}. */
    static final Pattern CPP_POINTER_DECLARATION_PATTERN = Pattern.compile(
            "(?<![\\w>])[A-Za-z_][\\w]*(?:::[A-Za-z_][\\w]*)*\\s*[*&]+\\s*([A-Za-z_]\\w*)\\s*(?=[=;,)\\[{])");
    /** Khoi tao bang ngoac tron voi kieu template: {@code vector<int> a(n)}, {@code string s(n,'a')}. */
    static final Pattern CPP_TEMPLATE_INIT_PATTERN = Pattern.compile(
            "(?<![\\w>])(?:std::)?[A-Za-z_][\\w]*(?:::[A-Za-z_][\\w]*)*\\s*<[^;{}()]*>\\s*"
                    + "(?:[*&]\\s*)*([A-Za-z_]\\w*)\\s*\\(");
    /** Tu khoa kieu - khong bao gio la ten bien. */
    private static final Set<String> CPP_TYPE_WORDS = Set.of(
            "int", "long", "short", "char", "float", "double", "bool", "void", "auto",
            "unsigned", "signed", "const", "static", "volatile", "register", "constexpr",
            "size_t", "string", "struct", "class", "enum", "union", "typedef", "using",
            "return", "if", "else", "for", "while", "switch", "case", "do", "new", "delete");
    /** So nguyen/thuc: ho tro hex, so mu (1e9) va hau to (1LL, 2.5f). */
    static final Pattern NUMERIC_LITERAL_PATTERN_V2 = Pattern.compile(
            "(?<![\\w.])(?:0[xX][0-9a-fA-F]+|\\d+(?:\\.\\d+)?(?:[eE][+-]?\\d+)?)[uUlLfF]*\\b");
    /** Vong for range-based (C++11) hoac for-each (Java/Python). */
    static final Pattern RANGE_FOR_PATTERN = Pattern.compile(
            "\\bfor\\s*\\([^;:]*:[^;)]*\\)|\\bfor\\s+\\w+\\s+in\\s+[^:)]+:");
    /** Cau lenh I/O. */
    static final Pattern IO_STATEMENT_PATTERN = Pattern.compile(
            "\\b(?:cout|cin|cerr|clog|scanf|printf|getline|fgets|fputs|ifstream|ofstream|fstream|"
                    + "input|readline)\\b");
    /** Numeric literal (khong tinh phan cua identifier). */
    static final Pattern NUMERIC_LITERAL_PATTERN = Pattern.compile(
            "(?<![\\w.])\\d+(?:\\.\\d+)?");

    // --- Pattern phÃ¡Â»Â¥c vÃ¡Â»Â¥ advanced metrics ---
    /** BÃ¡Â»Â comment vÃƒÂ  literal Ã„â€˜Ã¡Â»Æ’ trÃƒÂ¡nh Ã„â€˜Ã¡ÂºÂ¿m sai toÃƒÂ¡n hÃ¡ÂºÂ¡ng/toÃƒÂ¡n tÃ¡Â»Â­ Halstead. */
    static final Pattern STRING_OR_COMMENT_PATTERN = Pattern.compile(
            "\"(?:\\\\.|[^\\\\\"])*\"|'(?:\\\\.|[^\\\\'])*'|//[^\\n]*|/\\*.*?\\*/",
            Pattern.DOTALL);

    // =====================================================================
    // TÃ¡ÂºÂ¬P TÃ¡Â»Âª KHÃƒâ€œA / STOP-WORD DÃƒâ„¢NG CHUNG
    // =====================================================================

    static final Set<String> COMMON_KEYWORDS = Set.of(
            "if", "else", "for", "while", "do", "switch", "case", "return",
            "class", "interface", "public", "private", "protected", "static",
            "void", "int", "string", "double", "float", "char", "bool", "true", "false", "null",
            "def", "func", "auto", "struct", "trait", "enum"
    );

    static final Set<String> PYTHON_KEYWORDS = Set.of(
            "import", "from", "as", "try", "except", "finally", "with", "yield", "lambda"
    );

    static final Set<String> JAVA_CSHARP_KEYWORDS = Set.of(
            "new", "this", "super", "extends", "implements", "try", "catch", "finally", "throw", "throws"
    );

    static final Set<String> CPP_KEYWORDS = Set.of(
            "std", "cout", "cin", "cerr", "clog", "endl", "vector", "string",
            "map", "set", "list", "queue", "stack", "deque", "array", "pair",
            "tuple", "namespace", "using", "include", "template", "typename",
            "nullptr", "new", "delete", "operator", "friend", "virtual",
            "override", "const", "constexpr", "auto", "decltype", "sizeof",
            "typeid", "try", "catch", "throw", "NULL", "iostream", "fstream",
            "algorithm", "utility", "memory", "cstdio", "cstdlib", "cmath",
            "class", "struct", "public", "private", "protected"
    );

    public CodeFeatureMetrics calculateMetrics(String code, String language) {
        CodeFeatureMetrics metrics = new CodeFeatureMetrics();

        if (code == null || code.isBlank()) {
            return createEmptyFeatureMetrics();
        }

        String normalized = code.replace("\r\n", "\n").replace("\r", "\n");
        String[] lines = normalized.split("\n", -1);
        // Khong tinh dong rong "ao" sinh ra boi ky tu xuong dong cuoi file.
        int totalLines = (lines.length > 1 && lines[lines.length - 1].isEmpty())
                ? lines.length - 1 : lines.length;
        int nonWhitespaceLines = 0;
        int blankLines = 0;
        int totalChars = normalized.length();
        int whitespaceChars = 0;

        boolean pythonLike = isPythonLike(language);
        boolean cLike = isCLike(language);
        List<Integer> indentations = new ArrayList<>();
        List<Integer> lineLengths = new ArrayList<>();
        int commentLines = 0;
        int inlineCommentLines = 0;
        int docCommentLines = 0;
        int commentWords = 0;
        boolean inBlockComment = false;

        for (String line : lines) {
            if (line.isBlank()) {
                blankLines++;
                whitespaceChars += countWhitespace(line);
                continue;
            }

            nonWhitespaceLines++;
            whitespaceChars += countWhitespace(line);
            String trimmed = line.trim();
            lineLengths.add(trimmed.length());
            indentations.add(countLeadingIndent(line));

            boolean docLine = trimmed.startsWith("/**") || trimmed.startsWith("///")
                    || (pythonLike && trimmed.startsWith("\"\"\""));
            boolean blockContinuation = inBlockComment && trimmed.startsWith("*");
            boolean lineComment = trimmed.startsWith("//")
                    || (pythonLike && trimmed.startsWith("#"));
            boolean blockOpen = trimmed.startsWith("/*");
            boolean hashComment = !pythonLike && trimmed.startsWith("#") && isHashComment(trimmed);

            if (lineComment || blockOpen || blockContinuation || hashComment) {
                commentLines++;
                if (docLine) {
                    docCommentLines++;
                }
                String text = extractCommentText(trimmed, pythonLike);
                if (!text.isBlank()) {
                    commentWords += countWords(text);
                }
            } else {
                int inlineIndex = indexOfInlineComment(line, pythonLike);
                if (inlineIndex >= 0) {
                    // Dong co comment cuoi dong cung la dong co comment: phai cong vao
                    // commentLines de commentRatio / hasAnyComment / commentDensity dung.
                    commentLines++;
                    inlineCommentLines++;
                    String text = line.substring(inlineIndex).trim();
                    if (!text.isBlank()) {
                        commentWords += countWords(text);
                    }
                }
            }

            if (blockOpen && !trimmed.contains("*/")) {
                inBlockComment = true;
            } else if (inBlockComment && trimmed.contains("*/")) {
                inBlockComment = false;
            }
        }

        // lineCount = tong so dong cua file (ke ca dong trong) theo dung ten goi.
        // Truoc day lineCount bi gan = nonWhitespaceLines nen trung lap va lam
        // cac density (chia cho lineCount) lech so voi y nghia "dong".
        metrics.setLineCount(totalLines);
        metrics.setTotalLines(totalLines);
        metrics.setNonWhitespaceLines(nonWhitespaceLines);
        metrics.setBlankLineRatio(calculateRatio(blankLines, totalLines));
        metrics.setCommentRatio(calculateRatio(commentLines, Math.max(1, nonWhitespaceLines)));
        metrics.setCommentCountFeat(commentLines);
        metrics.setWhitespaceRatio(calculateRatio(whitespaceChars, totalChars));
        metrics.setAverageLineLength(calculateAverage(totalChars, Math.max(1, nonWhitespaceLines)));

        // ===== Code da loai comment/string: dung cho phan tich cu phap =====
        String sanitized = STRING_OR_COMMENT_PATTERN.matcher(normalized).replaceAll(" ");

        List<CppFunction> cppFunctions = cLike ? scanCppFunctions(sanitized) : List.of();
        int functionCount = cLike ? cppFunctions.size() : countMatches(FUNCTION_PATTERN.matcher(sanitized));
        int loopCount = countMatches(LOOP_PATTERN.matcher(sanitized));
        int conditionalCount = countMatches(CONDITIONAL_PATTERN.matcher(sanitized));
        int returnCount = countMatches(RETURN_PATTERN.matcher(sanitized));
        int classCount = countMatches(CLASS_PATTERN.matcher(sanitized));

        List<String> functionNames = cLike
                ? cppFunctions.stream().map(CppFunction::name).toList()
                : extractFunctionNames(sanitized);
        List<String> classNames = extractClassNames(sanitized);
        List<String> variableNames = extractVariableNames(sanitized, language);

        int semicolonCount = countOccurrences(sanitized, ";");
        // So luong cau lenh: dem theo dau cham phay. Neu khong co cham phay (vd. Python)
        // thi fallback so dong khong rong de tranh 0.
        int statementCount = semicolonCount > 0 ? semicolonCount : nonWhitespaceLines;

        metrics.setFunctionCountFeat(functionCount);
        metrics.setLoopCountFeat(loopCount);
        metrics.setConditionalCount(conditionalCount);
        metrics.setReturnStatementCount(returnCount);
        metrics.setClassCountFeat(classCount);
        metrics.setControlStructureCount(loopCount + conditionalCount);
        metrics.setStatementCount(statementCount);
        metrics.setVariableCountFeat(variableNames.size());
        metrics.setParameterCount(cLike ? countCppParameters(cppFunctions) : countParameters(sanitized));

        // ===== Naming consistency: mau so dung theo tung loai ten =====
        metrics.setFunctionNamingConsistency(calculateConsistentStyleRatio(functionNames));
        metrics.setVariableNamingConsistency(calculateConsistentStyleRatio(variableNames));
        metrics.setConstantNamingConsistency(calculateRatio(
                countMatchingStyle(variableNames, NamingStyle.UPPER_SNAKE),
                Math.max(1, variableNames.size())));
        metrics.setClassNamingConsistency(calculateRatio(
                countMatchingStyle(classNames, NamingStyle.PASCAL),
                Math.max(1, classNames.size())));
        metrics.setVariableNameLengthAvg(calculateAverage(
                variableNames.stream().mapToInt(String::length).sum(),
                variableNames.size()));

        // ===== Do phuc tap / nesting =====
        // Cyclomatic complexity = 1 + so diem re nhanh (if/elif/case, vong lap,
        // &&, ||, ?). Khong dem 'else' va 'switch' (case da dem) de tranh trung.
        int ifCount = countMatches(Pattern.compile("(?i)\\b(if|elif)\\b").matcher(sanitized));
        int caseCount = countMatches(Pattern.compile("(?i)\\bcase\\b").matcher(sanitized));
        int complexity = 1 + loopCount + ifCount + caseCount
                + countOccurrences(sanitized, "&&")
                + countOccurrences(sanitized, "||")
                + countOccurrences(sanitized, "?");
        NestingStats nesting = calculateNestingStats(sanitized);

        metrics.setCyclomaticComplexityFeat(complexity);
        metrics.setAvgCyclomaticComplexity(functionCount > 0
                ? BigDecimal.valueOf((double) complexity / functionCount).setScale(2, RoundingMode.HALF_UP)
                : BigDecimal.ZERO);
        metrics.setNestingDepthMax(nesting.max());
        metrics.setNestingDepthAvg(BigDecimal.valueOf(nesting.average())
                .setScale(2, RoundingMode.HALF_UP));

        // ===== Ham: do dai thuc te tu dau ham den ngoac dong =====
        List<Integer> functionLengths = cLike
                ? estimateCppFunctionLengths(sanitized, cppFunctions)
                : estimateFunctionLengths(sanitized);
        if (functionLengths.isEmpty()) {
            // Khong do duoc do dai ham tu code: khong suy ra tu toan bo file
            // (se lam sai dac trung). Dat 0 de bao "khong do duoc".
            metrics.setFunctionLengthAvg(BigDecimal.ZERO);
            metrics.setFunctionLengthMax(0);
            metrics.setFunctionLengthStdDev(BigDecimal.ZERO);
        } else {
            double sum = functionLengths.stream().mapToInt(Integer::intValue).sum();
            double mean = sum / functionLengths.size();
            metrics.setFunctionLengthAvg(BigDecimal.valueOf(mean).setScale(2, RoundingMode.HALF_UP));
            metrics.setFunctionLengthMax(functionLengths.stream().mapToInt(Integer::intValue).max().orElse(0));
            metrics.setFunctionLengthStdDev(calculateStdDev(functionLengths, mean));
        }

        metrics.setInterpolatedStringCount(countOccurrences(normalized, "${") + countOccurrences(normalized, "f\""));
        metrics.setNamespaceCount(countOccurrences(sanitized, "package ") + countOccurrences(sanitized, "namespace "));
        metrics.setExpressionStatementCount(Math.max(0, semicolonCount - functionCount - classCount));
        metrics.setFunctionNameLengthAvg(calculateFunctionNameLengthAvg(sanitized, language));

        // ===== P2: indentation / line length thuc te =====
        IndentStats indentStats = calculateIndentStats(indentations);
        metrics.setIndentationVariance(BigDecimal.valueOf(indentStats.variance())
                .setScale(4, RoundingMode.HALF_UP));
        double consistency = (indentStats.mean() + indentStats.stdDev() <= 0.0)
                ? 1.0
                : 1.0 - (indentStats.stdDev() / (indentStats.mean() + indentStats.stdDev()));
        metrics.setIndentationConsistency(BigDecimal.valueOf(Math.max(0.0, Math.min(1.0, consistency)))
                .setScale(4, RoundingMode.HALF_UP));

        double lineLengthMean = lineLengths.stream().mapToInt(Integer::intValue).average().orElse(0.0);
        metrics.setLineLengthStdDev(calculateStdDev(lineLengths, lineLengthMean));
        metrics.setMaxLineLength(lineLengths.stream().mapToInt(Integer::intValue).max().orElse(0));

        // ===== P2: token / lexical =====
        TokenStats tokenStats = calculateTokenStats(sanitized, language);
        metrics.setUniqueIdentifierCount(tokenStats.identifierFrequency().size());
        metrics.setTokenCount(tokenStats.total());
        metrics.setUniqueTokenRatio(calculateRatio(tokenStats.unique(), Math.max(1, tokenStats.total())));
        metrics.setAverageTokenLength(BigDecimal.valueOf(tokenStats.averageLength())
                .setScale(2, RoundingMode.HALF_UP));
        metrics.setIdentifierEntropy(normalizedEntropy(tokenStats.identifierFrequency()));

        // ===== P2: comment style =====
        metrics.setCommentWordDensity(calculateAverage(commentWords, Math.max(1, commentLines)));
        metrics.setInlineCommentRatio(calculateRatio(inlineCommentLines, Math.max(1, nonWhitespaceLines)));
        metrics.setDocCommentRatio(calculateRatio(docCommentLines, Math.max(1, commentLines)));

        // ===== P2: magic number / C++ hien dai / I/O =====
        int numericLiterals = 0;
        int magicNumbers = 0;
        Matcher numericMatcher = NUMERIC_LITERAL_PATTERN_V2.matcher(sanitized);
        while (numericMatcher.find()) {
            numericLiterals++;
            String value = numericMatcher.group().replaceAll("[uUlLfF]+$", "");
            if (!value.equals("0") && !value.equals("1") && !value.equals("2")) {
                magicNumbers++;
            }
        }
        metrics.setMagicNumberRatio(calculateRatio(magicNumbers, Math.max(1, numericLiterals)));
        metrics.setModernCppFeatureCount(countModernCppFeatures(sanitized));
        metrics.setRangeForCount(countMatches(RANGE_FOR_PATTERN.matcher(sanitized)));
        metrics.setIoStatementCount(countMatches(IO_STATEMENT_PATTERN.matcher(sanitized)));

        return metrics;
    }

    // =====================================================================
    // HELPER CHO FEATURE METRICS (P2)
    // =====================================================================

    private enum NamingStyle { CAMEL, SNAKE, PASCAL, UPPER_SNAKE, OTHER }

    private record IndentStats(double mean, double variance, double stdDev) {}

    private record NestingStats(double average, int max) {}

    private record TokenStats(int total, int unique, double averageLength,
                              Map<String, Integer> identifierFrequency) {}

    /** Mot ham C/C++ tim thay theo cach quet theo dong (khong dung regex de). */
    private record CppFunction(int lineStart, int openParen, String name, String params) {}

    /** Ten khong the la ham (tu khoa dieu khien / toan tu). */
    private static final Set<String> CPP_NOT_FUNCTION_NAMES = Set.of(
            "if", "for", "while", "switch", "return", "else", "do", "case", "new", "delete",
            "throw", "catch", "sizeof", "typedef", "using", "goto", "operator", "decltype",
            "static_assert", "alignof", "noexcept");

    /** Tu khoa khong the dung lam kieu tra ve o cuoi phan prefix. */
    private static final Set<String> CPP_NOT_TYPE_TAIL = Set.of(
            "return", "else", "new", "delete", "throw", "case", "goto", "sizeof", "typedef",
            "using", "do", "operator");

    /** Container C++ hay duoc khoi tao bang dau ngoac tron (khong phai khai bao ham). */
    private static final Set<String> CPP_CONTAINER_TYPES = Set.of(
            "vector", "map", "set", "multiset", "unordered_map", "unordered_set", "queue",
            "priority_queue", "stack", "deque", "pair", "tuple", "array", "string", "bitset", "list");

    private boolean isPythonLike(String language) {
        if (language == null) return false;
        String lang = language.toLowerCase(Locale.ROOT);
        return lang.contains("python") || lang.equals("py");
    }

    /**
     * Ngon ngu kieu C (C, C++, header). Chi voi nhom nay moi dung cac ham
     * phan tich C/C++ ben duoi; cac ngon ngu khac giu nguyen logic cu.
     */
    private boolean isCLike(String language) {
        if (language == null) return false;
        String lang = language.toLowerCase(Locale.ROOT).trim();
        return lang.equals("c") || lang.equals("cc") || lang.equals("cxx") || lang.equals("h")
                || lang.equals("hpp") || lang.contains("cpp") || lang.contains("c++")
                || lang.startsWith("c-") || lang.equals("objective-c");
    }

    private boolean isHashComment(String trimmed) {
        return !trimmed.startsWith("#include") && !trimmed.startsWith("#define")
                && !trimmed.startsWith("#pragma") && !trimmed.startsWith("#if")
                && !trimmed.startsWith("#endif") && !trimmed.startsWith("#else")
                && !trimmed.startsWith("#elif") && !trimmed.startsWith("#undef")
                && !trimmed.startsWith("#error") && !trimmed.startsWith("#warning")
                && !trimmed.startsWith("#using");
    }

    private String extractCommentText(String trimmed, boolean pythonLike) {
        if (trimmed.startsWith("/**")) return trimmed.substring(3).replace("*/", "").trim();
        if (trimmed.startsWith("/*")) return trimmed.substring(2).replace("*/", "").trim();
        if (trimmed.startsWith("///")) return trimmed.substring(3).trim();
        if (trimmed.startsWith("//")) return trimmed.substring(2).trim();
        if (trimmed.startsWith("*")) return trimmed.replaceFirst("^\\*+", "").replace("*/", "").trim();
        if (pythonLike && trimmed.startsWith("#")) return trimmed.substring(1).trim();
        if (trimmed.startsWith("\"\"\"")) return trimmed.replace("\"\"\"", "").trim();
        if (trimmed.startsWith("#")) return trimmed.substring(1).trim();
        return trimmed;
    }

    private int indexOfInlineComment(String line, boolean pythonLike) {
        int slash = line.indexOf("//");
        int block = line.indexOf("/*");
        int hash = pythonLike ? line.indexOf('#') : -1;
        int best = Integer.MAX_VALUE;
        if (slash > 0) best = Math.min(best, slash);
        if (block > 0) best = Math.min(best, block);
        if (hash > 0) best = Math.min(best, hash);
        return best == Integer.MAX_VALUE ? -1 : best;
    }

    private int countWords(String text) {
        if (text == null || text.isBlank()) return 0;
        return text.trim().split("\\s+").length;
    }

    private int countLeadingIndent(String line) {
        int spaces = 0;
        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (c == ' ') spaces++;
            else if (c == '\t') spaces += 4;
            else break;
        }
        return spaces;
    }

    private IndentStats calculateIndentStats(List<Integer> indentations) {
        if (indentations == null || indentations.isEmpty()) {
            return new IndentStats(0.0, 0.0, 0.0);
        }
        double mean = indentations.stream().mapToInt(Integer::intValue).average().orElse(0.0);
        double variance = indentations.stream()
                .mapToDouble(v -> (v - mean) * (v - mean))
                .average().orElse(0.0);
        return new IndentStats(mean, variance, Math.sqrt(variance));
    }

    private BigDecimal calculateStdDev(List<Integer> values, double mean) {
        if (values == null || values.isEmpty()) {
            return BigDecimal.ZERO;
        }
        double variance = values.stream()
                .mapToDouble(v -> (v - mean) * (v - mean))
                .average().orElse(0.0);
        return BigDecimal.valueOf(Math.sqrt(variance)).setScale(2, RoundingMode.HALF_UP);
    }

    private int countMatchingStyle(List<String> names, NamingStyle style) {
        int count = 0;
        for (String name : names) {
            if (styleOf(name) == style) count++;
        }
        return count;
    }

    private NamingStyle styleOf(String name) {
        if (name == null || name.isBlank()) return NamingStyle.OTHER;
        if (UPPER_SNAKE_CASE_PATTERN.matcher(name).matches()) return NamingStyle.UPPER_SNAKE;
        if (name.indexOf('_') > 0 && SNAKE_CASE_PATTERN.matcher(name).matches()) return NamingStyle.SNAKE;
        if (CAMEL_CASE_PATTERN.matcher(name).matches()) return NamingStyle.CAMEL;
        if (PASCAL_CASE_PATTERN.matcher(name).matches()) return NamingStyle.PASCAL;
        return NamingStyle.OTHER;
    }

    static final Pattern SNAKE_CASE_PATTERN = Pattern.compile("^[a-z][a-z0-9_]*$");

    private BigDecimal calculateConsistentStyleRatio(List<String> names) {
        if (names == null || names.isEmpty()) {
            return BigDecimal.ZERO;
        }
        int camel = countMatchingStyle(names, NamingStyle.CAMEL);
        int snake = countMatchingStyle(names, NamingStyle.SNAKE);
        int pascal = countMatchingStyle(names, NamingStyle.PASCAL);
        int best = Math.max(camel, Math.max(snake, pascal));
        return calculateRatio(best, names.size());
    }

    private List<String> extractFunctionNames(String sanitized) {
        List<String> names = new ArrayList<>();
        Matcher matcher = FUNCTION_PATTERN.matcher(sanitized);
        while (matcher.find()) {
            String signature = matcher.group();
            int paren = signature.indexOf('(');
            if (paren <= 0) continue;
            Matcher idMatcher = IDENTIFIER_PATTERN.matcher(signature.substring(0, paren));
            String last = null;
            while (idMatcher.find()) last = idMatcher.group();
            if (last != null && !isKeyword(last, null)) names.add(last);
        }
        return names;
    }

    private List<String> extractClassNames(String sanitized) {
        List<String> names = new ArrayList<>();
        Matcher matcher = CLASS_NAME_PATTERN.matcher(sanitized);
        while (matcher.find()) {
            names.add(matcher.group(1));
        }
        return names;
    }

    private List<String> extractVariableNames(String sanitized) {
        return extractVariableNames(sanitized, null);
    }

    private List<String> extractVariableNames(String sanitized, String language) {
        List<String> names = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        Matcher matcher = VARIABLE_DECLARATION_PATTERN.matcher(sanitized);
        while (matcher.find()) {
            String name = matcher.group(1);
            if (name == null || isKeyword(name, language)) continue;
            // Loai bo truong hop day la ten ham: type name(...)
            int after = matcher.end();
            if (after < sanitized.length() && sanitized.charAt(after) == '(') continue;
            if (seen.add(name)) names.add(name);
            if (isCLike(language) && after < sanitized.length() && sanitized.charAt(after) == ',') {
                collectCommaDeclarators(sanitized, after, seen, names, language);
            }
        }
        // C/C++: bo sung khai bao ma pattern cu bo sot (template, long long, ...).
        if (isCLike(language)) {
            Matcher cpp = CPP_VARIABLE_DECLARATION_PATTERN.matcher(sanitized);
            while (cpp.find()) {
                String name = cpp.group(1) != null ? cpp.group(1) : cpp.group(2);
                if (name == null || isKeyword(name, language) || CPP_TYPE_WORDS.contains(name)) continue;
                int after = cpp.end();
                char next = after < sanitized.length() ? sanitized.charAt(after) : ';';
                if (next == '(') {
                    // vector<int> a(10) la khoi tao bien; vector<int> f(int n) la ham.
                    if (!cpp.group().contains("<")) continue;
                    int close = sanitized.indexOf(')', after);
                    if (close < 0) continue;
                    String args = sanitized.substring(after + 1, close);
                    if (args.matches(".*\\b(int|long|short|char|double|float|bool|auto|void|"
                            + "unsigned|signed|const|size_t|string)\\b.*")
                            || args.contains("&") || args.contains("*")) {
                        continue;
                    }
                    if (seen.add(name)) names.add(name);
                    continue;
                }
                if (seen.add(name)) names.add(name);
                collectCommaDeclarators(sanitized, after, seen, names, language);
            }
            Matcher ptr = CPP_POINTER_DECLARATION_PATTERN.matcher(sanitized);
            while (ptr.find()) {
                String name = ptr.group(1);
                if (name == null || isKeyword(name, language) || CPP_TYPE_WORDS.contains(name)) continue;
                if (ptr.end() < sanitized.length() && sanitized.charAt(ptr.end()) == '(') continue;
                if (seen.add(name)) names.add(name);
            }
            Matcher init = CPP_TEMPLATE_INIT_PATTERN.matcher(sanitized);
            while (init.find()) {
                String name = init.group(1);
                if (name == null || isKeyword(name, language) || CPP_TYPE_WORDS.contains(name)) continue;
                int open = init.end() - 1;
                int close = sanitized.indexOf(')', open);
                if (close < 0) continue;
                String args = sanitized.substring(open + 1, close);
                if (args.matches(".*\\b(int|long|short|char|double|float|bool|auto|void|"
                        + "unsigned|signed|const|size_t|string)\\b.*")
                        || args.contains("&") || args.contains("*")) {
                    continue;
                }
                if (seen.add(name)) names.add(name);
            }
        }
        return names;
    }

    /** Them cac ten khai bao sau dau phay: {@code int a, b, c;}. */
    private void collectCommaDeclarators(String code, int from, Set<String> seen,
                                         List<String> names, String language) {
        int i = from;
        while (i < code.length() && code.charAt(i) == ',') {
            i++;
            while (i < code.length() && Character.isWhitespace(code.charAt(i))) i++;
            while (i < code.length() && (code.charAt(i) == '*' || code.charAt(i) == '&')) i++;
            while (i < code.length() && Character.isWhitespace(code.charAt(i))) i++;
            int start = i;
            while (i < code.length() && (Character.isLetterOrDigit(code.charAt(i)) || code.charAt(i) == '_')) i++;
            if (i > start) {
                String extra = code.substring(start, i);
                if (!isKeyword(extra, language) && !CPP_TYPE_WORDS.contains(extra) && seen.add(extra)) {
                    names.add(extra);
                }
            }
            while (i < code.length() && code.charAt(i) != ',' && code.charAt(i) != ';'
                    && code.charAt(i) != '\n') {
                i++;
            }
        }
    }

    private int countParameters(String sanitized) {
        int total = 0;
        Matcher matcher = FUNCTION_PATTERN.matcher(sanitized);
        while (matcher.find()) {
            String signature = matcher.group();
            int open = signature.indexOf('(');
            int close = signature.lastIndexOf(')');
            if (open < 0 || close <= open) continue;
            String params = signature.substring(open + 1, close).trim();
            if (params.isEmpty() || params.equalsIgnoreCase("void")) continue;
            total += countTopLevelCommas(params) + 1;
        }
        return total;
    }

    private int countTopLevelCommas(String value) {
        int commas = 0;
        int depth = 0;
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if (c == '<' || c == '(' || c == '[') depth++;
            else if (c == '>' || c == ')' || c == ']') depth = Math.max(0, depth - 1);
            else if (c == ',' && depth == 0) commas++;
        }
        return commas;
    }

    private NestingStats calculateNestingStats(String sanitized) {
        String[] lines = LINE_SEPARATOR.split(sanitized);
        int depth = 0;
        long depthSum = 0;
        int countedLines = 0;
        int maxDepth = 0;
        for (String line : lines) {
            if (!line.isBlank()) {
                depthSum += depth;
                countedLines++;
            }
            for (int i = 0; i < line.length(); i++) {
                char c = line.charAt(i);
                if (c == '{') {
                    depth++;
                    maxDepth = Math.max(maxDepth, depth);
                } else if (c == '}') {
                    depth = Math.max(0, depth - 1);
                }
            }
        }
        double average = countedLines == 0 ? 0.0 : (double) depthSum / countedLines;
        return new NestingStats(average, maxDepth);
    }

    /**
     * Do dai tung ham = so dong tu signature den ngoac dong tuong ung.
     * Bo qua prototype/khai bao khong co than ham.
     */
    private List<Integer> estimateFunctionLengths(String sanitized) {
        List<Integer> lengths = new ArrayList<>();
        Matcher matcher = FUNCTION_PATTERN.matcher(sanitized);
        int searchFrom = 0;
        while (matcher.find() && lengths.size() < 200) {
            int openBrace = -1;
            // FUNCTION_PATTERN co the da tieu thu dau '{' (\\{?), nen tim tu matcher.start().
            for (int i = matcher.start(); i < sanitized.length(); i++) {
                char c = sanitized.charAt(i);
                if (c == '{') {
                    openBrace = i;
                    break;
                }
                if (c == ';') {
                    break;
                }
                if (c == '\n' && i - matcher.end() > 400) {
                    break;
                }
            }
            if (openBrace < 0) {
                searchFrom = matcher.end();
                continue;
            }
            int depth = 0;
            int closeBrace = -1;
            for (int i = openBrace; i < sanitized.length(); i++) {
                char c = sanitized.charAt(i);
                if (c == '{') depth++;
                else if (c == '}') {
                    depth--;
                    if (depth == 0) {
                        closeBrace = i;
                        break;
                    }
                }
            }
            if (closeBrace < 0) {
                searchFrom = matcher.end();
                continue;
            }
            int lineCount = 1;
            for (int i = matcher.start(); i <= closeBrace; i++) {
                if (sanitized.charAt(i) == '\n') lineCount++;
            }
            lengths.add(lineCount);
            searchFrom = closeBrace + 1;
            if (searchFrom > sanitized.length()) break;
        }
        return lengths;
    }

    /**
     * Quet dinh nghia/khai bao ham C/C++ theo tung dong.
     *
     * <p>Pattern regex cu chi nhan cac kieu tra ve co dinh (int/void/...) nen bo
     * sot phan lon code C++ thuc te: {@code ll f()}, {@code node* go()},
     * {@code vector<int> f()}, {@code main()} khong co kieu tra ve... Ham nay
     * quet theo dong, kiem tra phan prefix co phai "kieu + ten" khong, va loai
     * cac dong dieu khien/call de khong dem nham.</p>
     */
    private List<CppFunction> scanCppFunctions(String sanitized) {
        List<CppFunction> out = new ArrayList<>();
        String[] lines = LINE_SEPARATOR.split(sanitized, -1);
        int lineStart = 0;
        for (String raw : lines) {
            int base = lineStart;
            lineStart += raw.length() + 1;
            int lead = 0;
            while (lead < raw.length() && Character.isWhitespace(raw.charAt(lead))) lead++;
            String s = raw.substring(lead);
            if (s.isEmpty() || s.startsWith("#") || s.startsWith("//") || s.startsWith("/*")
                    || s.startsWith("*") || s.startsWith("}") || s.startsWith("{")) {
                continue;
            }
            s = s.replaceFirst("^template\\s*<.*?>\\s*", "");
            s = s.replaceFirst("^\\[\\[[^\\]]*\\]\\]\\s*", "");
            int p = s.indexOf('(');
            if (p <= 0) continue;
            int e = p;
            while (e > 0 && Character.isWhitespace(s.charAt(e - 1))) e--;
            int n = e;
            while (n > 0 && (Character.isLetterOrDigit(s.charAt(n - 1))
                    || s.charAt(n - 1) == '_' || s.charAt(n - 1) == ':')) n--;
            if (n >= e) continue;
            String name = s.substring(n, e);
            if (name.contains("::")) name = name.substring(name.lastIndexOf(':') + 1);
            if (name.isEmpty() || !Character.isJavaIdentifierStart(name.charAt(0))) continue;
            if (CPP_NOT_FUNCTION_NAMES.contains(name)) continue;
            String prefix = s.substring(0, n).trim();
            if (!prefix.isEmpty()) {
                if (prefix.contains("=") || prefix.contains("<<") || prefix.contains(">>")
                        || prefix.contains("(") || prefix.contains("[") || prefix.contains(";")
                        || prefix.contains("{") || prefix.contains("}")) {
                    continue;
                }
                if (!prefix.matches("[A-Za-z0-9_:<>,*&~\\s]+")) continue;
                String[] words = prefix.split("\\s+");
                if (CPP_NOT_TYPE_TAIL.contains(words[words.length - 1])) continue;
                if (prefix.endsWith("::")) {
                    // vd std::sort(...) la call, Foo::Foo(...) la constructor.
                    String owner = prefix.substring(0, prefix.length() - 2).trim();
                    int cut = Math.max(owner.lastIndexOf("::"), owner.lastIndexOf(' '));
                    String last = owner.substring(cut + 1).trim();
                    if (!last.equals(name)) continue;
                }
            } else if (!"main".equals(name)) {
                // main() kieu int ngam (C89) la ham; cac call khac khong co prefix thi bo qua.
                continue;
            }
            int depth = 0, close = -1;
            for (int i = p; i < s.length(); i++) {
                char c = s.charAt(i);
                if (c == '(') depth++;
                else if (c == ')') {
                    depth--;
                    if (depth == 0) { close = i; break; }
                }
            }
            if (close < 0) continue;
            String suffix = s.substring(close + 1).trim();
            if (!(suffix.isEmpty() || suffix.startsWith("{") || suffix.startsWith(";")
                    || suffix.startsWith("const") || suffix.startsWith("noexcept")
                    || suffix.startsWith("->") || suffix.startsWith(":"))) {
                continue;
            }
            String params = s.substring(p + 1, close);
            // vector<int> v(n); / string s(n,'a'); khong phai ham.
            String firstWord = prefix.isEmpty() ? "" : prefix.split("\\s+")[0].replaceAll("<.*", "");
            if (CPP_CONTAINER_TYPES.contains(firstWord)
                    && !params.matches(".*\\b(int|long|short|char|double|float|bool|auto|void|"
                    + "unsigned|signed|const|size_t|string)\\b.*")
                    && !params.contains("&") && !params.contains("*")) {
                continue;
            }
            out.add(new CppFunction(base + lead, base + lead + p, name, params));
        }
        return out;
    }

    private int countCppParameters(List<CppFunction> functions) {
        int total = 0;
        for (CppFunction fn : functions) {
            String params = fn.params() == null ? "" : fn.params().trim();
            if (params.isEmpty() || params.equalsIgnoreCase("void")) continue;
            total += countTopLevelCommas(params) + 1;
        }
        return total;
    }

    /** Do dai ham (so dong) tinh tu dong bat dau ham den ngoac dong tuong ung. */
    private List<Integer> estimateCppFunctionLengths(String sanitized, List<CppFunction> functions) {
        List<Integer> lengths = new ArrayList<>();
        for (CppFunction fn : functions) {
            if (lengths.size() >= 200) break;
            int openBrace = -1;
            for (int i = fn.lineStart(); i < sanitized.length(); i++) {
                char c = sanitized.charAt(i);
                if (c == '{') { openBrace = i; break; }
                if (c == ';') break;
                if (c == '\n' && i - fn.lineStart() > 400) break;
            }
            if (openBrace < 0) continue;
            int depth = 0, closeBrace = -1;
            for (int i = openBrace; i < sanitized.length(); i++) {
                char c = sanitized.charAt(i);
                if (c == '{') depth++;
                else if (c == '}') {
                    depth--;
                    if (depth == 0) { closeBrace = i; break; }
                }
            }
            if (closeBrace < 0) continue;
            int lineCount = 1;
            for (int i = fn.lineStart(); i <= closeBrace; i++) {
                if (sanitized.charAt(i) == '\n') lineCount++;
            }
            lengths.add(lineCount);
        }
        return lengths;
    }

    private TokenStats calculateTokenStats(String sanitized) {
        return calculateTokenStats(sanitized, null);
    }

    private TokenStats calculateTokenStats(String sanitized, String language) {
        Map<String, Integer> frequencies = new LinkedHashMap<>();
        Map<String, Integer> identifierFrequency = new LinkedHashMap<>();
        int total = 0;
        int totalLength = 0;
        Matcher matcher = TOKEN_PATTERN.matcher(sanitized);
        while (matcher.find()) {
            String token = matcher.group();
            total++;
            totalLength += token.length();
            frequencies.merge(token, 1, Integer::sum);
            if (Character.isLetter(token.charAt(0)) && !isKeyword(token, language)) {
                identifierFrequency.merge(token, 1, Integer::sum);
            }
        }
        double averageLength = total == 0 ? 0.0 : (double) totalLength / total;
        return new TokenStats(total, frequencies.size(), averageLength, identifierFrequency);
    }

    private BigDecimal normalizedEntropy(Map<String, Integer> frequencies) {
        if (frequencies == null || frequencies.size() <= 1) {
            return BigDecimal.ZERO;
        }
        int total = frequencies.values().stream().mapToInt(Integer::intValue).sum();
        if (total <= 0) {
            return BigDecimal.ZERO;
        }
        double entropy = 0.0;
        for (Integer count : frequencies.values()) {
            double p = (double) count / total;
            entropy -= p * (Math.log(p) / Math.log(2));
        }
        double maxEntropy = Math.log(frequencies.size()) / Math.log(2);
        if (maxEntropy <= 0) {
            return BigDecimal.ZERO;
        }
        double normalized = Math.max(0.0, Math.min(1.0, entropy / maxEntropy));
        return BigDecimal.valueOf(normalized).setScale(4, RoundingMode.HALF_UP);
    }

    private int countModernCppFeatures(String sanitized) {
        return countOccurrences(sanitized, "std::")
                + countOccurrences(sanitized, "nullptr")
                + countOccurrences(sanitized, "constexpr")
                + countOccurrences(sanitized, "unique_ptr")
                + countOccurrences(sanitized, "shared_ptr")
                + countOccurrences(sanitized, "make_unique")
                + countOccurrences(sanitized, "make_shared")
                + countOccurrences(sanitized, "string_view")
                + countOccurrences(sanitized, "auto ")
                + countOccurrences(sanitized, "using ");
    }


    /**
     * TrÃ¡ÂºÂ£ vÃ¡Â»Â mÃ¡Â»â„¢t {@link CodeFeatureMetrics} Ã„â€˜ÃƒÂ£ Ã„â€˜Ã†Â°Ã¡Â»Â£c khÃ¡Â»Å¸i tÃ¡ÂºÂ¡o Ã„â€˜Ã¡ÂºÂ§y Ã„â€˜Ã¡Â»Â§ giÃƒÂ¡ trÃ¡Â»â€¹ 0
     * Ã„â€˜Ã¡Â»Æ’ trÃƒÂ¡nh ghi {@code NULL} xuÃ¡Â»â€˜ng DB khi snippet khÃƒÂ´ng cÃƒÂ³ nÃ¡Â»â„¢i dung.
     */
    private CodeFeatureMetrics createEmptyFeatureMetrics() {
        CodeFeatureMetrics metrics = new CodeFeatureMetrics();
        metrics.setInterpolatedStringCount(0);
        metrics.setStatementCount(0);
        metrics.setLineCount(0);
        metrics.setTotalLines(0);
        metrics.setNonWhitespaceLines(0);
        metrics.setFunctionCountFeat(0);
        metrics.setVariableCountFeat(0);
        metrics.setParameterCount(0);
        metrics.setLoopCountFeat(0);
        metrics.setConditionalCount(0);
        metrics.setAverageLineLength(BigDecimal.ZERO);
        metrics.setBlankLineRatio(BigDecimal.ZERO);
        metrics.setNamespaceCount(0);
        metrics.setExpressionStatementCount(0);
        metrics.setFunctionLengthAvg(BigDecimal.ZERO);
        metrics.setFunctionLengthMax(0);
        metrics.setNestingDepthAvg(BigDecimal.ZERO);
        metrics.setNestingDepthMax(0);
        metrics.setReturnStatementCount(0);
        metrics.setClassCountFeat(0);
        metrics.setControlStructureCount(0);
        metrics.setIndentationConsistency(BigDecimal.ZERO);
        metrics.setFunctionNamingConsistency(BigDecimal.ZERO);
        metrics.setVariableNamingConsistency(BigDecimal.ZERO);
        metrics.setClassNamingConsistency(BigDecimal.ZERO);
        metrics.setConstantNamingConsistency(BigDecimal.ZERO);
        metrics.setCommentRatio(BigDecimal.ZERO);
        metrics.setCommentCountFeat(0);
        metrics.setFunctionNameLengthAvg(BigDecimal.ZERO);
        metrics.setVariableNameLengthAvg(BigDecimal.ZERO);
        metrics.setWhitespaceRatio(BigDecimal.ZERO);
        metrics.setCyclomaticComplexityFeat(0);
        metrics.setAvgCyclomaticComplexity(BigDecimal.ZERO);
        metrics.setUniqueIdentifierCount(0);
        // P2 lexical / stylometric
        metrics.setIdentifierEntropy(BigDecimal.ZERO);
        metrics.setCommentWordDensity(BigDecimal.ZERO);
        metrics.setInlineCommentRatio(BigDecimal.ZERO);
        metrics.setDocCommentRatio(BigDecimal.ZERO);
        metrics.setTokenCount(0);
        metrics.setUniqueTokenRatio(BigDecimal.ZERO);
        metrics.setAverageTokenLength(BigDecimal.ZERO);
        metrics.setLineLengthStdDev(BigDecimal.ZERO);
        metrics.setMaxLineLength(0);
        metrics.setIndentationVariance(BigDecimal.ZERO);
        metrics.setMagicNumberRatio(BigDecimal.ZERO);
        metrics.setModernCppFeatureCount(0);
        metrics.setRangeForCount(0);
        metrics.setIoStatementCount(0);
        metrics.setFunctionLengthStdDev(BigDecimal.ZERO);
        return metrics;
    }

    /**
     * KiÃ¡Â»Æ’m tra feature metrics cÃ…Â© cÃƒÂ³ cÃ¡ÂºÂ§n tÃƒÂ­nh lÃ¡ÂºÂ¡i {@code function_name_length_avg} hay khÃƒÂ´ng.
     * GiÃƒÂ¡ trÃ¡Â»â€¹ {@code null} hoÃ¡ÂºÂ·c {@code 0} trong khi snippet cÃƒÂ³ hÃƒÂ m Ã„â€˜Ã¡Â»Âu Ã„â€˜Ã†Â°Ã¡Â»Â£c coi lÃƒÂ  cÃ¡ÂºÂ§n tÃƒÂ­nh lÃ¡ÂºÂ¡i.
     */
    public boolean needsFunctionNameLength(CodeFeatureMetrics featureMetrics) {
        if (featureMetrics == null) {
            return false;
        }

        BigDecimal currentValue = featureMetrics.getFunctionNameLengthAvg();
        if (currentValue == null) {
            return true;
        }

        int functionCount = safeInt(featureMetrics.getFunctionCountFeat());
        return functionCount > 0 && currentValue.compareTo(BigDecimal.ZERO) == 0;
    }

    /**
     * TÃƒÂ­nh Ã„â€˜Ã¡Â»â„¢ dÃƒÂ i trung bÃƒÂ¬nh cÃ¡Â»Â§a tÃƒÂªn hÃƒÂ m dÃ¡Â»Â±a trÃƒÂªn cÃƒÂ¡c chÃ¡Â»Â¯ kÃƒÂ½ hÃƒÂ m nhÃ¡ÂºÂ­n diÃ¡Â»â€¡n Ã„â€˜Ã†Â°Ã¡Â»Â£c.
     */
    public BigDecimal calculateFunctionNameLengthAvg(String code) {
        return calculateFunctionNameLengthAvg(code, null);
    }

    public BigDecimal calculateFunctionNameLengthAvg(String code, String language) {
        if (code == null || code.isBlank()) {
            return BigDecimal.ZERO;
        }
        if (isCLike(language)) {
            List<CppFunction> functions = scanCppFunctions(code);
            if (functions.isEmpty()) return BigDecimal.ZERO;
            int totalNameLength = 0;
            for (CppFunction fn : functions) totalNameLength += fn.name().length();
            return calculateAverage(totalNameLength, functions.size());
        }

        Matcher functionMatcher = FUNCTION_PATTERN.matcher(code);
        int functionCount = 0;
        int totalNameLength = 0;

        while (functionMatcher.find()) {
            String signature = functionMatcher.group();
            int parenthesisIndex = signature.indexOf('(');
            if (parenthesisIndex <= 0) {
                continue;
            }

            String beforeParenthesis = signature.substring(0, parenthesisIndex);
            Matcher nameMatcher = IDENTIFIER_PATTERN.matcher(beforeParenthesis);
            String functionName = null;
            while (nameMatcher.find()) {
                functionName = nameMatcher.group();
            }

            if (functionName != null) {
                totalNameLength += functionName.length();
                functionCount++;
            }
        }

        return calculateAverage(totalNameLength, functionCount);
    }

    static int safeInt(Integer value) {
        return value == null ? 0 : value;
    }

    static BigDecimal calculateRatio(int numerator, int denominator) {
        if (denominator == 0) {
            return BigDecimal.ZERO;
        }

        double ratio = (double) numerator / denominator;
        if (!Double.isFinite(ratio) || ratio < 0) {
            return BigDecimal.ZERO;
        }

        // CÃƒÂ¡c cÃ¡Â»â„¢t tÃ¡Â»â€° lÃ¡Â»â€¡ cÃƒÂ³ precision = 5, scale = 4 nÃƒÂªn chÃ¡Â»â€° nhÃ¡ÂºÂ­n giÃƒÂ¡ trÃ¡Â»â€¹ trong khoÃ¡ÂºÂ£ng 0..9.9999.
        // Ã„ÂÃ¡Â»â€œng thÃ¡Â»Âi mÃ¡Â»Âi tÃ¡Â»â€° lÃ¡Â»â€¡ nghiÃ¡Â»â€¡p vÃ¡Â»Â¥ Ã„â€˜Ã¡Â»Âu nÃ¡ÂºÂ±m trong 0..1.
        ratio = Math.min(1.0, ratio);
        return BigDecimal.valueOf(ratio).setScale(4, RoundingMode.HALF_UP);
    }

    static BigDecimal calculateAverage(int total, int count) {
        if (count == 0) {
            return BigDecimal.ZERO;
        }
        return BigDecimal.valueOf((double) total / count).setScale(2, RoundingMode.HALF_UP);
    }

    static int countMatches(Matcher matcher) {
        int count = 0;
        while (matcher.find()) {
            count++;
        }
        return count;
    }

    static int countOccurrences(String str, String sub) {
        if (str == null || sub == null || sub.isEmpty()) {
            return 0;
        }

        int count = 0;
        int index = 0;
        while ((index = str.indexOf(sub, index)) != -1) {
            count++;
            index += sub.length();
        }
        return count;
    }

    /**
     * Ã„ÂÃ¡ÂºÂ¿m kÃƒÂ½ tÃ¡Â»Â± whitespace trÃƒÂªn mÃ¡Â»â„¢t dÃƒÂ²ng (khÃƒÂ´ng tÃƒÂ­nh newline vÃƒÂ¬ Ã„â€˜ÃƒÂ£ tÃƒÂ¡ch dÃƒÂ²ng).
     */
    static int countWhitespace(String line) {
        int count = 0;
        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (c == ' ' || c == '\t' || c == '\r' || c == '\f' || c == '\u000B') {
                count++;
            }
        }
        return count;
    }

    static boolean isKeyword(String word, String language) {
        String normalized = word.toLowerCase(Locale.ROOT);
        if (COMMON_KEYWORDS.contains(normalized)) {
            return true;
        }
        if ("python".equalsIgnoreCase(language)) {
            return PYTHON_KEYWORDS.contains(normalized);
        }
        if ("java".equalsIgnoreCase(language) || "csharp".equalsIgnoreCase(language)) {
            return JAVA_CSHARP_KEYWORDS.contains(normalized);
        }
        if ("cpp".equalsIgnoreCase(language) || "c".equalsIgnoreCase(language)) {
            return CPP_KEYWORDS.contains(normalized);
        }
        return false;
    }
}