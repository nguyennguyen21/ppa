package makko.dev.application.usecase.snippet;

import makko.dev.application.service.ai.AlgorithmDetectionService;
import makko.dev.application.service.ast.AstProcessingService;
import makko.dev.application.service.detection.PlagiarismDetectionService;
import makko.dev.application.service.detection.base.BaseFileDetectionService;
import makko.dev.application.service.lexer.CodeLexerService;
import makko.dev.application.service.similarity.SimilarityCalculationService;
import makko.dev.application.service.similarity.WinnowingService;
import makko.dev.application.usecase.plagiarism.DetectTokenClonesUseCase;
import makko.dev.domain.entity.CodeAdvancedMetrics;
import makko.dev.domain.entity.CodeFeatureMetrics;
import makko.dev.domain.entity.CodeSnippet;
import makko.dev.domain.entity.CodeSnippetToken;
import makko.dev.domain.entity.FingerprintIndex;
import makko.dev.domain.entity.KgramIndex;
import makko.dev.domain.entity.NgramData;
import makko.dev.domain.enums.MethodType;
import makko.dev.domain.enums.SnippetStatus;
import makko.dev.domain.repository.CodeAdvancedMetricsRepository;
import makko.dev.domain.repository.CodeFeatureMetricsRepository;
import makko.dev.domain.repository.CodeSnippetRepository;
import makko.dev.domain.repository.CodeSnippetTokenRepository;
import makko.dev.domain.repository.FingerprintIndexRepository;
import makko.dev.domain.repository.KgramIndexRepository;
import makko.dev.domain.repository.KgramRepository;
import makko.dev.domain.repository.NgramDataRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Use case xá»­ lÃ½ cÃ¡c Ä‘oáº¡n mÃ£ nguá»“n Ä‘ang á»Ÿ tráº¡ng thÃ¡i {@code pending}.
 *
 * <p>Luá»“ng xá»­ lÃ½ chÃ­nh cá»§a má»™t snippet:</p>
 * <ol>
 *     <li>Nháº­n diá»‡n thuáº­t toÃ¡n (AI) náº¿u chÆ°a cÃ³.</li>
 *     <li>TÃ­nh cÃ¡c Ä‘áº·c trÆ°ng thá»‘ng kÃª ({@link CodeFeatureMetrics}).</li>
 *     <li>Sinh vÃ  lÆ°u Winnowing fingerprint (KgramIndex / NgramData / FingerprintIndex).</li>
 *     <li>PhÃ¢n tÃ­ch vÃ  lÆ°u AST.</li>
 *     <li>Token hÃ³a vÃ  lÆ°u token phiÃªn báº£n má»›i nháº¥t.</li>
 *     <li>Cháº¡y phÃ¡t hiá»‡n Ä‘áº¡o vÄƒn chi tiáº¿t vÃ  so sÃ¡nh vá»›i cÃ¡c snippet cÃ¹ng assignment.</li>
 * </ol>
 *
 * <p><b>Tá»‘i Æ°u:</b> má»—i snippet Ä‘Æ°á»£c xá»­ lÃ½ trong má»™t transaction riÃªng; cÃ¡c táº­p keyword/stop-word
 * Ä‘Æ°á»£c khá»Ÿi táº¡o má»™t láº§n; cÃ¡c truy váº¥n theo assignment Ä‘Æ°á»£c thu háº¹p thay vÃ¬ táº£i toÃ n bá»™ snippet
 * Ä‘Ã£ xá»­ lÃ½; viá»‡c táº¡o JSON vÃ  Ä‘áº¿m kÃ½ tá»± Ä‘Æ°á»£c thá»±c hiá»‡n trá»±c tiáº¿p trÃªn {@link StringBuilder}/vÃ²ng láº·p
 * Ä‘á»ƒ giáº£m cáº¥p phÃ¡t bá»™ nhá»›.</p>
 */
@Service
public class ProcessCodeSnippetUseCase {

    private static final Logger log = LoggerFactory.getLogger(ProcessCodeSnippetUseCase.class);

    /** Äáº£m báº£o viá»‡c backfill advanced metrics cho dá»¯ liá»‡u cÅ© chá»‰ cháº¡y má»™t láº§n má»—i tiáº¿n trÃ¬nh. */
    private final AtomicBoolean advancedMetricsBackfillStarted = new AtomicBoolean(false);

    // =====================================================================
    // Háº°NG Sá» Cáº¤U HÃŒNH
    // =====================================================================

    private static final String PENDING_ALGORITHM = "pending_detection";
    private static final String UNKNOWN_ALGORITHM = "Unknown";
    private static final String FEATURE_VERSION = "1.0.0-winnowing";

    private static final BigDecimal SIMILARITY_THRESHOLD = new BigDecimal("0.70");
    private static final BigDecimal BASE_FILE_WEIGHT = new BigDecimal("1.5");
    private static final BigDecimal INDENTATION_CONSISTENCY = BigDecimal.valueOf(0.85);

    private static final int KGRAM_SIZE = 30;
    private static final int PARAMETERS_PER_FUNCTION = 2;
    private static final long SCHEDULER_DELAY_MS = 5_000L;

    private static final String KGRAM_INDEX_TABLE = "KgramIndex";
    private static final String NGRAM_DATA_TABLE = "NgramData";
    private static final String FINGERPRINT_INDEX_TABLE = "FingerprintIndex";

    private static final String BASE_FILE_PROMPT =
            "PhÃ¢n tÃ­ch Ä‘oáº¡n code sau. ÄÃ¢y cÃ³ pháº£i lÃ  code máº«u, bÃ i giáº£i chuáº©n cá»§a giáº£ng viÃªn, hay template khÃ´ng? " +
            "HÃ£y tÃ¬m cÃ¡c dáº¥u hiá»‡u nhÆ° comment 'code máº«u', 'bÃ i giáº£i', 'Ä‘Ã¡p Ã¡n', hoáº·c cáº¥u trÃºc boilerplate chuáº©n hoÃ n chá»‰nh. " +
            "Náº¿u lÃ  code máº«u cá»§a giáº£ng viÃªn, tráº£ lá»i duy nháº¥t: 'BASE'. Náº¿u lÃ  bÃ i lÃ m cá»§a sinh viÃªn, tráº£ lá»i duy nháº¥t: 'STUDENT'.";

    // =====================================================================
    // REGEX DÃ™NG CHUNG (compile má»™t láº§n)
    // =====================================================================

    private static final Pattern LINE_SEPARATOR = Pattern.compile("\\r?\\n");
    private static final Pattern COMMENT_LINE_PATTERN = Pattern.compile("^\\s*(//|/\\*|\\*|#)", Pattern.MULTILINE);
    private static final Pattern FUNCTION_PATTERN = Pattern.compile(
            "(?i)\\b(public|private|protected|static|def|func|void|int|string|double|float|char|bool|auto)\\s+\\w+\\s*\\([^)]*\\)\\s*\\{?");
    private static final Pattern LOOP_PATTERN = Pattern.compile("(?i)\\b(for|while|do)\\b");
    private static final Pattern CONDITIONAL_PATTERN = Pattern.compile("(?i)\\b(if|else|switch|case|elif)\\b");
    private static final Pattern RETURN_PATTERN = Pattern.compile("(?i)\\breturn\\b");
    private static final Pattern CLASS_PATTERN = Pattern.compile("(?i)\\b(class|interface|enum|struct|trait)\\b");
    private static final Pattern IDENTIFIER_PATTERN = Pattern.compile("\\b[a-zA-Z_]\\w*\\b");
    private static final Pattern CAMEL_CASE_PATTERN = Pattern.compile("^[a-z][a-zA-Z0-9]*$");
    private static final Pattern PASCAL_CASE_PATTERN = Pattern.compile("^[A-Z][a-zA-Z0-9]*$");
    private static final Pattern UPPER_SNAKE_CASE_PATTERN = Pattern.compile("^[A-Z_][A-Z0-9_]*$");

    // --- Pattern phá»¥c vá»¥ advanced metrics ---
    /** Bá» comment vÃ  literal Ä‘á»ƒ trÃ¡nh Ä‘áº¿m sai toÃ¡n háº¡ng/toÃ¡n tá»­ Halstead. */
    private static final Pattern STRING_OR_COMMENT_PATTERN = Pattern.compile(
            "//[^\\n]*|/\\*.*?\\*/|\"(?:\\\\.|[^\\\\\"])*\"|'(?:\\\\.|[^\\\\'])*'",
            Pattern.DOTALL);
    /** ToÃ¡n tá»­ Halstead (Æ°u tiÃªn toÃ¡n tá»­ nhiá»u kÃ½ tá»± trÆ°á»›c). */
    private static final Pattern HALSTEAD_OPERATOR_PATTERN = Pattern.compile(
            "==|!=|<=|>=|&&|\\|\\||\\+\\+|--|\\+=|-=|\\*=|/=|%=|<<=|>>=|<<|>>|->|::|=>|\\?\\?"
                    + "|[+\\-*/%=<>!&|^~?:;,.(){}\\[\\]]");
    /** ToÃ¡n háº¡ng Halstead: identifier hoáº·c sá»‘. */
    private static final Pattern HALSTEAD_OPERAND_PATTERN = Pattern.compile(
            "\\b[A-Za-z_]\\w*\\b|\\b\\d+(?:\\.\\d+)?\\b");
    /** Cáº¥u trÃºc Ä‘iá»u khiá»ƒn dÃ¹ng cho cognitive complexity. */
    private static final Pattern COGNITIVE_CONTROL_PATTERN = Pattern.compile(
            "^(?:if|for|while|switch|catch|do)\\b");
    private static final Pattern COGNITIVE_ELSE_PATTERN = Pattern.compile("^(?:else|elif)\\b");
    /** Sá»‘ "magic" (sá»‘ cÃ³ tá»« 2 chá»¯ sá»‘ trá»Ÿ lÃªn) dÃ¹ng cho code smell. */
    private static final Pattern MAGIC_NUMBER_PATTERN = Pattern.compile("\\b\\d{2,}\\b");

    private static final BigDecimal MAX_HALSTEAD_VALUE = new BigDecimal("99999999.99");
    private static final BigDecimal MAX_SMELL_FUNCTION_LENGTH = BigDecimal.valueOf(30);
    private static final BigDecimal MAX_SMELL_LINE_LENGTH = BigDecimal.valueOf(120);
    private static final BigDecimal MIN_SMELL_COMMENT_RATIO = new BigDecimal("0.05");
    private static final BigDecimal MAX_SMELL_DUPLICATION_RATIO = new BigDecimal("0.10");
    private static final BigDecimal MAX_SMELL_HALSTEAD_DIFFICULTY = BigDecimal.valueOf(20);

    // =====================================================================
    // Táº¬P Tá»ª KHÃ“A / STOP-WORD DÃ™NG CHUNG
    // =====================================================================

    private static final Set<String> COMMON_KEYWORDS = Set.of(
            "if", "else", "for", "while", "do", "switch", "case", "return",
            "class", "interface", "public", "private", "protected", "static",
            "void", "int", "string", "double", "float", "char", "bool", "true", "false", "null",
            "def", "func", "auto", "struct", "trait", "enum"
    );

    private static final Set<String> PYTHON_KEYWORDS = Set.of(
            "import", "from", "as", "try", "except", "finally", "with", "yield", "lambda"
    );

    private static final Set<String> JAVA_CSHARP_KEYWORDS = Set.of(
            "new", "this", "super", "extends", "implements", "try", "catch", "finally", "throw", "throws"
    );

    private static final Set<String> CPP_KEYWORDS = Set.of(
            "std", "cout", "cin", "cerr", "clog", "endl", "vector", "string",
            "map", "set", "list", "queue", "stack", "deque", "array", "pair",
            "tuple", "namespace", "using", "include", "template", "typename",
            "nullptr", "new", "delete", "operator", "friend", "virtual",
            "override", "const", "constexpr", "auto", "decltype", "sizeof",
            "typeid", "try", "catch", "throw", "NULL", "iostream", "fstream",
            "algorithm", "utility", "memory", "cstdio", "cstdlib", "cmath",
            "class", "struct", "public", "private", "protected"
    );

    private static final Set<String> STOP_WORDS = Set.of(
            "int", "void", "char", "float", "double", "long", "short", "unsigned", "signed",
            "const", "static", "auto", "register", "extern", "volatile", "return", "if", "else",
            "{", "}", "(", ")", "[", "]", ";", ",", ":", "::"
    );

    private static final Set<String> STOP_WORD_TOKEN_TYPES = Set.of(
            "SEMICOLON", "LBRACE", "RBRACE", "LPAREN", "RPAREN"
    );

    // =====================================================================
    // HEURISTIC NHáº¬N DIá»†N BASE FILE
    // =====================================================================

    private static final List<String> BASE_FILE_STUDENT_KEYWORDS = List.of(
            "base", "base code", "bÃ i máº«u", "bai mau", "code giáº£ng viÃªn", "giáº£ng viÃªn",
            "mau", "gv", "teacher", "instructor", "sample", "template", "Ä‘Ã¡p Ã¡n", "dap an"
    );

    private static final List<String> BASE_FILE_NAME_KEYWORDS = List.of(
            "base", "mau", "sample", "template", "gv_", "giang_vien", "reference", "dap_an"
    );

    // =====================================================================
    // DEPENDENCIES
    // =====================================================================

    private final CodeSnippetRepository snippetRepo;
    private final CodeFeatureMetricsRepository metricsRepo;
    private final CodeAdvancedMetricsRepository advancedMetricsRepo;
    private final KgramIndexRepository kgramIndexRepo;
    private final KgramRepository kgramRepository;
    private final NgramDataRepository ngramDataRepository;
    private final FingerprintIndexRepository fingerprintIndexRepository;
    private final AlgorithmDetectionService algorithmDetectionService;
    private final WinnowingService winnowingService;
    private final AstProcessingService astProcessingService;
    private final DetectTokenClonesUseCase detectTokenClonesUseCase;
    private final BaseFileDetectionService baseFileDetectionService;
    private final TransactionTemplate transactionTemplate;
    private final CodeLexerService codeLexerService;
    private final CodeSnippetTokenRepository tokenRepository;
    private final SimilarityCalculationService similarityCalculationService;
    private final PlagiarismDetectionService plagiarismDetectionService;

    public ProcessCodeSnippetUseCase(CodeSnippetRepository snippetRepo,
                                     CodeFeatureMetricsRepository metricsRepo,
                                     CodeAdvancedMetricsRepository advancedMetricsRepo,
                                     KgramIndexRepository kgramIndexRepo,
                                     KgramRepository kgramRepository,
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
                                     PlagiarismDetectionService plagiarismDetectionService) {
        this.snippetRepo = snippetRepo;
        this.metricsRepo = metricsRepo;
        this.advancedMetricsRepo = advancedMetricsRepo;
        this.kgramIndexRepo = kgramIndexRepo;
        this.kgramRepository = kgramRepository;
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
        this.plagiarismDetectionService = plagiarismDetectionService;
    }

    // =====================================================================
    // ENTRY POINT
    // =====================================================================

    /**
     * QuÃ©t vÃ  xá»­ lÃ½ toÃ n bá»™ snippet Ä‘ang chá».
     *
     * <p>KhÃ´ng Ä‘áº·t {@code @Transactional} á»Ÿ Ä‘Ã¢y Ä‘á»ƒ trÃ¡nh rollback toÃ n bá»™ lÃ´ khi má»™t snippet lá»—i.
     * Má»—i snippet Ä‘Æ°á»£c bá»c trong {@link TransactionTemplate#execute} riÃªng.</p>
     */
    @Scheduled(fixedDelay = SCHEDULER_DELAY_MS)
    public void processPendingSnippets() {
        // Bá»• sung advanced metrics cho cÃ¡c snippet Ä‘Ã£ xá»­ lÃ½ trÆ°á»›c Ä‘Ã¢y nhÆ°ng chÆ°a cÃ³ dá»¯ liá»‡u.
        startAdvancedMetricsBackfillOnce();

        List<CodeSnippet> pendingSnippets = findByStatusInTransaction(SnippetStatus.pending);
        if (pendingSnippets.isEmpty()) {
            return;
        }

        log.info("Processing {} pending snippets...", pendingSnippets.size());

        Set<String> processedAssignmentIds = new LinkedHashSet<>();

        for (CodeSnippet snippet : pendingSnippets) {
            try {
                Boolean success = transactionTemplate.execute(status -> processSingleSnippet(snippet));
                if (Boolean.TRUE.equals(success) && snippet.getAssignmentId() != null) {
                    processedAssignmentIds.add(snippet.getAssignmentId());
                }
            } catch (Exception e) {
                log.error("âŒ Transaction failed for snippet ID: {}. Error: {}",
                        snippet.getCodeId(), e.getMessage(), e);
                markSnippetAsFailed(snippet, e);
            }
        }

        runTokenCloneDetection(processedAssignmentIds);
    }

    /**
     * ÄÃ¡nh dáº¥u snippet tháº¥t báº¡i trong má»™t transaction má»›i.
     *
     * <p>Transaction cÅ© cÃ³ thá»ƒ Ä‘Ã£ bá»‹ Ä‘Ã¡nh dáº¥u rollback-only, nÃªn pháº£i má»Ÿ transaction má»›i
     * Ä‘á»ƒ tráº¡ng thÃ¡i {@code failed} thá»±c sá»± Ä‘Æ°á»£c ghi xuá»‘ng DB vÃ  scheduler khÃ´ng nháº·t láº¡i vÃ´ háº¡n.</p>
     */
    private void markSnippetAsFailed(CodeSnippet snippet, Exception cause) {
        try {
            transactionTemplate.execute(status -> {
                snippet.setStatus(SnippetStatus.failed);
                snippet.setProcessingNotes("Transaction Error: " + cause.getMessage());
                snippetRepo.save(snippet);
                return null;
            });
        } catch (Exception ex) {
            log.error("Failed to update snippet status in new transaction: {}", ex.getMessage());
        }
    }

    /**
     * Cháº¡y phÃ¡t hiá»‡n token clone cho cÃ¡c assignment vá»«a cÃ³ snippet Ä‘Æ°á»£c xá»­ lÃ½ thÃ nh cÃ´ng.
     */
    private void runTokenCloneDetection(Set<String> assignmentIds) {
        if (assignmentIds.isEmpty()) {
            return;
        }

        log.info("ðŸš€ Starting Token Clone Detection for {} affected assignments...", assignmentIds.size());
        for (String assignmentId : assignmentIds) {
            try {
                detectTokenClonesUseCase.executeForAssignment(assignmentId);
            } catch (Exception e) {
                log.error("âŒ Error running Token Clone Detection for assignment {}: {}",
                        assignmentId, e.getMessage(), e);
            }
        }
    }

    // =====================================================================
    // BACKFILL ADVANCED METRICS CHO Dá»® LIá»†U CÅ¨
    // =====================================================================

    /**
     * Äá»c snippet theo tráº¡ng thÃ¡i trong má»™t transaction Ä‘á»ƒ mapper cÃ³ thá»ƒ khá»Ÿi táº¡o
     * cÃ¡c association lazy (vÃ­ dá»¥ {@code Actor}) trÆ°á»›c khi session Ä‘Ã³ng.
     */
    private List<CodeSnippet> findByStatusInTransaction(SnippetStatus status) {
        List<CodeSnippet> snippets = transactionTemplate.execute(tx -> snippetRepo.findByStatus(status));
        return snippets == null ? List.of() : snippets;
    }

    /**
     * PhiÃªn báº£n phÃ¢n trang cá»§a {@link #findByStatusInTransaction(SnippetStatus)}.
     */
    private List<CodeSnippet> findByStatusInTransaction(SnippetStatus status, int limit, int offset) {
        List<CodeSnippet> snippets = transactionTemplate.execute(
                tx -> snippetRepo.findByStatus(status, limit, offset));
        return snippets == null ? List.of() : snippets;
    }

    /**
     * Cháº¡y backfill má»™t láº§n duy nháº¥t (theo tiáº¿n trÃ¬nh) trÃªn má»™t luá»“ng ná»n Ä‘á»ƒ khÃ´ng
     * lÃ m cháº­m viá»‡c xá»­ lÃ½ snippet má»›i.
     */
    private void startAdvancedMetricsBackfillOnce() {
        if (!advancedMetricsBackfillStarted.compareAndSet(false, true)) {
            return;
        }

        CompletableFuture.runAsync(() -> {
            try {
                backfillAdvancedMetricsForProcessedSnippets();
            } catch (Exception e) {
                log.error("âŒ Advanced metrics backfill failed: {}", e.getMessage(), e);
            }
        });
    }

    /**
     * QuÃ©t cÃ¡c snippet Ä‘Ã£ á»Ÿ tráº¡ng thÃ¡i {@code processed} nhÆ°ng chÆ°a cÃ³ báº£n ghi
     * {@code code_advanced_metrics} vÃ  tÃ­nh bá»• sung.
     *
     * <p>Äá»“ng thá»i bá»• sung {@code function_name_length_avg} cho feature metrics cÅ©
     * náº¿u trÆ°á»ng nÃ y cÃ²n {@code null} hoáº·c {@code 0} trong khi snippet cÃ³ hÃ m.</p>
     */
    private void backfillAdvancedMetricsForProcessedSnippets() {
        int updated = 0;
        updated += backfillAdvancedMetricsByStatus(SnippetStatus.processed);
        updated += backfillAdvancedMetricsByStatus(SnippetStatus.failed);

        if (updated > 0) {
            log.info("âœ… Backfilled metrics for {} snippets.", updated);
        }
    }

    /**
     * Backfill theo tá»«ng tráº¡ng thÃ¡i, duyá»‡t cÃ³ phÃ¢n trang Ä‘á»ƒ trÃ¡nh táº£i toÃ n bá»™ báº£ng vÃ o bá»™ nhá»›.
     */
    private int backfillAdvancedMetricsByStatus(SnippetStatus status) {
        final int pageSize = 100;
        int pageIndex = 0;
        int updated = 0;

        while (true) {
            List<CodeSnippet> page = findByStatusInTransaction(
                    status, pageSize, pageIndex * pageSize);
            if (page.isEmpty()) {
                break;
            }

            for (CodeSnippet snippet : page) {
                if (snippet == null || snippet.getCodeId() == null) {
                    continue;
                }
                if (backfillAdvancedMetricsForSnippet(snippet)) {
                    updated++;
                }
            }

            pageIndex++;
            if (page.size() < pageSize) {
                break;
            }
        }

        return updated;
    }

    /**
     * Backfill cho má»™t snippet. Tráº£ vá» {@code true} náº¿u Ä‘Ã£ ghi dá»¯ liá»‡u má»›i.
     *
     * <p>HÃ m xá»­ lÃ½ hai trÆ°á»ng há»£p Ä‘á»™c láº­p:</p>
     * <ul>
     *     <li>Snippet chÆ°a cÃ³ {@code code_advanced_metrics} â†’ tÃ­nh vÃ  lÆ°u toÃ n bá»™.</li>
     *     <li>Feature metrics cÅ© cÃ³ {@code function_name_length_avg} null/0 nhÆ°ng cÃ³ hÃ m
     *         â†’ tÃ­nh láº¡i trÆ°á»ng nÃ y ká»ƒ cáº£ khi advanced metrics Ä‘Ã£ tá»“n táº¡i.</li>
     * </ul>
     */
    private boolean backfillAdvancedMetricsForSnippet(CodeSnippet snippet) {
        try {
            Boolean changed = transactionTemplate.execute(status -> {
                boolean hasAdvancedMetrics = !advancedMetricsRepo
                        .findByCodeSnippetId(snippet.getCodeId())
                        .isEmpty();

                CodeFeatureMetrics featureMetrics = metricsRepo
                        .findByCodeSnippetId(snippet.getCodeId())
                        .orElse(null);

                boolean updated = false;

                if (featureMetrics == null) {
                    if (hasAdvancedMetrics) {
                        return Boolean.FALSE;
                    }
                    featureMetrics = calculateMetrics(
                            snippet.getNormalizedContent(), snippet.getLanguage());
                    featureMetrics.setCodeSnippet(snippet);
                    featureMetrics.setFeatureVersion(FEATURE_VERSION);
                    featureMetrics = metricsRepo.save(featureMetrics);
                    updated = true;
                } else if (needsFunctionNameLength(featureMetrics)) {
                    featureMetrics.setFunctionNameLengthAvg(
                            calculateFunctionNameLengthAvg(snippet.getNormalizedContent()));
                    featureMetrics = metricsRepo.save(featureMetrics);
                    updated = true;
                }

                if (!hasAdvancedMetrics) {
                    calculateAndSaveAdvancedMetrics(snippet, featureMetrics);
                    updated = true;
                }

                return updated;
            });

            return Boolean.TRUE.equals(changed);
        } catch (Exception e) {
            log.warn("Could not backfill advanced metrics for snippet {}: {}",
                    snippet.getCodeId(), e.getMessage());
            return false;
        }
    }

    // =====================================================================
    // Xá»¬ LÃ Má»˜T SNIPPET
    // =====================================================================

    /**
     * Xá»­ lÃ½ toÃ n bá»™ pipeline cho má»™t snippet trong transaction hiá»‡n táº¡i.
     *
     * <p>KhÃ´ng báº¯t exception á»Ÿ Ä‘Ã¢y: náº¿u má»™t bÆ°á»›c lá»—i, exception sáº½ bubble-up Ä‘á»ƒ
     * {@link TransactionTemplate} rollback sáº¡ch sáº½, trÃ¡nh {@code UnexpectedRollbackException}.</p>
     */
    private boolean processSingleSnippet(CodeSnippet snippet) {
        log.info("Processing snippet ID: {} | File: {}", snippet.getCodeId(), snippet.getFileName());

        ensureAlgorithmName(snippet);

        long startTime = System.currentTimeMillis();

        // [FIX REPROCESS] Neu snippet tung duoc xu ly (dang 'failed' hoac bi requeue lai)
        // thi data derived cua lan xu ly truoc con sot lai. Khong don dep se vi pham
        // UNIQUE uq_feature_snippet khi insert moi => transaction bi rollback-only
        // va AST khong duoc luu. Don dep TRUOC KHI tinh lai, giu nguyen logic tinh toan.
        boolean isReprocess = snippet.getCodeId() != null
                && metricsRepo.findByCodeSnippetId(snippet.getCodeId()).isPresent();
        if (isReprocess) {
            Integer codeId = snippet.getCodeId();
            log.info("♻️ Reprocess snippet ID {}: purging stale derived data (metrics, advanced_metrics, kgram_index, ngram_data).", codeId);
            advancedMetricsRepo.deleteByCodeSnippetId(codeId);
            metricsRepo.deleteByCodeSnippetId(codeId);
            kgramIndexRepo.deleteByCodeSnippetId(codeId);
            ngramDataRepository.deleteByCodeSnippetId(codeId);
        }

        CodeFeatureMetrics metrics = calculateMetrics(snippet.getNormalizedContent(), snippet.getLanguage());
        metrics.setCodeSnippet(snippet);
        metrics.setCalculationTimeMs(BigDecimal.valueOf(System.currentTimeMillis() - startTime));
        metrics.setFeatureVersion(FEATURE_VERSION);
        metricsRepo.save(metrics);

        // TÃ­nh vÃ  lÆ°u cÃ¡c chá»‰ sá»‘ nÃ¢ng cao (báº£ng code_advanced_metrics).
        calculateAndSaveAdvancedMetrics(snippet, metrics);

        generateAndSaveFingerprints(snippet);
        astProcessingService.processAndSaveAst(snippet);
        updateTokensForSnippet(snippet);

        snippet.setStatus(SnippetStatus.processed);
        snippet.setProcessingNotes("Processed. Algo: " + snippet.getAlgorithmName());
        snippetRepo.save(snippet);

        runPostProcessingAnalysis(snippet, metrics);

        log.info("Done snippet ID: {} | Algo: {}", snippet.getCodeId(), snippet.getAlgorithmName());
        return true;
    }

    /**
     * Nháº­n diá»‡n thuáº­t toÃ¡n báº±ng AI náº¿u snippet chÆ°a cÃ³ hoáº·c Ä‘ang á»Ÿ tráº¡ng thÃ¡i chá»/khÃ´ng xÃ¡c Ä‘á»‹nh.
     */
    private void ensureAlgorithmName(CodeSnippet snippet) {
        String algorithmName = snippet.getAlgorithmName();
        if (algorithmName != null
                && !PENDING_ALGORITHM.equals(algorithmName)
                && !UNKNOWN_ALGORITHM.equals(algorithmName)) {
            return;
        }

        String detected = algorithmDetectionService.detectAlgorithmName(
                snippet.getNormalizedContent(),
                snippet.getLanguage()
        );
        snippet.setAlgorithmName(detected);
        log.info("AI detected algorithm for {}: {}", snippet.getFileName(), detected);
    }

    /**
     * Cháº¡y cÃ¡c bÆ°á»›c phÃ¢n tÃ­ch sau khi snippet Ä‘Ã£ Ä‘Æ°á»£c lÆ°u vá»›i tráº¡ng thÃ¡i {@code processed}:
     * phÃ¡t hiá»‡n Ä‘áº¡o vÄƒn chi tiáº¿t vÃ  so sÃ¡nh vá»›i cÃ¡c snippet khÃ¡c trong cÃ¹ng assignment.
     */
    private void runPostProcessingAnalysis(CodeSnippet snippet, CodeFeatureMetrics metrics) {
        String assignmentId = snippet.getAssignmentId();
        if (assignmentId == null) {
            log.debug("Snippet {} has no assignmentId, skipping similarity comparison.", snippet.getCodeId());
            return;
        }

        // Chá»‰ táº£i snippet thuá»™c assignment hiá»‡n táº¡i thay vÃ¬ toÃ n bá»™ báº£ng.
        List<CodeSnippet> assignmentSnippets = snippetRepo.findByAssignmentId(assignmentId);

        // detectPlagiarism cÃ³ side effect: tÃ­nh vÃ  lÆ°u TF-IDF vector cho cÃ¡c snippet tham chiáº¿u.
        plagiarismDetectionService.detectPlagiarism(snippet.getNormalizedContent(), assignmentSnippets);

        compareWithOtherSnippetsInAssignment(snippet, metrics, assignmentSnippets);
    }

    // =====================================================================
    // BASE FILE DETECTION
    // =====================================================================

    /**
     * CÆ¡ cháº¿ 2 lá»›p Ä‘á»ƒ xÃ¡c Ä‘á»‹nh Base File:
     * <ol>
     *     <li>Heuristic dá»±a trÃªn tÃªn sinh viÃªn / tÃªn file.</li>
     *     <li>Gá»i AI khi heuristic khÃ´ng káº¿t luáº­n Ä‘Æ°á»£c.</li>
     * </ol>
     */
    private boolean isBaseFile(CodeSnippet snippet) {
        if (snippet == null) {
            return false;
        }

        if (containsAny(snippet.getStudentName(), BASE_FILE_STUDENT_KEYWORDS)) {
            log.debug("Snippet {} identified as BASE via studentName keyword.", snippet.getCodeId());
            return true;
        }

        if (containsAny(snippet.getFileName(), BASE_FILE_NAME_KEYWORDS)) {
            log.debug("Snippet {} identified as BASE via fileName keyword.", snippet.getCodeId());
            return true;
        }

        log.info("Heuristics inconclusive for snippet {}. Triggering AI Base File Detection...", snippet.getCodeId());
        return detectBaseFileWithAI(snippet.getNormalizedContent(), snippet.getCodeId());
    }

    /**
     * Kiá»ƒm tra chuá»—i cÃ³ chá»©a má»™t trong cÃ¡c keyword (khÃ´ng phÃ¢n biá»‡t hoa/thÆ°á»ng) hay khÃ´ng.
     */
    private boolean containsAny(String value, List<String> keywords) {
        if (value == null || value.isBlank()) {
            return false;
        }
        String normalized = value.toLowerCase(Locale.ROOT);
        for (String keyword : keywords) {
            if (normalized.contains(keyword)) {
                return true;
            }
        }
        return false;
    }

    private boolean detectBaseFileWithAI(String content, Integer snippetId) {
        try {
            String aiResponse = baseFileDetectionService.detectBaseFile(content, BASE_FILE_PROMPT);
            String normalizedResponse = aiResponse == null ? "" : aiResponse.trim();
            boolean isBase = "BASE".equalsIgnoreCase(normalizedResponse);

            log.info("AI Base File Detection for snippet {}: Result = {} (Response: '{}')",
                    snippetId, isBase ? "BASE" : "STUDENT", normalizedResponse);
            return isBase;
        } catch (Exception e) {
            log.error("AI Base File Detection failed for snippet {}. Defaulting to STUDENT. Error: {}",
                    snippetId, e.getMessage());
            return false;
        }
    }

    // =====================================================================
    // SINH VÃ€ LÆ¯U FINGERPRINT
    // =====================================================================

    /**
     * Sinh Winnowing fingerprint vÃ  lÆ°u vÃ o 3 báº£ng: KgramIndex, NgramData, FingerprintIndex.
     */
    private void generateAndSaveFingerprints(CodeSnippet snippet) {
        long startTime = System.currentTimeMillis();

        String content = snippet.getNormalizedContent();
        if (content == null || content.isBlank()) {
            log.warn("âš ï¸ No content to fingerprint for snippet ID: {}. Skipping save.", snippet.getCodeId());
            return;
        }

        List<WinnowingService.Fingerprint> fingerprints = winnowingService.generateFingerprints(content);
        if (fingerprints == null || fingerprints.isEmpty()) {
            log.warn("âš ï¸ No fingerprints generated for snippet ID: {}. Skipping save.", snippet.getCodeId());
            return;
        }

        // Gom cÃ¡c vá»‹ trÃ­ xuáº¥t hiá»‡n theo tá»«ng hash, giá»¯ thá»© tá»± á»•n Ä‘á»‹nh.
        Map<Long, List<WinnowingService.Fingerprint>> grouped = new LinkedHashMap<>();
        for (WinnowingService.Fingerprint fingerprint : fingerprints) {
            grouped.computeIfAbsent(fingerprint.hash(), key -> new ArrayList<>()).add(fingerprint);
        }

        LocalDateTime now = LocalDateTime.now();
        boolean isBase = isBaseFile(snippet);

        List<KgramIndex> kgramIndices = new ArrayList<>(grouped.size());
        List<NgramData> ngramDataList = new ArrayList<>(grouped.size());
        List<FingerprintIndex> fingerprintIndexList = new ArrayList<>(grouped.size());
        List<KgramRepository.KgramEntry> kgramEntries = new ArrayList<>(grouped.size());

        for (Map.Entry<Long, List<WinnowingService.Fingerprint>> entry : grouped.entrySet()) {
            List<WinnowingService.Fingerprint> occurrences = entry.getValue();
            String hashHex = Long.toHexString(entry.getKey());
            String positions = buildPositions(occurrences);
            String kgramText = occurrences.isEmpty() ? null : occurrences.get(0).kgram();

            // 0. Kgram dictionary (normalized): kgram_index references kgram.kgram_hash
            kgramEntries.add(new KgramRepository.KgramEntry(hashHex, kgramText, KGRAM_SIZE));

            // 1. KgramIndex
            KgramIndex kgramIndex = new KgramIndex();
            kgramIndex.setCodeSnippet(snippet);
            kgramIndex.setKgramHash(hashHex);
            kgramIndex.setKgramValue(hashHex);
            kgramIndex.setKgramSize(KGRAM_SIZE);
            kgramIndex.setPositions(positions);
            kgramIndex.setTokenSequence(hashHex);
            kgramIndex.setCreatedAt(now);
            kgramIndices.add(kgramIndex);

            // 2. NgramData
            NgramData ngramData = new NgramData();
            ngramData.setCodeSnippet(snippet);
            ngramData.setNgramValue(hashHex);
            ngramData.setNgramSize(KGRAM_SIZE);
            ngramData.setFrequency(occurrences.size());
            ngramData.setWordFrequency(BigDecimal.valueOf(occurrences.size()));
            ngramData.setPositions(positions);
            ngramData.setNgramHash(hashHex);
            ngramData.setCreatedAt(now);
            ngramDataList.add(ngramData);

            // 3. FingerprintIndex (cÃ¡c cá»™t JSON cáº§n giÃ¡ trá»‹ JSON array há»£p lá»‡)
            FingerprintIndex fingerprintIndex = new FingerprintIndex();
            fingerprintIndex.setFingerprintHash(hashHex);
            fingerprintIndex.setKgramHashes(toJsonArrayString(hashHex));
            fingerprintIndex.setSnippetIds(toJsonArrayString(String.valueOf(snippet.getCodeId())));
            fingerprintIndex.setPositions(toJsonArrayString(positions));
            fingerprintIndex.setIsBaseFile(isBase);
            fingerprintIndex.setFingerprintWeight(isBase ? BASE_FILE_WEIGHT : BigDecimal.ONE);
            fingerprintIndex.setCreatedAt(now);
            fingerprintIndexList.add(fingerprintIndex);
        }

        // The dictionary MUST be populated before kgram_index (fk_kgram_index_hash).
        kgramRepository.saveAllIfAbsent(kgramEntries);

        saveBatch(KGRAM_INDEX_TABLE, kgramIndices, kgramIndexRepo::saveAll, snippet.getCodeId(), null);
        saveBatch(NGRAM_DATA_TABLE, ngramDataList, ngramDataRepository::saveAll, snippet.getCodeId(), null);
        saveBatch(FINGERPRINT_INDEX_TABLE, fingerprintIndexList, fingerprintIndexRepository::saveAll,
                snippet.getCodeId(), "isBase: " + isBase);

        log.info("ðŸŽ‰ Completed fingerprint save for snippet ID: {} in {} ms",
                snippet.getCodeId(), System.currentTimeMillis() - startTime);
    }

    /**
     * GhÃ©p danh sÃ¡ch dÃ²ng xuáº¥t hiá»‡n thÃ nh chuá»—i comma-separated, vÃ­ dá»¥ {@code "1,5,12"}.
     */
    private String buildPositions(List<WinnowingService.Fingerprint> occurrences) {
        StringBuilder builder = new StringBuilder(occurrences.size() * 4);
        for (int i = 0; i < occurrences.size(); i++) {
            if (i > 0) {
                builder.append(',');
            }
            builder.append(occurrences.get(i).lineNumber());
        }
        return builder.toString();
    }

    /**
     * LÆ°u má»™t lÃ´ entity vÃ  log káº¿t quáº£; lá»—i Ä‘Æ°á»£c ghi log rá»“i nÃ©m láº¡i Ä‘á»ƒ transaction rollback.
     */
    private <T> void saveBatch(String tableName,
                               List<T> items,
                               Function<List<T>, List<T>> saver,
                               Integer snippetId,
                               String details) {
        if (items.isEmpty()) {
            return;
        }

        try {
            int saved = saver.apply(items).size();
            if (details == null) {
                log.info("âœ… Saved {} {} entries for snippet ID: {}", saved, tableName, snippetId);
            } else {
                log.info("âœ… Saved {} {} entries for snippet ID: {} ({})",
                        saved, tableName, snippetId, details);
            }
        } catch (Exception e) {
            log.error("âŒ FAILED to save {} for snippet ID: {}. Error: {}",
                    tableName, snippetId, e.getMessage(), e);
            throw e;
        }
    }

    // =====================================================================
    // JSON HELPERS
    // =====================================================================

    /**
     * Chuyá»ƒn má»™t giÃ¡ trá»‹ string thÃ nh JSON array string há»£p lá»‡.
     * VÃ­ dá»¥: {@code "abc123" -> ["abc123"]}, {@code "1,5,12" -> ["1","5","12"]}.
     */
    private String toJsonArrayString(String value) {
        if (value == null || value.isEmpty()) {
            return "[]";
        }

        String[] parts = value.indexOf(',') >= 0 ? value.split(",", -1) : new String[]{value};
        StringBuilder builder = new StringBuilder(parts.length * 8 + 2).append('[');
        boolean first = true;

        for (String part : parts) {
            String trimmed = part.trim();
            if (trimmed.isEmpty()) {
                continue;
            }
            if (!first) {
                builder.append(',');
            }
            builder.append('"').append(escapeJson(trimmed)).append('"');
            first = false;
        }

        return builder.append(']').toString();
    }

    /**
     * Chuyá»ƒn má»™t {@link List} string thÃ nh JSON array string.
     */
    private String toJsonArrayString(List<String> values) {
        if (values == null || values.isEmpty()) {
            return "[]";
        }

        StringBuilder builder = new StringBuilder(values.size() * 8 + 2).append('[');
        boolean first = true;

        for (String value : values) {
            if (value == null) {
                continue;
            }
            if (!first) {
                builder.append(',');
            }
            builder.append('"').append(escapeJson(value)).append('"');
            first = false;
        }

        return builder.append(']').toString();
    }

    /**
     * Escape cÃ¡c kÃ½ tá»± Ä‘áº·c biá»‡t cá»§a JSON string.
     */
    private String escapeJson(String value) {
        if (value == null) {
            return "";
        }

        StringBuilder builder = new StringBuilder(value.length() + 8);
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            switch (c) {
                case '\\' -> builder.append("\\\\");
                case '"' -> builder.append("\\\"");
                case '\n' -> builder.append("\\n");
                case '\r' -> builder.append("\\r");
                case '\t' -> builder.append("\\t");
                default -> builder.append(c);
            }
        }
        return builder.toString();
    }

    // =====================================================================
    // TÃNH FEATURE METRICS
    // =====================================================================

    /**
     * TÃ­nh cÃ¡c Ä‘áº·c trÆ°ng thá»‘ng kÃª cá»§a mÃ£ nguá»“n: dÃ²ng, comment, hÃ m, vÃ²ng láº·p,
     * Ä‘á»™ phá»©c táº¡p, identifier, naming style, nesting, ...
     */
    private CodeFeatureMetrics calculateMetrics(String code, String language) {
        CodeFeatureMetrics metrics = new CodeFeatureMetrics();

        if (code == null || code.isBlank()) {
            return createEmptyFeatureMetrics();
        }

        String[] lines = LINE_SEPARATOR.split(code);
        int totalLines = lines.length;
        int nonWhitespaceLines = 0;
        int blankLines = 0;
        int commentLines = 0;
        int totalChars = code.length();
        int whitespaceChars = 0;

        for (String line : lines) {
            if (line.isBlank()) {
                blankLines++;
            } else {
                nonWhitespaceLines++;
                if (COMMENT_LINE_PATTERN.matcher(line).find()) {
                    commentLines++;
                }
            }
            whitespaceChars += countWhitespace(line);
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
        int totalIdLength = 0;
        Set<String> uniqueIdentifiers = new HashSet<>();

        while (idMatcher.find()) {
            String id = idMatcher.group();
            if (isKeyword(id, language)) {
                continue;
            }

            totalIdentifiers++;
            uniqueIdentifiers.add(id);
            totalIdLength += id.length();

            if (CAMEL_CASE_PATTERN.matcher(id).matches()) {
                camelCaseCount++;
            } else if (PASCAL_CASE_PATTERN.matcher(id).matches()) {
                pascalCaseCount++;
            } else if (UPPER_SNAKE_CASE_PATTERN.matcher(id).matches()) {
                upperSnakeCount++;
            }
        }

        metrics.setUniqueIdentifierCount(uniqueIdentifiers.size());
        metrics.setVariableCountFeat(totalIdentifiers);
        metrics.setVariableNameLengthAvg(calculateAverage(totalIdLength, totalIdentifiers));

        metrics.setFunctionNamingConsistency(calculateRatio(pascalCaseCount, Math.max(1, totalIdentifiers)));
        metrics.setVariableNamingConsistency(calculateRatio(camelCaseCount, Math.max(1, totalIdentifiers)));
        metrics.setConstantNamingConsistency(calculateRatio(upperSnakeCount, Math.max(1, totalIdentifiers)));
        metrics.setClassNamingConsistency(classCount > 0
                ? calculateRatio(pascalCaseCount, classCount)
                : BigDecimal.ZERO);

        int complexity = 1 + conditionalCount + loopCount
                + countOccurrences(code, "&&")
                + countOccurrences(code, "||")
                + countOccurrences(code, "?");
        int maxNesting = estimateMaxNesting(code);

        metrics.setCyclomaticComplexityFeat(complexity);
        metrics.setAvgCyclomaticComplexity(functionCount > 0
                ? BigDecimal.valueOf((double) complexity / functionCount).setScale(2, RoundingMode.HALF_UP)
                : BigDecimal.ZERO);
        metrics.setNestingDepthMax(maxNesting);
        metrics.setNestingDepthAvg(BigDecimal.valueOf(maxNesting / 2.0).setScale(2, RoundingMode.HALF_UP));

        metrics.setInterpolatedStringCount(countOccurrences(code, "${") + countOccurrences(code, "f\""));
        metrics.setParameterCount(functionCount * PARAMETERS_PER_FUNCTION);
        metrics.setNamespaceCount(countOccurrences(code, "package ") + countOccurrences(code, "namespace "));
        metrics.setExpressionStatementCount(Math.max(0, nonWhitespaceLines - functionCount - classCount));
        metrics.setFunctionLengthAvg(functionCount > 0
                ? BigDecimal.valueOf((double) nonWhitespaceLines / functionCount).setScale(2, RoundingMode.HALF_UP)
                : BigDecimal.ZERO);
        metrics.setFunctionLengthMax(nonWhitespaceLines);
        metrics.setFunctionNameLengthAvg(calculateFunctionNameLengthAvg(code));
        metrics.setIndentationConsistency(INDENTATION_CONSISTENCY);

        return metrics;
    }

    /**
     * Tráº£ vá» má»™t {@link CodeFeatureMetrics} Ä‘Ã£ Ä‘Æ°á»£c khá»Ÿi táº¡o Ä‘áº§y Ä‘á»§ giÃ¡ trá»‹ 0
     * Ä‘á»ƒ trÃ¡nh ghi {@code NULL} xuá»‘ng DB khi snippet khÃ´ng cÃ³ ná»™i dung.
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
        return metrics;
    }

    // =====================================================================
    // TÃNH ADVANCED METRICS
    // =====================================================================

    /**
     * TÃ­nh vÃ  lÆ°u toÃ n bá»™ chá»‰ sá»‘ nÃ¢ng cao cá»§a má»™t snippet vÃ o báº£ng
     * {@code code_advanced_metrics}.
     *
     * <p>CÃ¡c chá»‰ sá»‘ Ä‘Æ°á»£c tÃ­nh:</p>
     * <ul>
     *     <li>{@code lines_of_code / lines_of_comment / lines_of_blank}: thá»‘ng kÃª dÃ²ng.</li>
     *     <li>{@code cyclomatic_complexity}: láº¥y tá»« feature metrics Ä‘á»ƒ nháº¥t quÃ¡n.</li>
     *     <li>{@code halstead_volume / difficulty / effort}: cÃ´ng thá»©c Halstead.</li>
     *     <li>{@code maintainability_index}: cÃ´ng thá»©c MI chuáº©n hÃ³a 0..100.</li>
     *     <li>{@code cognitive_complexity}: Æ°á»›c lÆ°á»£ng theo cáº¥u trÃºc Ä‘iá»u khiá»ƒn vÃ  Ä‘á»™ lá»“ng.</li>
     *     <li>{@code code_smell_count}: Ä‘áº¿m heuristic cÃ¡c code smell phá»• biáº¿n.</li>
     *     <li>{@code duplication_ratio}: tá»‰ lá»‡ dÃ²ng trÃ¹ng láº·p.</li>
     * </ul>
     */
    private void calculateAndSaveAdvancedMetrics(CodeSnippet snippet, CodeFeatureMetrics featureMetrics) {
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
     * LÆ°u advanced metrics, Æ°u tiÃªn cáº­p nháº­t báº£n ghi má»›i nháº¥t náº¿u snippet Ä‘Ã£ tá»«ng Ä‘Æ°á»£c xá»­ lÃ½
     * Ä‘á»ƒ trÃ¡nh sinh thÃªm dÃ²ng trÃ¹ng láº·p.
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
        log.info("âœ… Saved advanced metrics for snippet ID: {} | metricId: {} | LOC: {} | CC: {} | MI: {} | smells: {} | duplication: {}",
                snippetId,
                saved != null ? saved.getMetricId() : null,
                metrics.getLinesOfCode(),
                metrics.getCyclomaticComplexity(),
                metrics.getMaintainabilityIndex(),
                metrics.getCodeSmellCount(),
                metrics.getDuplicationRatio());
    }

    /**
     * Káº¿t quáº£ trung gian cá»§a phÃ©p tÃ­nh Halstead.
     */
    private record HalsteadMetrics(BigDecimal volume, BigDecimal difficulty, BigDecimal effort) {
        private static final HalsteadMetrics EMPTY =
                new HalsteadMetrics(BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO);
    }

    /**
     * TÃ­nh cÃ¡c Ä‘áº¡i lÆ°á»£ng Halstead tá»« chuá»—i mÃ£ nguá»“n:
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
     * LÃ m trÃ²n giÃ¡ trá»‹ Halstead vá» 2 chá»¯ sá»‘ tháº­p phÃ¢n vÃ  giá»›i háº¡n theo Ä‘á»™ chÃ­nh xÃ¡c cá»§a cá»™t DB.
     */
    private BigDecimal scaleHalstead(double value) {
        if (!Double.isFinite(value) || value < 0) {
            return BigDecimal.ZERO;
        }

        BigDecimal scaled = BigDecimal.valueOf(value).setScale(2, RoundingMode.HALF_UP);
        return scaled.compareTo(MAX_HALSTEAD_VALUE) > 0 ? MAX_HALSTEAD_VALUE : scaled;
    }

    /**
     * Maintainability Index chuáº©n hÃ³a vá» thang 0..100.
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
     * Æ¯á»›c lÆ°á»£ng cognitive complexity: cá»™ng 1 + Ä‘á»™ lá»“ng cho má»—i cáº¥u trÃºc Ä‘iá»u khiá»ƒn,
     * cá»™ng 1 cho má»—i {@code else/elif} vÃ  toÃ¡n tá»­ ba ngÃ´i.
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
     * Tá»‰ lá»‡ dÃ²ng trÃ¹ng láº·p trÃªn tá»•ng sá»‘ dÃ²ng cÃ³ nghÄ©a (bá» dÃ²ng trá»‘ng/comment/dÃ²ng quÃ¡ ngáº¯n).
     * GiÃ¡ trá»‹ náº±m trong khoáº£ng 0..1.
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
     * Äáº¿m heuristic cÃ¡c code smell phá»• biáº¿n: hÃ m quÃ¡ dÃ i, lá»“ng quÃ¡ sÃ¢u, quÃ¡ nhiá»u tham sá»‘,
     * thiáº¿u comment, dÃ²ng quÃ¡ dÃ i, Ä‘á»™ phá»©c táº¡p cao, Halstead difficulty cao,
     * trÃ¹ng láº·p nhiá»u vÃ  cÃ³ magic number.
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
     * Kiá»ƒm tra mÃ£ nguá»“n cÃ³ chá»©a "magic number" (sá»‘ >= 10 vÃ  khÃ´ng thuá»™c comment/string) hay khÃ´ng.
     */
    private boolean hasMagicNumber(String code) {
        if (code == null || code.isBlank()) {
            return false;
        }

        String sanitized = STRING_OR_COMMENT_PATTERN.matcher(code).replaceAll(" ");
        return MAGIC_NUMBER_PATTERN.matcher(sanitized).find();
    }

    /**
     * Kiá»ƒm tra feature metrics cÅ© cÃ³ cáº§n tÃ­nh láº¡i {@code function_name_length_avg} hay khÃ´ng.
     * GiÃ¡ trá»‹ {@code null} hoáº·c {@code 0} trong khi snippet cÃ³ hÃ m Ä‘á»u Ä‘Æ°á»£c coi lÃ  cáº§n tÃ­nh láº¡i.
     */
    private boolean needsFunctionNameLength(CodeFeatureMetrics featureMetrics) {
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
     * TÃ­nh Ä‘á»™ dÃ i trung bÃ¬nh cá»§a tÃªn hÃ m dá»±a trÃªn cÃ¡c chá»¯ kÃ½ hÃ m nháº­n diá»‡n Ä‘Æ°á»£c.
     */
    private BigDecimal calculateFunctionNameLengthAvg(String code) {
        if (code == null || code.isBlank()) {
            return BigDecimal.ZERO;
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

    private int safeInt(Integer value) {
        return value == null ? 0 : value;
    }

    private BigDecimal calculateRatio(int numerator, int denominator) {
        if (denominator == 0) {
            return BigDecimal.ZERO;
        }

        double ratio = (double) numerator / denominator;
        if (!Double.isFinite(ratio) || ratio < 0) {
            return BigDecimal.ZERO;
        }

        // CÃ¡c cá»™t tá»‰ lá»‡ cÃ³ precision = 5, scale = 4 nÃªn chá»‰ nháº­n giÃ¡ trá»‹ trong khoáº£ng 0..9.9999.
        // Äá»“ng thá»i má»i tá»‰ lá»‡ nghiá»‡p vá»¥ Ä‘á»u náº±m trong 0..1.
        ratio = Math.min(1.0, ratio);
        return BigDecimal.valueOf(ratio).setScale(4, RoundingMode.HALF_UP);
    }

    private BigDecimal calculateAverage(int total, int count) {
        if (count == 0) {
            return BigDecimal.ZERO;
        }
        return BigDecimal.valueOf((double) total / count).setScale(2, RoundingMode.HALF_UP);
    }

    private int countMatches(Matcher matcher) {
        int count = 0;
        while (matcher.find()) {
            count++;
        }
        return count;
    }

    private int countOccurrences(String str, String sub) {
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
     * Äáº¿m kÃ½ tá»± whitespace trÃªn má»™t dÃ²ng (khÃ´ng tÃ­nh newline vÃ¬ Ä‘Ã£ tÃ¡ch dÃ²ng).
     */
    private int countWhitespace(String line) {
        int count = 0;
        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (c == ' ' || c == '\t' || c == '\r' || c == '\f' || c == '\u000B') {
                count++;
            }
        }
        return count;
    }

    /**
     * Æ¯á»›c lÆ°á»£ng Ä‘á»™ sÃ¢u lá»“ng nhau lá»›n nháº¥t dá»±a trÃªn cáº·p ngoáº·c nhá»n.
     */
    private int estimateMaxNesting(String code) {
        int maxDepth = 0;
        int currentDepth = 0;

        for (int i = 0; i < code.length(); i++) {
            char c = code.charAt(i);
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

    // =====================================================================
    // TOKEN UPDATE
    // =====================================================================

    /**
     * Token hÃ³a snippet, lÃ m giÃ u thÃ´ng tin (position, version, frequency, stop-word)
     * vÃ  lÆ°u phiÃªn báº£n token má»›i nháº¥t.
     */
    private void updateTokensForSnippet(CodeSnippet snippet) {
        if (snippet == null) {
            log.warn("Cannot update tokens: snippet is null");
            return;
        }

        String sourceCode = snippet.getNormalizedContent();
        if (sourceCode == null || sourceCode.isBlank()) {
            log.warn("Cannot update tokens: normalizedContent is null/empty for snippet {}",
                    snippet.getCodeId());
            return;
        }

        Integer codeId = snippet.getCodeId();
        if (codeId == null) {
            log.warn("Cannot update tokens: snippet has no codeId");
            return;
        }

        Integer currentMaxVersion = tokenRepository.findMaxTokenVersionByCodeSnippetId(codeId);
        int newTokenVersion = (currentMaxVersion == null ? 0 : currentMaxVersion) + 1;

        List<CodeSnippetToken> rawTokens = codeLexerService.tokenize(sourceCode);
        if (rawTokens == null || rawTokens.isEmpty()) {
            log.warn("Lexer returned no tokens for snippet {}", codeId);
            tokenRepository.deleteByCodeSnippetId(codeId);
            return;
        }

        int totalTokenCount = rawTokens.size();
        Map<String, Integer> tokenFrequency = calculateTokenFrequency(rawTokens);

        for (int i = 0; i < totalTokenCount; i++) {
            CodeSnippetToken token = rawTokens.get(i);
            token.setTokenPosition(i);
            token.setTotalTokenCount(totalTokenCount);
            token.setTokenVersion(newTokenVersion);

            String key = token.getTokenType() + ":" + token.getTokenData();
            token.setTokenCount(tokenFrequency.getOrDefault(key, 0));
            token.setIsStopWord(isStopWord(token));
        }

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
            if (token == null) {
                continue;
            }
            String key = token.getTokenType() + ":" + token.getTokenData();
            frequency.merge(key, 1, Integer::sum);
        }
        return frequency;
    }

    private boolean isStopWord(CodeSnippetToken token) {
        if (token == null) {
            return false;
        }

        String data = token.getTokenData();
        String type = token.getTokenType();

        return (data != null && STOP_WORDS.contains(data))
                || (type != null && STOP_WORD_TOKEN_TYPES.contains(type));
    }

    // =====================================================================
    // SO SÃNH VÃ€ LÆ¯U Káº¾T QUáº¢ Äáº O VÄ‚N
    // =====================================================================

    /**
     * So sÃ¡nh snippet vá»«a xá»­ lÃ½ vá»›i cÃ¡c snippet Ä‘Ã£ xá»­ lÃ½ khÃ¡c trong cÃ¹ng assignment
     * vÃ  lÆ°u káº¿t quáº£ vÃ o báº£ng SimilarityResult thÃ´ng qua {@link SimilarityCalculationService}.
     *
     * @param assignmentSnippets danh sÃ¡ch snippet cá»§a assignment Ä‘Ã£ Ä‘Æ°á»£c táº£i sáºµn
     *                           (trÃ¡nh truy váº¥n láº¡i toÃ n bá»™ báº£ng)
     */
    // Cache fingerprint theo codeId (on-the-fly, giam query lap lai)
    private final java.util.concurrent.ConcurrentHashMap<Integer, java.util.List<KgramIndex>> fingerprintCache =
            new java.util.concurrent.ConcurrentHashMap<>();

    private void compareWithOtherSnippetsInAssignment(CodeSnippet currentSnippet,
                                                      CodeFeatureMetrics currentMetrics,
                                                      List<CodeSnippet> assignmentSnippets) {
        if (currentSnippet == null || currentSnippet.getAssignmentId() == null) {
            return;
        }
        if (assignmentSnippets == null || assignmentSnippets.isEmpty()) {
            return;
        }

        // 1) Loc snippet hop le
        List<CodeSnippet> candidates = new ArrayList<>();
        for (CodeSnippet otherSnippet : assignmentSnippets) {
            if (otherSnippet == null) continue;
            if (Objects.equals(otherSnippet.getCodeId(), currentSnippet.getCodeId())) continue;
            if (!Objects.equals(currentSnippet.getAssignmentId(), otherSnippet.getAssignmentId())) continue;
            if (otherSnippet.getStatus() != SnippetStatus.processed) continue;
            candidates.add(otherSnippet);
        }
        if (candidates.isEmpty()) return;

        // 2) Gioi han top-K de tranh O(n^2) qua lon
        int maxCompare = 20;
        if (candidates.size() > maxCompare) {
            candidates = new ArrayList<>(candidates.subList(candidates.size() - maxCompare, candidates.size()));
        }

        // 3) Batch fetch metrics (1 query thay vi N query)
        List<Integer> ids = new ArrayList<>();
        for (CodeSnippet s : candidates) ids.add(s.getCodeId());
        Map<Integer, CodeFeatureMetrics> metricsMap = new HashMap<>();
        try {
            for (CodeFeatureMetrics m : metricsRepo.findAllByCodeSnippetIdIn(ids)) {
                if (m != null && m.getCodeSnippet() != null && m.getCodeSnippet().getCodeId() != null) {
                    metricsMap.put(m.getCodeSnippet().getCodeId(), m);
                }
            }
        } catch (Exception ignored) {
            // fallback ben duoi
        }
        for (CodeSnippet s : candidates) {
            if (!metricsMap.containsKey(s.getCodeId())) {
                CodeFeatureMetrics mm = getMetricsForSnippet(s.getCodeId());
                if (mm != null) metricsMap.put(s.getCodeId(), mm);
            }
        }

        // 4) So sanh (fingerprint cache giam query lap lai)
        for (CodeSnippet otherSnippet : candidates) {
            try {
                CodeFeatureMetrics otherMetrics = metricsMap.get(otherSnippet.getCodeId());
                if (otherMetrics == null) {
                    log.warn("Metrics not found for snippet {}, skipping comparison.", otherSnippet.getCodeId());
                    continue;
                }

                similarityCalculationService.calculateAndSave(
                        currentSnippet, currentMetrics,
                        otherSnippet, otherMetrics,
                        MethodType.COMPOSITE,
                        SIMILARITY_THRESHOLD
                );
            } catch (Exception e) {
                log.error("Error comparing snippet {} with {}: {}",
                        currentSnippet.getCodeId(), otherSnippet.getCodeId(), e.getMessage(), e);
            }
        }
    }

    /**
     * Láº¥y {@link CodeFeatureMetrics} cá»§a snippet; tráº£ vá» {@code null} náº¿u khÃ´ng cÃ³ hoáº·c lá»—i.
     */
    private CodeFeatureMetrics getMetricsForSnippet(Integer codeId) {
        if (codeId == null) {
            return null;
        }

        try {
            return metricsRepo.findByCodeSnippetId(codeId).orElse(null);
        } catch (Exception e) {
            log.warn("Failed to get metrics for snippet {}: {}", codeId, e.getMessage());
            return null;
        }
    }
}
