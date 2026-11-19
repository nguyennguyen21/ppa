package makko.dev.application.usecase.snippet;

import makko.dev.application.dto.response.SnippetProgressResponse;
import makko.dev.application.service.ai.AlgorithmDetectionService;
import makko.dev.application.service.ai.AlgorithmDetectionService.AlgorithmDetectionResult;
import jakarta.annotation.PreDestroy;
import makko.dev.application.service.ast.AstProcessingService;
import makko.dev.application.service.ml.AiOriginClassificationService;
import makko.dev.application.service.detection.PlagiarismDetectionService;
import makko.dev.application.service.detection.base.BaseFileDetectionService;
import makko.dev.application.service.lexer.CodeLexerService;
import makko.dev.application.service.similarity.SimilarityCalculationService;
import makko.dev.application.service.similarity.WinnowingService;
import makko.dev.application.service.snippet.SnippetProgressPublisher;
import makko.dev.application.service.snippet.SnippetProgressService;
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
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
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
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.security.MessageDigest;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.Executors;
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
    private static final String FEATURE_VERSION = "1.1.0-lexical";

    private static final BigDecimal SIMILARITY_THRESHOLD = new BigDecimal("0.70");
    private static final BigDecimal BASE_FILE_WEIGHT = new BigDecimal("1.5");
    private static final BigDecimal INDENTATION_CONSISTENCY = BigDecimal.valueOf(0.85);

    private static final int KGRAM_SIZE = 30;
    private static final int PARAMETERS_PER_FUNCTION = 2;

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
    private static final Pattern CLASS_NAME_PATTERN = Pattern.compile(
            "(?i)\\b(?:class|interface|enum|struct|trait)\\s+([A-Za-z_]\\w*)");
    private static final Pattern IDENTIFIER_PATTERN = Pattern.compile("\\b[a-zA-Z_]\\w*\\b");
    private static final Pattern CAMEL_CASE_PATTERN = Pattern.compile("^[a-z][a-zA-Z0-9]*$");
    private static final Pattern PASCAL_CASE_PATTERN = Pattern.compile("^[A-Z][a-zA-Z0-9]*$");
    private static final Pattern UPPER_SNAKE_CASE_PATTERN = Pattern.compile("^[A-Z_][A-Z0-9_]*$");

    // --- Pattern bo sung cho P2 lexical / stylometric features ---
    /** Token: identifier, so, toan tu, dau cau. */
    private static final Pattern TOKEN_PATTERN = Pattern.compile(
            "\\b[A-Za-z_]\\w*\\b|\\b\\d+(?:\\.\\d+)?\\b"
                    + "|==|!=|<=|>=|&&|\\|\\||\\+\\+|--|->|::|<<|>>"
                    + "|[+\\-*/%=<>!&|^~?:;,.(){}\\[\\]]");
    /** Khai bao bien: type + ten (khong tinh function signature). */
    private static final Pattern VARIABLE_DECLARATION_PATTERN = Pattern.compile(
            "\\b(?:int|long|short|byte|char|float|double|boolean|bool|String|string|auto|var|let|"
                    + "unsigned|signed|size_t|std::\\w+|[A-Z][A-Za-z0-9_]*)\\s+"
                    + "(?:[*&]\\s*)?([a-zA-Z_]\\w*)\\s*(?=[=;,)\\[{])");
    /** Vong for range-based (C++11) hoac for-each (Java/Python). */
    private static final Pattern RANGE_FOR_PATTERN = Pattern.compile(
            "\\bfor\\s*\\([^;:]*:[^;)]*\\)|\\bfor\\s+\\w+\\s+in\\s+[^:)]+:");
    /** Cau lenh I/O. */
    private static final Pattern IO_STATEMENT_PATTERN = Pattern.compile(
            "\\b(?:cout|cin|cerr|clog|scanf|printf|getline|fgets|fputs|ifstream|ofstream|fstream|"
                    + "input|readline)\\b");
    /** Numeric literal (khong tinh phan cua identifier). */
    private static final Pattern NUMERIC_LITERAL_PATTERN = Pattern.compile(
            "(?<![\\w.])\\d+(?:\\.\\d+)?");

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
    private final AiOriginClassificationService aiOriginClassificationService;
    private final SnippetProgressService snippetProgressService;
    private final SnippetProgressPublisher snippetProgressPublisher;

    /**
     * Executor don luong cho cac buoc hau xu ly nang (nhan dien thuat toan bang
     * LLM, phan loai human/AI, TF-IDF). Tach khoi luong xu ly chinh de ket qua
     * tuong dong cua tung snippet duoc day ve client trong ~1 giay thay vi phai
     * cho LLM 10-40 giay.
     */
    private final ExecutorService postProcessor = Executors.newSingleThreadExecutor(runnable -> {
        Thread thread = new Thread(runnable, "ppa-snippet-post-processor");
        thread.setDaemon(true);
        return thread;
    });

    /**
     * Executor rieng cho token-clone detection. Buoc nay la O(n^2) tren toan bo
     * assignment va rat nang, nen phai chay nen de khong chan scheduler xu ly
     * assignment tiep theo (truoc day no lam scheduler "dung" hang phut).
     */
    private final ExecutorService cloneDetector = Executors.newSingleThreadExecutor(runnable -> {
        Thread thread = new Thread(runnable, "ppa-clone-detector");
        thread.setDaemon(true);
        return thread;
    });

    /** Cac assignment da co token-clone detection trong hang doi/chay de khong chay trung. */
    private final Set<String> cloneQueued = ConcurrentHashMap.newKeySet();

    /** So snippet toi da xu ly moi chu ky scheduler de assignment moi khong phai doi lau. */
    @org.springframework.beans.factory.annotation.Value("${ppa.pipeline.pending-batch-size:20}")
    private int pendingBatchSize = 20;

    /** Cache in-memory cho ket qua nhan dien thuat toan theo hash noi dung (khong doi logic). */
    private static final int ALGORITHM_CACHE_MAX = 1000;
    private final ConcurrentHashMap<String, makko.dev.application.service.ai.AlgorithmDetectionService.AlgorithmDetectionResult>
            algorithmCache = new ConcurrentHashMap<>();

    /** Cache in-memory TTL ngan cho danh sach snippet theo assignment (khong doi logic). */
    private static final long ASSIGNMENT_CACHE_TTL_MS = 2000L;
    private final ConcurrentHashMap<String, CachedAssignmentSnippets> assignmentCache = new ConcurrentHashMap<>();

    private record CachedAssignmentSnippets(List<CodeSnippet> value, long expiresAt) {}

    private final ConcurrentHashMap<String, CachedPending> pendingCache = new ConcurrentHashMap<>();

    private record CachedPending(boolean value, long expiresAt) {}

    @Autowired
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
                                     PlagiarismDetectionService plagiarismDetectionService,
                                     AiOriginClassificationService aiOriginClassificationService,
                                     SnippetProgressService snippetProgressService,
                                     SnippetProgressPublisher snippetProgressPublisher) {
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
        this.aiOriginClassificationService = aiOriginClassificationService;
        this.snippetProgressService = snippetProgressService;
        this.snippetProgressPublisher = snippetProgressPublisher;
    }

    /**
     * Constructor chi dung cho test doc lap: calculateMetrics khong phu thuoc Spring deps.
     */
    ProcessCodeSnippetUseCase() {
        this.snippetRepo = null;
        this.metricsRepo = null;
        this.advancedMetricsRepo = null;
        this.kgramIndexRepo = null;
        this.kgramRepository = null;
        this.ngramDataRepository = null;
        this.fingerprintIndexRepository = null;
        this.algorithmDetectionService = null;
        this.winnowingService = null;
        this.astProcessingService = null;
        this.detectTokenClonesUseCase = null;
        this.baseFileDetectionService = null;
        this.transactionTemplate = null;
        this.codeLexerService = null;
        this.tokenRepository = null;
        this.similarityCalculationService = null;
        this.plagiarismDetectionService = null;
        this.aiOriginClassificationService = null;
        this.snippetProgressService = null;
        this.snippetProgressPublisher = null;
    }

    /** Dung executor hau xu ly khi ung dung tat de khong giu JVM song. */
    @PreDestroy
    public void shutdownPostProcessor() {
        postProcessor.shutdownNow();
        cloneDetector.shutdownNow();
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
    @Scheduled(fixedDelayString = "${ppa.pipeline.scheduler-delay-ms:500}")
    public void processPendingSnippets() {
        // Bá»• sung advanced metrics cho cÃ¡c snippet Ä‘Ã£ xá»­ lÃ½ trÆ°á»›c Ä‘Ã¢y nhÆ°ng chÆ°a cÃ³ dá»¯ liá»‡u.
        startAdvancedMetricsBackfillOnce();

        List<CodeSnippet> pendingSnippets = nextPendingBatch();
        if (pendingSnippets.isEmpty()) {
            return;
        }

        log.info("Processing {} pending snippets (batch cap {})...",
                pendingSnippets.size(), pendingBatchSize);

        Set<String> processedAssignmentIds = new LinkedHashSet<>();
        Set<String> progressAssignmentIds = new LinkedHashSet<>();

        for (CodeSnippet snippet : pendingSnippets) {
            String assignmentId = snippet.getAssignmentId();
            try {
                Boolean success = transactionTemplate.execute(status -> processSingleSnippet(snippet));
                if (Boolean.TRUE.equals(success) && assignmentId != null) {
                    processedAssignmentIds.add(assignmentId);
                }
            } catch (Exception e) {
                log.error("âŒ Transaction failed for snippet ID: {}. Error: {}",
                        snippet.getCodeId(), e.getMessage(), e);
                markSnippetAsFailed(snippet, e);
            } finally {
                // Moi snippet xu ly xong (thanh cong hay loi) deu day tien trinh moi
                // nhat cho client -> ket qua hien ra ngay, khong phai tai lai trang.
                if (assignmentId != null) {
                    progressAssignmentIds.add(assignmentId);
                    publishProgress(assignmentId, false);
                }
            }
        }

        // Chi chay cac buoc "toan assignment" (token clone, TF-IDF) khi assignment
        // da het snippet pending. Neu chay som, moi chu ky scheduler lai kich hoat
        // lai mot lan O(n^2) tren cung assignment -> rat ton CPU va lam cham cac
        // assignment khac.
        Set<String> completedAssignmentIds = new LinkedHashSet<>();
        for (String assignmentId : processedAssignmentIds) {
            if (!hasPendingSnippets(assignmentId)) {
                completedAssignmentIds.add(assignmentId);
            }
        }

        runTokenCloneDetection(completedAssignmentIds);

        // Anh chup cuoi cung: chi bao done khi khong con snippet nao dang cho VA
        // cac buoc hau xu ly (nhan dien thuat toan, phan loai AI) da xong.
        for (String assignmentId : progressAssignmentIds) {
            requestDone(assignmentId);
        }

        // TF-IDF vector khong nam tren duong hien thi ket qua: tinh lai mot lan
        // cho ca assignment o luong nen de khong chan ket qua tuong dong.
        for (String assignmentId : completedAssignmentIds) {
            refreshTfidfVectorsAsync(assignmentId);
        }
    }

    /**
     * Kiem tra assignment con snippet nao o trang thai {@code pending} khong.
     * Dung de quyet dinh co chay cac buoc toan assignment (token clone, TF-IDF)
     * hay chua.
     */
    private boolean hasPendingSnippets(String assignmentId) {
        if (assignmentId == null || assignmentId.isBlank()) {
            return false;
        }
        CachedPending cached = pendingCache.get(assignmentId);
        if (cached != null && cached.expiresAt() > System.currentTimeMillis()) {
            return cached.value();
        }
        List<CodeSnippet> pending = transactionTemplate.execute(
                tx -> snippetRepo.findByAssignmentIdAndStatus(assignmentId, SnippetStatus.pending));
        boolean value = pending != null && !pending.isEmpty();
        pendingCache.put(assignmentId, new CachedPending(value, System.currentTimeMillis() + ASSIGNMENT_CACHE_TTL_MS));
        return value;
    }

    /**
     * Bao rang phan xu ly chinh (tinh tuong dong) cua assignment da xong.
     *
     * <p>Truoc day su kien {@code done} phai doi ca cac buoc hau xu ly (nhan
     * dien thuat toan bang LLM, phan loai AI). Moi buoc LLM mat 10-40 giay, va
     * khi Ollama khong chay thi con bi retry nhieu lan, nen {@code done} co the
     * tre bi hang chuc phut. Ket qua tuong dong da duoc day truoc do, con ten
     * thuat toan thi client se nhan qua polling dinh ky — nen khong can cho.</p>
     */
    private void requestDone(String assignmentId) {
        if (assignmentId == null || assignmentId.isBlank()) {
            return;
        }
        // snapshot() chi tra done = true khi khong con snippet pending.
        publishProgress(assignmentId, true);
    }

    private void submitPostTask(Runnable task) {
        postProcessor.execute(task);
    }

    /**
     * Lay lo snippet pending tiep theo de xu ly.
     *
     * <p>Uu tien assignment moi nhat (upload vua xong) de nguoi dung thay ket qua
     * ngay, nhung van giu thu tu tang dan trong tung assignment (thu tu nay anh
     * huong den tap candidate so sanh). Moi chu ky chi lay toi da
     * {@code pendingBatchSize} snippet, nho vay mot hang doi cu lon khong chan
     * assignment vua upload qua lau.</p>
     */
    private List<CodeSnippet> nextPendingBatch() {
        List<CodeSnippet> all = findByStatusInTransaction(SnippetStatus.pending);
        if (all.isEmpty()) {
            return all;
        }

        // Rank assignment theo codeId lon nhat (upload moi => id lon hon).
        Map<String, Integer> assignmentRank = new HashMap<>();
        for (CodeSnippet snippet : all) {
            String assignmentId = snippet.getAssignmentId();
            if (assignmentId == null || snippet.getCodeId() == null) {
                continue;
            }
            assignmentRank.merge(assignmentId, snippet.getCodeId(), Math::max);
        }

        List<CodeSnippet> ordered = new ArrayList<>(all);
        ordered.sort(Comparator
                .comparingInt((CodeSnippet snippet) ->
                        assignmentRank.getOrDefault(snippet.getAssignmentId(), 0)).reversed()
                .thenComparingInt(snippet ->
                        snippet.getCodeId() == null ? 0 : snippet.getCodeId()));

        int limit = Math.max(1, pendingBatchSize);
        if (ordered.size() > limit) {
            return new ArrayList<>(ordered.subList(0, limit));
        }
        return ordered;
    }

    /**
     * Day anh chup tien trinh cua assignment cho cac client dang nghe SSE.
     *
     * <p>Loi phat su kien (client ngat ket noi, ...) chi ghi log — khong duoc
     * lam hong qua trinh xu ly snippet.</p>
     */
    private void publishProgress(String assignmentId, boolean allowDone) {
        if (assignmentId == null || assignmentId.isBlank()) {
            return;
        }
        // Khong ai nghe thi khong doc DB — tranh anh huong hieu nang xu ly.
        if (!snippetProgressPublisher.hasSubscribers(assignmentId)) {
            return;
        }
        try {
            SnippetProgressResponse snapshot = snippetProgressService.snapshot(assignmentId, allowDone);
            snippetProgressPublisher.publish(snapshot);
        } catch (Exception e) {
            log.warn("Cannot publish progress for assignment {}: {}", assignmentId, e.getMessage());
        }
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
     * Chay phat hien token clone cho cac assignment vua co snippet duoc xu ly
     * thanh cong.
     *
     * <p>Day la buoc O(n^2) rat nang (50 snippet ~ 1225 cap, 100 snippet ~ 4950
     * cap). Truoc day no chay dong bo ngay tren scheduler nen sau khi xu ly
     * similarity xong, scheduler bi "dung" hang phut va assignment moi upload
     * phai cho rat lau. Gio no chay tren mot luong nen rieng.</p>
     */
    private void runTokenCloneDetection(Set<String> assignmentIds) {
        if (assignmentIds.isEmpty()) {
            return;
        }

        log.info("Queueing Token Clone Detection for {} affected assignments...", assignmentIds.size());
        for (String assignmentId : assignmentIds) {
            if (assignmentId == null || assignmentId.isBlank()) {
                continue;
            }
            // Tranh xep hang trung neu assignment xuat hien o nhieu chu ky lien tiep.
            if (!cloneQueued.add(assignmentId)) {
                continue;
            }
            cloneDetector.execute(() -> {
                try {
                    detectTokenClonesUseCase.executeForAssignment(assignmentId);
                } catch (Exception e) {
                    log.error("Error running Token Clone Detection for assignment {}: {}",
                            assignmentId, e.getMessage(), e);
                } finally {
                    cloneQueued.remove(assignmentId);
                }
            });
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
            List<CodeSnippet> page = null;
            int attempt = 0;
            while (attempt < 3) {
                try {
                    page = findByStatusInTransaction(status, pageSize, pageIndex * pageSize);
                    break;
                } catch (Exception e) {
                    attempt++;
                    log.warn("Backfill page fetch failed (attempt {}/3): {}", attempt, e.getMessage());
                    if (attempt >= 3) {
                        throw e;
                    }
                    try {
                        Thread.sleep(500L * attempt);
                    } catch (InterruptedException ie) {
                        Thread.currentThread().interrupt();
                        throw new RuntimeException(ie);
                    }
                }
            }
            if (page == null || page.isEmpty()) {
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

        // Nhan dien thuat toan bang LLM rat cham (10-40s). Chi ghi nhan nhu cau
        // va de luong nen xu ly sau khi transaction commit, de ket qua tuong
        // dong cua snippet hien ra trong ~1 giay.
        boolean needsAlgorithmDetection = needsAlgorithmDetection(snippet);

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

        // Phan loai human/AI + nhan dien thuat toan chay sau khi transaction
        // hien tai commit, tren luong nen. Loi o cac buoc nay khong the rollback
        // viec xu ly snippet, va khong chan ket qua tuong dong.
        schedulePostProcessing(snippet, needsAlgorithmDetection);

        log.info("Done snippet ID: {} | Algo: {}", snippet.getCodeId(), snippet.getAlgorithmName());
        return true;
    }

    /**
     * True neu snippet chua co ten thuat toan dung (dang cho / Unknown / dinh
     * dinh dang cu {@code ALGORITHM=..._TYPE=...}).
     */
    private boolean needsAlgorithmDetection(CodeSnippet snippet) {
        String algorithmName = snippet.getAlgorithmName();
        boolean legacyMangled = algorithmName != null
                && algorithmName.toUpperCase(Locale.ROOT).contains("ALGORITHM");
        return !(algorithmName != null
                && !PENDING_ALGORITHM.equals(algorithmName)
                && !UNKNOWN_ALGORITHM.equals(algorithmName)
                && !legacyMangled);
    }

    /**
     * Dang ky cac buoc hau xu ly chay SAU khi transaction xu ly snippet commit.
     *
     * <p>Chi giu lai du lieu bat bien (id, noi dung, ngon ngu) thay vi truyen
     * entity sang thread khac, vi entity da bi detach sau khi transaction dong.</p>
     */
    private void schedulePostProcessing(CodeSnippet snippet, boolean needsAlgorithmDetection) {
        Integer codeId = snippet.getCodeId();
        if (codeId == null) {
            return;
        }
        String assignmentId = snippet.getAssignmentId();
        String content = snippet.getNormalizedContent();
        String language = snippet.getLanguage();
        String fileName = snippet.getFileName();

        Runnable task = () -> {
            try {
                if (needsAlgorithmDetection) {
                    detectAlgorithmForSnippet(codeId, content, language, fileName);
                }
                classifySnippet(codeId);
                // Day anh chup moi de ten thuat toan vua nhan dien duoc hien ra
                // ngay tren client dang mo SSE.
                publishProgress(assignmentId, false);
            } catch (Exception e) {
                log.warn("Hau xu ly snippet {} that bai (bo qua): {}", codeId, e.getMessage());
            }
        };

        try {
            if (TransactionSynchronizationManager.isSynchronizationActive()) {
                TransactionSynchronizationManager.registerSynchronization(
                        new TransactionSynchronization() {
                            @Override
                            public void afterCommit() {
                                submitPostTask(task);
                            }
                        });
            } else {
                submitPostTask(task);
            }
        } catch (Exception e) {
            log.warn("Khong the dang ky hau xu ly cho snippet {}: {}", codeId, e.getMessage());
        }
    }

    /**
     * Nhan dien thuat toan bang LLM tren luong nen, sau do cap nhat snippet
     * trong mot transaction moi.
     */
    private void detectAlgorithmForSnippet(Integer codeId,
                                           String content,
                                           String language,
                                           String fileName) {
        String cacheKey = algorithmCacheKey(content, language);
        AlgorithmDetectionResult detected = algorithmCache.get(cacheKey);
        if (detected == null) {
            detected = algorithmDetectionService.detectAlgorithm(content, language);
            if (algorithmCache.size() >= ALGORITHM_CACHE_MAX) {
                algorithmCache.clear();
            }
            algorithmCache.put(cacheKey, detected);
        }
        final AlgorithmDetectionResult resolved = detected;
        transactionTemplate.execute(status -> {
            CodeSnippet fresh = snippetRepo.findById(codeId).orElse(null);
            if (fresh == null) {
                return null;
            }
            fresh.setAlgorithmName(resolved.algorithmName());
            fresh.setAlgorithmType(resolved.algorithmType());
            fresh.setProblemName(resolved.problemName());
            if (fresh.getStatus() == SnippetStatus.processed) {
                fresh.setProcessingNotes("Processed. Algo: " + resolved.algorithmName());
            }
            snippetRepo.save(fresh);
            return null;
        });
        log.info("AI detected algorithm for {}: {} / {} / {} (valid={})",
                fileName, resolved.algorithmName(), resolved.algorithmType(),
                resolved.problemName(), resolved.valid());
    }

    /**
     * Phan loai human/AI tren luong nen. Loi chi duoc log, khong anh huong
     * trang thai snippet.
     */
    private void classifySnippet(Integer codeId) {
        try {
            transactionTemplate.execute(status -> {
                CodeSnippet fresh = snippetRepo.findById(codeId).orElse(null);
                if (fresh == null) {
                    return null;
                }
                CodeFeatureMetrics metrics = metricsRepo.findByCodeSnippetId(codeId).orElse(null);
                if (metrics != null) {
                    aiOriginClassificationService.classifyAndSave(fresh, metrics);
                }
                return null;
            });
        } catch (Exception e) {
            log.warn("Phan loai AI cho snippet {} that bai (bo qua): {}", codeId, e.getMessage());
        }
    }

    /**
     * Tinh lai TF-IDF vector cho ca assignment o luong nen (chi de day du du
     * lieu, khong dung cho hien thi ket qua tuong dong).
     */
    private void refreshTfidfVectorsAsync(String assignmentId) {
        if (assignmentId == null || assignmentId.isBlank()) {
            return;
        }
        postProcessor.execute(() -> {
            try {
                List<CodeSnippet> snippets = transactionTemplate.execute(
                        tx -> cachedFindByAssignmentId(assignmentId));
                if (snippets == null || snippets.isEmpty()) {
                    return;
                }
                CodeSnippet target = null;
                for (CodeSnippet snippet : snippets) {
                    if (snippet.getNormalizedContent() != null
                            && !snippet.getNormalizedContent().isBlank()) {
                        target = snippet;
                    }
                }
                if (target == null) {
                    return;
                }
                plagiarismDetectionService.detectPlagiarism(
                        target.getNormalizedContent(), snippets);
            } catch (Exception e) {
                log.warn("TF-IDF refresh cho assignment {} that bai (bo qua): {}",
                        assignmentId, e.getMessage());
            }
        });
    }

    /**
     * Tinh feature metrics cho mot doan code bat ky (dung cho du doan on-the-fly
     * khi nguoi dung dan code truc tiep, khong qua upload).
     */
    public CodeFeatureMetrics extractFeatureMetrics(String code, String language) {
        return calculateMetrics(code, language);
    }

    /**
     * Tinh lai feature metrics cho toan bo snippet da xu ly (hoac mot assignment)
     * theo cong thuc moi nhat.
     *
     * <p>Dung khi bo feature thay doi (vi du them dac trung lexical/stylometric
     * o P2): cac cot moi trong DB se la NULL/0 voi du lieu cu, lam model hoc
     * sai. Ham nay thay the ban ghi metrics cu bang ban tinh lai. Khong dung
     * lai toan bo pipeline (AST, fingerprint, LLM) de tranh thay doi du lieu
     * khong lien quan.</p>
     *
     * @param assignmentId neu null/rong thi xu ly tat ca snippet da xu ly
     * @return so snippet da tinh lai thanh cong
     */
    public int recomputeFeatureMetrics(String assignmentId) {
        List<CodeSnippet> snippets;
        if (assignmentId == null || assignmentId.isBlank()) {
            snippets = findByStatusInTransaction(SnippetStatus.processed);
        } else {
            snippets = snippetRepo.findByAssignmentId(assignmentId);
        }
        if (snippets == null || snippets.isEmpty()) {
            return 0;
        }

        int updated = 0;
        for (CodeSnippet snippet : snippets) {
            if (snippet == null || snippet.getCodeId() == null) {
                continue;
            }
            try {
                Boolean ok = transactionTemplate.execute(status -> {
                    String code = snippet.getNormalizedContent() != null
                            ? snippet.getNormalizedContent() : snippet.getRawContent();
                    if (code == null || code.isBlank()) {
                        return Boolean.FALSE;
                    }
                    long start = System.currentTimeMillis();
                    CodeFeatureMetrics fresh = calculateMetrics(code, snippet.getLanguage());
                    fresh.setCodeSnippet(snippet);
                    fresh.setFeatureVersion(FEATURE_VERSION);
                    fresh.setCalculationTimeMs(BigDecimal.valueOf(System.currentTimeMillis() - start));

                    // update in place: bang co unique key (codesnippets_id).
                    // Neu xoa roi insert trong cung transaction, Hibernate co the
                    // sap xep INSERT truoc DELETE -> vi pham uq_feature_snippet.
                    metricsRepo.findByCodeSnippetId(snippet.getCodeId())
                            .ifPresent(existing -> fresh.setFeatureId(existing.getFeatureId()));
                    metricsRepo.save(fresh);
                    return Boolean.TRUE;
                });
                if (Boolean.TRUE.equals(ok)) {
                    updated++;
                }
            } catch (Exception e) {
                log.warn("Recompute feature metrics failed for snippet {}: {}",
                        snippet.getCodeId(), e.getMessage());
            }
        }
        log.info("Recomputed feature metrics for {}/{} snippets{}.",
                updated, snippets.size(),
                assignmentId == null || assignmentId.isBlank() ? "" : " (assignment=" + assignmentId + ")");
        return updated;
    }

    /**
     * Chạy các bước phân tích sau khi snippet đã được lưu với trạng thái {@code processed}:
     * so sánh với các snippet khác trong cùng assignment.
     *
     * <p>TF-IDF vector (không dùng cho hiển thị) đã được chuyển sang luồng nền
     * {@link #refreshTfidfVectorsAsync(String)} để không chặn kết quả.</p>
     */
    private void runPostProcessingAnalysis(CodeSnippet snippet, CodeFeatureMetrics metrics) {
        String assignmentId = snippet.getAssignmentId();
        if (assignmentId == null) {
            log.debug("Snippet {} has no assignmentId, skipping similarity comparison.", snippet.getCodeId());
            return;
        }

        // Chỉ tải snippet thuộc assignment hiện tại thay vì toàn bộ bảng.
        List<CodeSnippet> assignmentSnippets = cachedFindByAssignmentId(assignmentId);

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
    /**
     * Tinh dac trung. Public de test doc lap (khong can Spring context).
     */
    public CodeFeatureMetrics calculateMetrics(String code, String language) {
        CodeFeatureMetrics metrics = new CodeFeatureMetrics();

        if (code == null || code.isBlank()) {
            return createEmptyFeatureMetrics();
        }

        String normalized = code.replace("\r\n", "\n").replace("\r", "\n");
        String[] lines = normalized.split("\n", -1);
        int totalLines = lines.length;
        int nonWhitespaceLines = 0;
        int blankLines = 0;
        int totalChars = normalized.length();
        int whitespaceChars = 0;

        boolean pythonLike = isPythonLike(language);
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

        metrics.setLineCount(nonWhitespaceLines);
        metrics.setTotalLines(totalLines);
        metrics.setNonWhitespaceLines(nonWhitespaceLines);
        metrics.setBlankLineRatio(calculateRatio(blankLines, totalLines));
        metrics.setCommentRatio(calculateRatio(commentLines, Math.max(1, nonWhitespaceLines)));
        metrics.setCommentCountFeat(commentLines);
        metrics.setWhitespaceRatio(calculateRatio(whitespaceChars, totalChars));
        metrics.setAverageLineLength(calculateAverage(totalChars, Math.max(1, nonWhitespaceLines)));

        // ===== Code da loai comment/string: dung cho phan tich cu phap =====
        String sanitized = STRING_OR_COMMENT_PATTERN.matcher(normalized).replaceAll(" ");

        int functionCount = countMatches(FUNCTION_PATTERN.matcher(sanitized));
        int loopCount = countMatches(LOOP_PATTERN.matcher(sanitized));
        int conditionalCount = countMatches(CONDITIONAL_PATTERN.matcher(sanitized));
        int returnCount = countMatches(RETURN_PATTERN.matcher(sanitized));
        int classCount = countMatches(CLASS_PATTERN.matcher(sanitized));

        List<String> functionNames = extractFunctionNames(sanitized);
        List<String> classNames = extractClassNames(sanitized);
        List<String> variableNames = extractVariableNames(sanitized);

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
        metrics.setParameterCount(countParameters(sanitized));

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
        List<Integer> functionLengths = estimateFunctionLengths(sanitized);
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
        metrics.setFunctionNameLengthAvg(calculateFunctionNameLengthAvg(sanitized));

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
        TokenStats tokenStats = calculateTokenStats(sanitized);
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
        Matcher numericMatcher = NUMERIC_LITERAL_PATTERN.matcher(sanitized);
        while (numericMatcher.find()) {
            numericLiterals++;
            String value = numericMatcher.group();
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

    private boolean isPythonLike(String language) {
        if (language == null) return false;
        String lang = language.toLowerCase(Locale.ROOT);
        return lang.contains("python") || lang.equals("py");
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

    private static final Pattern SNAKE_CASE_PATTERN = Pattern.compile("^[a-z][a-z0-9_]*$");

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
        List<String> names = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        Matcher matcher = VARIABLE_DECLARATION_PATTERN.matcher(sanitized);
        while (matcher.find()) {
            String name = matcher.group(1);
            if (name == null || isKeyword(name, null)) continue;
            // Loai bo truong hop day la ten ham: type name(...)
            int after = matcher.end();
            if (after < sanitized.length() && sanitized.charAt(after) == '(') continue;
            if (seen.add(name)) names.add(name);
        }
        return names;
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

    private TokenStats calculateTokenStats(String sanitized) {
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
            if (Character.isLetter(token.charAt(0)) && !isKeyword(token, null)) {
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

        // 4) So sanh (fingerprint cache giam query lap lai).
        // NOTE: phai chay TUAN TU (khong parallelStream) vi Spring transaction la
        // thread-bound: cac worker thread cua common pool khong co session Hibernate
        // -> "Could not initialize proxy ... no session" va khong luu duoc cap
        // tuong dong. Lock per-cap van duoc giu trong calculateAndSave.
        candidates.forEach(otherSnippet -> {
            try {
                CodeFeatureMetrics otherMetrics = metricsMap.get(otherSnippet.getCodeId());
                if (otherMetrics == null) {
                    log.warn("Metrics not found for snippet {}, skipping comparison.", otherSnippet.getCodeId());
                    return;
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
        });
    }

    /**
     * Láº¥y {@link CodeFeatureMetrics} cá»§a snippet; tráº£ vá» {@code null} náº¿u khÃ´ng cÃ³ hoáº·c lá»—i.
     */
    /**
     * Cache in-memory TTL ngan cho danh sach snippet theo assignment.
     * Khong thay doi logic, chi giam query DB lap lai.
     */
    private List<CodeSnippet> cachedFindByAssignmentId(String assignmentId) {
        if (assignmentId == null || assignmentId.isBlank()) {
            return snippetRepo.findByAssignmentId(assignmentId);
        }
        CachedAssignmentSnippets cached = assignmentCache.get(assignmentId);
        if (cached != null && cached.expiresAt() > System.currentTimeMillis()) {
            return cached.value();
        }
        List<CodeSnippet> loaded = snippetRepo.findByAssignmentId(assignmentId);
        assignmentCache.put(assignmentId, new CachedAssignmentSnippets(loaded, System.currentTimeMillis() + ASSIGNMENT_CACHE_TTL_MS));
        return loaded;
    }

    private String algorithmCacheKey(String content, String language) {
        String safeContent = content == null ? "" : content;
        String safeLanguage = language == null ? "" : language;
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            md.update(safeLanguage.getBytes(StandardCharsets.UTF_8));
            md.update((byte) 0);
            md.update(safeContent.getBytes(StandardCharsets.UTF_8));
            byte[] digest = md.digest();
            StringBuilder sb = new StringBuilder(digest.length * 2);
            for (byte b : digest) {
                sb.append(String.format("%02x", b));
            }
            return sb.toString();
        } catch (Exception e) {
            return safeLanguage + "|" + safeContent.hashCode();
        }
    }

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
