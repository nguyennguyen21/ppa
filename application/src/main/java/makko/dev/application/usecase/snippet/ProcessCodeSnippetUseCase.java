package makko.dev.application.usecase.snippet;

import makko.dev.application.service.AlgorithmDetectionService;
import makko.dev.application.service.WinnowingService;
import makko.dev.application.service.AstProcessingService;
import makko.dev.application.service.BaseFileDetectionService;
import makko.dev.application.service.CodeLexerService;
import makko.dev.application.service.SimilarityCalculationService;
import makko.dev.application.service.PlagiarismDetectionService; // <-- THÊM MỚI
import makko.dev.application.usecase.plagiarism.DetectTokenClonesUseCase;
import makko.dev.domain.entity.CodeFeatureMetrics;
import makko.dev.domain.entity.CodeSnippet;
import makko.dev.domain.entity.CodeSnippetToken;
import makko.dev.domain.entity.KgramIndex;
import makko.dev.domain.entity.NgramData;
import makko.dev.domain.entity.FingerprintIndex;
import makko.dev.domain.enums.SnippetStatus;
import makko.dev.domain.enums.MethodType;
import makko.dev.domain.repository.CodeFeatureMetricsRepository;
import makko.dev.domain.repository.CodeSnippetRepository;
import makko.dev.domain.repository.CodeSnippetTokenRepository;
import makko.dev.domain.repository.KgramIndexRepository;
import makko.dev.domain.repository.NgramDataRepository;
import makko.dev.domain.repository.FingerprintIndexRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

@Service
public class ProcessCodeSnippetUseCase {

    private static final Logger log = LoggerFactory.getLogger(ProcessCodeSnippetUseCase.class);

    private final CodeSnippetRepository snippetRepo;
    private final CodeFeatureMetricsRepository metricsRepo;
    private final KgramIndexRepository kgramIndexRepo;
    private final NgramDataRepository ngramDataRepository;
    private final FingerprintIndexRepository fingerprintIndexRepository;
    private final AlgorithmDetectionService algorithmDetectionService;
    private final WinnowingService winnowingService;
    private final AstProcessingService astProcessingService;
    private final DetectTokenClonesUseCase detectTokenClonesUseCase;
    private final BaseFileDetectionService baseFileDetectionService;
    private final TransactionTemplate transactionTemplate;

    // 🆕 THÊM MỚI: Dependencies cho Token Update
    private final CodeLexerService codeLexerService;
    private final CodeSnippetTokenRepository tokenRepository;

    // 🆕 THÊM MỚI: Dependency để tính toán và lưu kết quả đạo văn
    private final SimilarityCalculationService similarityCalculationService;

    // 🆕 THÊM MỚI: Dependency cho PlagiarismDetectionService
    private final PlagiarismDetectionService plagiarismDetectionService;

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
                                     NgramDataRepository ngramDataRepository,
                                     FingerprintIndexRepository fingerprintIndexRepository,
                                     AlgorithmDetectionService algorithmDetectionService,
                                     WinnowingService winnowingService,
                                     AstProcessingService astProcessingService,
                                     DetectTokenClonesUseCase detectTokenClonesUseCase,
                                     BaseFileDetectionService baseFileDetectionService,
                                     TransactionTemplate transactionTemplate,
                                     CodeLexerService codeLexerService,
                                     CodeSnippetTokenRepository tokenRepository,
                                     SimilarityCalculationService similarityCalculationService,
                                     PlagiarismDetectionService plagiarismDetectionService) {  // <-- THÊM MỚI
        this.snippetRepo = snippetRepo;
        this.metricsRepo = metricsRepo;
        this.kgramIndexRepo = kgramIndexRepo;
        this.ngramDataRepository = ngramDataRepository;
        this.fingerprintIndexRepository = fingerprintIndexRepository;
        this.algorithmDetectionService = algorithmDetectionService;
        this.winnowingService = winnowingService;
        this.astProcessingService = astProcessingService;
        this.detectTokenClonesUseCase = detectTokenClonesUseCase;
        this.baseFileDetectionService = baseFileDetectionService;
        this.transactionTemplate = transactionTemplate;
        this.codeLexerService = codeLexerService;
        this.tokenRepository = tokenRepository;
        this.similarityCalculationService = similarityCalculationService;
        this.plagiarismDetectionService = plagiarismDetectionService; // <-- GÁN BIẾN MỚI
    }

    /**
     * ❌ BỎ @Transactional ở đây để tránh rollback toàn bộ khi 1 snippet lỗi.
     * Mỗi snippet sẽ có 1 transaction riêng biệt nhờ TransactionTemplate.
     */
    @Scheduled(fixedDelay = 5000)
    public void processPendingSnippets() {
        List<CodeSnippet> pendingSnippets = snippetRepo.findByStatus(SnippetStatus.pending);

        if (pendingSnippets.isEmpty()) {
            return;
        }

        log.info("Processing {} pending snippets...", pendingSnippets.size());

        Set<String> processedAssignmentIds = new HashSet<>();

        for (CodeSnippet snippet : pendingSnippets) {
            // ✅ MỖI SNIPPET LÀ 1 TRANSACTION RIÊNG BIỆT
            try {
                Boolean isSuccess = transactionTemplate.execute(status -> {
                    return processSingleSnippet(snippet);
                });

                if (Boolean.TRUE.equals(isSuccess) && snippet.getAssignmentId() != null) {
                    processedAssignmentIds.add(snippet.getAssignmentId());
                }
            } catch (Exception e) {
                log.error("❌ Transaction failed for snippet ID: {}. Error: {}",
                        snippet.getCodeId(), e.getMessage(), e);
                try {
                    // 🔥 FIX LỖI INFINITE LOOP & UNEXPECTED ROLLBACK 🔥
                    // Transaction cũ đã bị chết (rolled back / rollback-only). Ta BẮT BUỘC phải mở 1 transaction MỚI
                    // để có thể lưu trạng thái "failed" xuống DB, giúp scheduler không nhặt lại snippet này vô hạn.
                    transactionTemplate.execute(status -> {
                        snippet.setStatus(SnippetStatus.failed);
                        snippet.setProcessingNotes("Transaction Error: " + e.getMessage());
                        snippetRepo.save(snippet);
                        return null;
                    });
                } catch (Exception ex) {
                    log.error("Failed to update snippet status in new transaction: {}", ex.getMessage());
                }
            }
        }

        if (!processedAssignmentIds.isEmpty()) {
            log.info("🚀 Starting Token Clone Detection for {} affected assignments...", processedAssignmentIds.size());
            for (String assignmentId : processedAssignmentIds) {
                try {
                    detectTokenClonesUseCase.executeForAssignment(assignmentId);
                } catch (Exception e) {
                    log.error("❌ Error running Token Clone Detection for assignment {}: {}", assignmentId, e.getMessage(), e);
                }
            }
        }
    }

    private boolean processSingleSnippet(CodeSnippet snippet) {
        // 🔥 ĐÃ BỎ TRY-CATCH Ở ĐÂY 🔥
        // Lý do: Nếu bắt exception ở đây và cố gắng snippetRepo.save(),
        // transaction hiện tại đã bị đánh dấu "rollback-only" bởi @Transactional của AstProcessingService.
        // Việc save sẽ làm nhiễm độc transaction và ném ra UnexpectedRollbackException.
        // Hãy để exception bubble-up ra ngoài để transactionTemplate tự động rollback sạch sẽ.

        log.info("Processing snippet ID: {} | File: {}",
                snippet.getCodeId(), snippet.getFileName());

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

        // 🎯 GENERATE AND SAVE FINGERPRINTS (Đã sửa lỗi JSON)
        generateAndSaveFingerprints(snippet);

        // 🌟 GENERATE AND SAVE AST
        astProcessingService.processAndSaveAst(snippet);

        // 🆕 CẬP NHẬT TOKENS CHO SNIPPET (Tự động quản lý version, frequency, stop words)
        updateTokensForSnippet(snippet);

        snippet.setStatus(SnippetStatus.processed);
        snippet.setProcessingNotes("Processed. Algo: " + snippet.getAlgorithmName());
        snippetRepo.save(snippet);

        // 🆕 THÊM MỚI: Gọi PlagiarismDetectionService để phát hiện đạo văn chi tiết
        if (snippet.getAssignmentId() != null) {
            List<CodeSnippet> referenceSnippets = snippetRepo.findByAssignmentId(snippet.getAssignmentId());
            plagiarismDetectionService.detectPlagiarism(snippet.getNormalizedContent(), referenceSnippets);
        }

        // 🆕 THÊM MỚI: Tự động so sánh snippet này với các snippet khác trong cùng Assignment để lưu kết quả đạo văn
        compareWithOtherSnippetsInAssignment(snippet, metrics);

        log.info("Done snippet ID: {} | Algo: {}",
                snippet.getCodeId(), snippet.getAlgorithmName());

        return true;
    }

    /**
     * Cơ chế 2 lớp để xác định Base File
     */
    private boolean isBaseFile(CodeSnippet snippet) {
        if (snippet == null) return false;

        String name = snippet.getStudentName();
        if (name != null && !name.trim().isEmpty()) {
            String lowerName = name.toLowerCase().trim();
            if (lowerName.contains("base") || lowerName.contains("base code") ||
                    lowerName.contains("bài mẫu") || lowerName.contains("bai mau") ||
                    lowerName.contains("code giảng viên") || lowerName.contains("giảng viên") ||
                    lowerName.contains("mau") || lowerName.contains("gv") ||
                    lowerName.contains("teacher") || lowerName.contains("instructor") ||
                    lowerName.contains("sample") || lowerName.contains("template") ||
                    lowerName.contains("đáp án") || lowerName.contains("dap an")) {
                log.debug("Snippet {} identified as BASE via studentName keyword.", snippet.getCodeId());
                return true;
            }
        }

        String fileName = snippet.getFileName();
        if (fileName != null) {
            String lowerFileName = fileName.toLowerCase();
            if (lowerFileName.contains("base") || lowerFileName.contains("mau") ||
                    lowerFileName.contains("sample") || lowerFileName.contains("template") ||
                    lowerFileName.contains("gv_") || lowerFileName.contains("giang_vien") ||
                    lowerFileName.contains("reference") || lowerFileName.contains("dap_an")) {
                log.debug("Snippet {} identified as BASE via fileName keyword.", snippet.getCodeId());
                return true;
            }
        }

        log.info("Heuristics inconclusive for snippet {}. Triggering AI Base File Detection...", snippet.getCodeId());
        return detectBaseFileWithAI(snippet.getNormalizedContent(), snippet.getCodeId());
    }

    private boolean detectBaseFileWithAI(String content, Integer snippetId) {
        try {
            String prompt = "Phân tích đoạn code sau. Đây có phải là code mẫu, bài giải chuẩn của giảng viên, hay template không? " +
                    "Hãy tìm các dấu hiệu như comment 'code mẫu', 'bài giải', 'đáp án', hoặc cấu trúc boilerplate chuẩn hoàn chỉnh. " +
                    "Nếu là code mẫu của giảng viên, trả lời duy nhất: 'BASE'. Nếu là bài làm của sinh viên, trả lời duy nhất: 'STUDENT'.";

            String aiResponse = baseFileDetectionService.detectBaseFile(content, prompt);

            boolean isBase = "BASE".equalsIgnoreCase(aiResponse.trim());
            log.info("AI Base File Detection for snippet {}: Result = {} (Response: '{}')",
                    snippetId, isBase ? "BASE" : "STUDENT", aiResponse.trim());

            return isBase;
        } catch (Exception e) {
            log.error("AI Base File Detection failed for snippet {}. Defaulting to STUDENT. Error: {}",
                    snippetId, e.getMessage());
            return false;
        }
    }

    // ============================================================
    // 🎯 HELPER METHODS ĐỂ CONVERT SANG JSON HỢP LỆ CHO MYSQL
    // ============================================================

    /**
     * Convert một giá trị string thành JSON array string hợp lệ.
     * Ví dụ: "abc123" → "[\"abc123\"]"
     *        "1,5,12" → "[\"1\",\"5\",\"12\"]"
     *
     * Cần thiết vì cột kgram_hashes, snippet_ids, positions trong DB là kiểu JSON.
     */
    private String toJsonArrayString(String value) {
        if (value == null || value.isEmpty()) {
            return "[]";
        }
        // Nếu value đã là comma-separated, split ra thành array
        if (value.contains(",")) {
            String[] parts = value.split(",");
            return Arrays.stream(parts)
                    .map(String::trim)
                    .filter(s -> !s.isEmpty())
                    .map(s -> "\"" + escapeJson(s) + "\"")
                    .collect(Collectors.joining(",", "[", "]"));
        }
        // Ngược lại, wrap thành array 1 phần tử
        return "[\"" + escapeJson(value) + "\"]";
    }

    /**
     * Convert một List string thành JSON array string.
     */
    private String toJsonArrayString(List<String> values) {
        if (values == null || values.isEmpty()) {
            return "[]";
        }
        return values.stream()
                .filter(Objects::nonNull)
                .map(s -> "\"" + escapeJson(s) + "\"")
                .collect(Collectors.joining(",", "[", "]"));
    }

    /**
     * Escape các ký tự đặc biệt trong JSON string.
     */
    private String escapeJson(String value) {
        if (value == null) return "";
        return value.replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\n", "\\n")
                .replace("\r", "\\r")
                .replace("\t", "\\t");
    }

    /**
     * Generates Winnowing fingerprints and persists them to KgramIndex, NgramData, and FingerprintIndex.
     * ✅ ĐÃ SỬA: Wrap các giá trị thành JSON hợp lệ trước khi lưu vào các cột JSON của MySQL.
     */
    private void generateAndSaveFingerprints(CodeSnippet snippet) {
        long startTime = System.currentTimeMillis();

        List<WinnowingService.Fingerprint> fingerprints =
                winnowingService.generateFingerprints(snippet.getNormalizedContent());

        if (fingerprints.isEmpty()) {
            log.warn("⚠️ No fingerprints generated for snippet ID: {}. Skipping save.", snippet.getCodeId());
            return;
        }

        Map<Long, List<WinnowingService.Fingerprint>> grouped = new LinkedHashMap<>();
        for (WinnowingService.Fingerprint fp : fingerprints) {
            grouped.computeIfAbsent(fp.hash(), k -> new ArrayList<>()).add(fp);
        }

        LocalDateTime now = LocalDateTime.now();
        boolean isBase = isBaseFile(snippet);

        List<KgramIndex> kgramIndices = new ArrayList<>();
        List<NgramData> ngramDataList = new ArrayList<>();
        List<FingerprintIndex> fingerprintIndexList = new ArrayList<>();

        for (Map.Entry<Long, List<WinnowingService.Fingerprint>> entry : grouped.entrySet()) {
            List<WinnowingService.Fingerprint> occurrences = entry.getValue();
            long hashLong = entry.getKey();
            String hashHex = Long.toHexString(hashLong);

            StringBuilder positionsBuilder = new StringBuilder();
            for (int i = 0; i < occurrences.size(); i++) {
                if (i > 0) positionsBuilder.append(',');
                positionsBuilder.append(occurrences.get(i).lineNumber());
            }
            String positionsStr = positionsBuilder.toString();

            // 1. Lưu vào KgramIndex (Giữ nguyên logic cũ - các cột này là VARCHAR)
            KgramIndex kgramIndex = new KgramIndex();
            kgramIndex.setCodeSnippet(snippet);
            kgramIndex.setKgramHash(hashHex);
            kgramIndex.setKgramValue(hashHex);
            kgramIndex.setKgramSize(30);
            kgramIndex.setPositions(positionsStr);
            kgramIndex.setTokenSequence(hashHex);
            kgramIndex.setCreatedAt(now);
            kgramIndices.add(kgramIndex);

            // 2. Lưu vào NgramData (Giữ nguyên logic cũ - các cột này là VARCHAR/TEXT)
            NgramData ngramData = new NgramData();
            ngramData.setCodeSnippet(snippet);
            ngramData.setNgramValue(hashHex);
            ngramData.setNgramSize(30);
            ngramData.setFrequency(occurrences.size());
            ngramData.setWordFrequency(BigDecimal.valueOf(occurrences.size()));
            ngramData.setPositions(positionsStr);
            ngramData.setNgramHash(hashHex);
            ngramData.setCreatedAt(now);
            ngramDataList.add(ngramData);

            // 3. ✅ LƯU VÀO FingerprintIndex - ĐÃ SỬA ĐỂ TƯƠNG THÍCH JSON COLUMN
            FingerprintIndex fingerprintIndex = new FingerprintIndex();
            fingerprintIndex.setFingerprintHash(hashHex);

            // 🎯 QUAN TRỌNG: Wrap thành JSON array hợp lệ cho các cột JSON của MySQL
            fingerprintIndex.setKgramHashes(toJsonArrayString(hashHex));           // ["abc123"]
            fingerprintIndex.setSnippetIds(toJsonArrayString(snippet.getCodeId().toString())); // ["6"]
            fingerprintIndex.setPositions(toJsonArrayString(positionsStr));       // ["1","5","12"]

            fingerprintIndex.setIsBaseFile(isBase);
            fingerprintIndex.setFingerprintWeight(isBase ? new BigDecimal("1.5") : BigDecimal.ONE);
            fingerprintIndex.setCreatedAt(now);
            fingerprintIndexList.add(fingerprintIndex);
        }

        // ✅ SAVE TỪNG BẢNG VỚI TRY-CATCH RIÊNG ĐỂ DEBUG DỄ DÀNG
        try {
            if (!kgramIndices.isEmpty()) {
                List<KgramIndex> savedKgrams = kgramIndexRepo.saveAll(kgramIndices);
                log.info("✅ Saved {} KgramIndex entries for snippet ID: {}",
                        savedKgrams.size(), snippet.getCodeId());
            }
        } catch (Exception e) {
            log.error("❌ FAILED to save KgramIndex for snippet ID: {}. Error: {}",
                    snippet.getCodeId(), e.getMessage(), e);
            throw e;
        }

        try {
            if (!ngramDataList.isEmpty()) {
                List<NgramData> savedNgrams = ngramDataRepository.saveAll(ngramDataList);
                log.info("✅ Saved {} NgramData entries for snippet ID: {}",
                        savedNgrams.size(), snippet.getCodeId());
            }
        } catch (Exception e) {
            log.error("❌ FAILED to save NgramData for snippet ID: {}. Error: {}",
                    snippet.getCodeId(), e.getMessage(), e);
            throw e;
        }

        try {
            if (!fingerprintIndexList.isEmpty()) {
                List<FingerprintIndex> savedFps = fingerprintIndexRepository.saveAll(fingerprintIndexList);
                log.info("✅ Saved {} FingerprintIndex entries for snippet ID: {} (isBase: {})",
                        savedFps.size(), snippet.getCodeId(), isBase);
            }
        } catch (Exception e) {
            log.error("❌ FAILED to save FingerprintIndex for snippet ID: {}. Error: {}",
                    snippet.getCodeId(), e.getMessage(), e);
            throw e;
        }

        long endTime = System.currentTimeMillis();
        log.info("🎉 Completed fingerprint save for snippet ID: {} in {} ms",
                snippet.getCodeId(), (endTime - startTime));
    }

    private CodeFeatureMetrics calculateMetrics(String code, String language) {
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

    // ============================================================
    // 🆕 TOKEN UPDATE HELPER METHODS (ĐƯỢC THÊM VÀO)
    // ============================================================

    private void updateTokensForSnippet(CodeSnippet snippet) {
        if (snippet == null || snippet.getNormalizedContent() == null || snippet.getNormalizedContent().trim().isEmpty()) {
            log.warn("Cannot update tokens: snippet or normalizedContent is null/empty");
            return;
        }

        Integer codeId = snippet.getCodeId();
        String sourceCode = snippet.getNormalizedContent();

        // 1. Lấy version hiện tại cao nhất
        Integer currentMaxVersion = tokenRepository.findMaxTokenVersionByCodeSnippetId(codeId);
        int newTokenVersion = (currentMaxVersion == null ? 0 : currentMaxVersion) + 1;

        // 2. Gọi Lexer
        List<CodeSnippetToken> rawTokens = codeLexerService.tokenize(sourceCode);
        int totalTokenCount = rawTokens.size();

        // 3. Tính toán tần suất
        Map<String, Integer> tokenFrequency = calculateTokenFrequency(rawTokens);

        // 4. Làm giàu thông tin (Enrichment)
        for (int i = 0; i < totalTokenCount; i++) {
            CodeSnippetToken token = rawTokens.get(i);
            token.setTokenPosition(i);
            token.setTotalTokenCount(totalTokenCount);
            token.setTokenVersion(newTokenVersion);

            String key = token.getTokenType() + ":" + token.getTokenData();
            token.setTokenCount(tokenFrequency.get(key));
            token.setIsStopWord(isStopWord(token));
        }

        // 5. Xóa dữ liệu cũ và lưu dữ liệu mới
        tokenRepository.deleteByCodeSnippetId(codeId);

        for (CodeSnippetToken token : rawTokens) {
            token.setCodeSnippet(snippet);
        }

        tokenRepository.saveAll(rawTokens);

        log.info("Updated tokens for codeId: {}. New version: {}, Total tokens: {}",
                codeId, newTokenVersion, totalTokenCount);
    }

    private Map<String, Integer> calculateTokenFrequency(List<CodeSnippetToken> tokens) {
        Map<String, Integer> frequency = new HashMap<>();
        for (CodeSnippetToken token : tokens) {
            String key = token.getTokenType() + ":" + token.getTokenData();
            frequency.put(key, frequency.getOrDefault(key, 0) + 1);
        }
        return frequency;
    }

    private boolean isStopWord(CodeSnippetToken token) {
        Set<String> STOP_WORDS = Set.of(
                "int", "void", "char", "float", "double", "long", "short", "unsigned", "signed",
                "const", "static", "auto", "register", "extern", "volatile", "return", "if", "else",
                "{", "}", "(", ")", "[", "]", ";", ",", ":", "::"
        );
        return STOP_WORDS.contains(token.getTokenData()) ||
                token.getTokenType().equals("SEMICOLON") ||
                token.getTokenType().equals("LBRACE") ||
                token.getTokenType().equals("RBRACE") ||
                token.getTokenType().equals("LPAREN") ||
                token.getTokenType().equals("RPAREN");
    }

    // ============================================================
    // 🆕 THÊM MỚI: LOGIC SO SÁNH VÀ LƯU KẾT QUẢ ĐẠO VĂN (SIMILARITY RESULT)
    // ============================================================

    /**
     * So sánh snippet vừa xử lý với các snippet đã xử lý trước đó trong cùng một Assignment
     * và lưu kết quả vào bảng SimilarityResult thông qua SimilarityCalculationService.
     */
    private void compareWithOtherSnippetsInAssignment(CodeSnippet currentSnippet, CodeFeatureMetrics currentMetrics) {
        if (currentSnippet.getAssignmentId() == null) {
            log.debug("Snippet {} has no assignmentId, skipping similarity comparison.", currentSnippet.getCodeId());
            return;
        }

        try {
            // Lấy danh sách các snippet đã được xử lý (processed)
            List<CodeSnippet> allProcessedSnippets = snippetRepo.findByStatus(SnippetStatus.processed);

            BigDecimal threshold = new BigDecimal("0.70"); // Ngưỡng phát hiện đạo văn (70%)

            for (CodeSnippet otherSnippet : allProcessedSnippets) {
                // Chỉ so sánh các snippet trong CÙNG assignment và KHÁC snippet hiện tại
                if (!currentSnippet.getAssignmentId().equals(otherSnippet.getAssignmentId())) {
                    continue;
                }
                if (otherSnippet.getCodeId().equals(currentSnippet.getCodeId())) {
                    continue;
                }

                try {
                    // Lấy metrics của snippet kia (Hàm helper chống lỗi compile nếu Repository trả về Optional hoặc Entity)
                    CodeFeatureMetrics otherMetrics = getMetricsForSnippet(otherSnippet.getCodeId());

                    if (otherMetrics == null) {
                        log.warn("Metrics not found for snippet {}, skipping comparison.", otherSnippet.getCodeId());
                        continue;
                    }

                    // Gọi service để tính toán và LƯU KẾT QUẢ VÀO DB
                    similarityCalculationService.calculateAndSave(
                            currentSnippet, currentMetrics,
                            otherSnippet, otherMetrics,
                            MethodType.COMPOSITE,
                            threshold
                    );
                } catch (Exception e) {
                    log.error("❌ Error comparing snippet {} with {}: {}",
                            currentSnippet.getCodeId(), otherSnippet.getCodeId(), e.getMessage(), e);
                }
            }
        } catch (Exception e) {
            log.error("❌ Error fetching processed snippets for assignment {}: {}",
                    currentSnippet.getAssignmentId(), e.getMessage(), e);
        }
    }

    /**
     * Helper method an toàn để lấy CodeFeatureMetrics,
     * tương thích dù Repository trả về Optional<CodeFeatureMetrics> hay CodeFeatureMetrics trực tiếp.
     */
    private CodeFeatureMetrics getMetricsForSnippet(Integer codeId) {
        try {
            Object result = metricsRepo.findByCodeSnippetId(codeId);
            if (result instanceof java.util.Optional) {
                return (CodeFeatureMetrics) ((java.util.Optional<?>) result).orElse(null);
            } else if (result instanceof CodeFeatureMetrics) {
                return (CodeFeatureMetrics) result;
            }
        } catch (Exception e) {
            log.warn("Failed to get metrics for snippet {}", codeId);
        }
        return null;
    }
}