package makko.dev.application.usecase.snippet;

import makko.dev.application.service.AlgorithmDetectionService;
import makko.dev.application.service.WinnowingService;
import makko.dev.application.service.AstProcessingService;
import makko.dev.domain.entity.CodeFeatureMetrics;
import makko.dev.domain.entity.CodeSnippet;
import makko.dev.domain.entity.KgramIndex;
import makko.dev.domain.enums.SnippetStatus;
import makko.dev.domain.repository.CodeFeatureMetricsRepository;
import makko.dev.domain.repository.CodeSnippetRepository;
import makko.dev.domain.repository.KgramIndexRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class ProcessCodeSnippetUseCase {

    private static final Logger log = LoggerFactory.getLogger(ProcessCodeSnippetUseCase.class);

    private final CodeSnippetRepository snippetRepo;
    private final CodeFeatureMetricsRepository metricsRepo;
    private final KgramIndexRepository kgramIndexRepo;
    private final AlgorithmDetectionService algorithmDetectionService;
    private final WinnowingService winnowingService;
    private final AstProcessingService astProcessingService; // <-- THÊM

    // Regex patterns for heuristic analysis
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

    public ProcessCodeSnippetUseCase(CodeSnippetRepository snippetRepo,
                                     CodeFeatureMetricsRepository metricsRepo,
                                     KgramIndexRepository kgramIndexRepo,
                                     AlgorithmDetectionService algorithmDetectionService,
                                     WinnowingService winnowingService,
                                     AstProcessingService astProcessingService) { // <-- THÊM
        this.snippetRepo = snippetRepo;
        this.metricsRepo = metricsRepo;
        this.kgramIndexRepo = kgramIndexRepo;
        this.algorithmDetectionService = algorithmDetectionService;
        this.winnowingService = winnowingService;
        this.astProcessingService = astProcessingService; // <-- THÊM
    }

    /**
     * Chạy định kỳ mỗi 5 giây để xử lý các snippet đang chờ.
     */
    @Scheduled(fixedDelay = 5000)
    @Transactional
    public void processPendingSnippets() {
        List<CodeSnippet> pendingSnippets = snippetRepo.findByStatus(SnippetStatus.pending);

        if (pendingSnippets.isEmpty()) {
            return;
        }

        log.info("Processing {} pending snippets...", pendingSnippets.size());

        for (CodeSnippet snippet : pendingSnippets) {
            processSingleSnippet(snippet);
        }
    }

    private void processSingleSnippet(CodeSnippet snippet) {
        try {
            log.info("Processing snippet ID: {} | File: {}",
                    snippet.getCodeId(), snippet.getFileName());

            // 1. AI DETECTION: Nếu chưa có thuật toán, gọi AI
            if (snippet.getAlgorithmName() == null
                    || snippet.getAlgorithmName().equals("pending_detection")
                    || snippet.getAlgorithmName().equals("Unknown")) {

                String aiAlgo = algorithmDetectionService.detectAlgorithmName(
                        snippet.getNormalizedContent(),
                        snippet.getLanguage()
                );
                snippet.setAlgorithmName(aiAlgo);
                log.info("AI detected algorithm for {}: {}",
                        snippet.getFileName(), aiAlgo);
            }

            // 2. Tính toán 34 Feature Metrics
            long startTime = System.currentTimeMillis();
            CodeFeatureMetrics metrics = calculateMetrics(
                    snippet.getNormalizedContent(),
                    snippet.getLanguage()
            );
            long endTime = System.currentTimeMillis();

            metrics.setCodeSnippet(snippet);
            metrics.setCalculationTimeMs(BigDecimal.valueOf(endTime - startTime));
            metrics.setFeatureVersion("1.0.0-winnowing");
            metricsRepo.save(metrics);

            // 3. 🎯 GENERATE AND SAVE FINGERPRINTS (Winnowing algorithm)
            generateAndSaveFingerprints(snippet);

            // 4. 🌟 GENERATE AND SAVE AST (Tích hợp Parser C++/Java) <-- THÊM
            astProcessingService.processAndSaveAst(snippet);

            // 5. Cập nhật trạng thái
            snippet.setStatus(SnippetStatus.processed);
            snippet.setProcessingNotes("Processed. Algo: " + snippet.getAlgorithmName());
            snippetRepo.save(snippet);

            log.info("Done snippet ID: {} | Algo: {}",
                    snippet.getCodeId(), snippet.getAlgorithmName());

        } catch (Exception e) {
            log.error("Error processing snippet ID: {}: {}",
                    snippet.getCodeId(), e.getMessage(), e);
            snippet.setStatus(SnippetStatus.failed);
            snippet.setProcessingNotes("Error: " + e.getMessage());
            snippetRepo.save(snippet);
        }
    }

    /**
     * Generates Winnowing fingerprints and persists them to kgram_indices.
     * One row per unique fingerprint hash; all occurrence lines stored in "positions" column.
     * kgram_value and token_sequence store the hash hex (since Fingerprint doesn't carry raw value).
     */
    private void generateAndSaveFingerprints(CodeSnippet snippet) {
        long startTime = System.currentTimeMillis();

        List<WinnowingService.Fingerprint> fingerprints =
                winnowingService.generateFingerprints(snippet.getNormalizedContent());

        // Group occurrences by hash so each unique fingerprint becomes one row
        Map<Long, List<WinnowingService.Fingerprint>> grouped = new LinkedHashMap<>();
        for (WinnowingService.Fingerprint fp : fingerprints) {
            grouped.computeIfAbsent(fp.hash(), k -> new ArrayList<>()).add(fp);
        }

        LocalDateTime now = LocalDateTime.now();
        List<KgramIndex> kgramIndices = new ArrayList<>();

        for (Map.Entry<Long, List<WinnowingService.Fingerprint>> entry : grouped.entrySet()) {
            List<WinnowingService.Fingerprint> occurrences = entry.getValue();

            // Build comma-separated position list, e.g. "5,7,12"
            StringBuilder positionsBuilder = new StringBuilder();
            for (int i = 0; i < occurrences.size(); i++) {
                if (i > 0) positionsBuilder.append(',');
                positionsBuilder.append(occurrences.get(i).lineNumber());
            }

            String hashHex = Long.toHexString(entry.getKey());

            KgramIndex index = new KgramIndex();
            index.setCodeSnippet(snippet);
            index.setKgramHash(hashHex);
            index.setKgramValue(hashHex);           // Hash hex used as value (unique identifier)
            index.setKgramSize(30);                 // Standard k-gram size
            index.setPositions(positionsBuilder.toString());
            index.setTokenSequence(hashHex);        // Same as hash for consistency
            index.setCreatedAt(now);
            kgramIndices.add(index);
        }

        if (!kgramIndices.isEmpty()) {
            kgramIndexRepo.saveAll(kgramIndices);
        }

        long endTime = System.currentTimeMillis();
        log.info("Saved {} unique fingerprints ({} occurrences) for snippet ID: {} in {} ms",
                kgramIndices.size(), fingerprints.size(), snippet.getCodeId(), (endTime - startTime));
    }

    private CodeFeatureMetrics calculateMetrics(String code, String language) {
        CodeFeatureMetrics metrics = new CodeFeatureMetrics();

        if (code == null || code.trim().isEmpty()) {
            return metrics;
        }

        // 1. Line Analysis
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

        // 2. Structure Analysis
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

        // 3. Identifier Analysis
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

        // 4. Complexity Analysis
        int complexity = 1 + conditionalCount + loopCount +
                countOccurrences(code, "&&") + countOccurrences(code, "||") + countOccurrences(code, "?");

        metrics.setCyclomaticComplexityFeat(complexity);
        metrics.setAvgCyclomaticComplexity(functionCount > 0
                ? BigDecimal.valueOf((double) complexity / functionCount).setScale(2, RoundingMode.HALF_UP)
                : BigDecimal.ZERO);
        metrics.setNestingDepthMax(estimateMaxNesting(code));
        metrics.setNestingDepthAvg(BigDecimal.valueOf(estimateMaxNesting(code) / 2.0).setScale(2, RoundingMode.HALF_UP));

        // 5. Heuristic Estimates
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