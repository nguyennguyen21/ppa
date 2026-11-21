package makko.dev.application.service.classification;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Nhan dien thuat toan / nhom bai toan / ten bai toan bang LLM.
 *
 * <p>Cac sua loi quan trong so voi ban cu:</p>
 * <ul>
 *   <li><b>Khong con</b> {@code replaceAll("[^a-zA-Z0-9]", "")} — lenh nay xoa
 *       ca dau {@code =} va {@code _} cua format {@code ALGORITHM=..._TYPE=...},
 *       bien ket qua thanh mot chuoi khong the tach truong.</li>
 *   <li>Uu tien parse JSON; chi fallback sang regex khi LLM khong tra JSON.</li>
 *   <li>Validate algorithm/type voi danh sach hop le; neu sai format thi retry
 *       dung mot lan voi prompt chat hon.</li>
 *   <li>Khong cat code con 1500 ky tu. Voi file dai, gui head + tail de LLM
 *       van thay ca khai bao dau file va ham main cuoi file.</li>
 *   <li>Prompt duoc dieu chinh theo ngon ngu (C/C++/Java/Python...).</li>
 *   <li>Tra ve 3 truong rieng {@code algorithmName / algorithmType / problemName}
 *       thay vi mot chuoi gop.</li>
 * </ul>
 */
@Service
public class AlgorithmDetectionService {

    private static final Logger log = LoggerFactory.getLogger(AlgorithmDetectionService.class);

    /** So ky tu toi da gui cho LLM trong mot lan goi (head + tail). */
    private static final int MAX_CODE_CHARS = 12_000;
    private static final int HEAD_CHARS = 7_000;
    private static final int TAIL_CHARS = 4_000;
    private static final int MAX_CACHE_ENTRIES = 500;

    private static final Pattern FIELD_PATTERN = Pattern.compile(
            "ALGORITHM\\s*=\\s*([A-Za-z0-9_]+)\\s*_?\\s*"
                    + "TYPE\\s*=\\s*([A-Za-z0-9_]+)\\s*_?\\s*"
                    + "PROBLEM\\s*=\\s*([A-Za-z0-9_]+)",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern ASCII_IDENTIFIER = Pattern.compile("^[A-Za-z][A-Za-z0-9_]{0,79}$");

    /** Nhom bai toan hop le (khop voi prompt). */
    public static final Set<String> ALLOWED_TYPES = Set.of(
            "Sorting", "Searching", "Graph", "DynamicProgramming", "StringProcessing",
            "ArrayProcessing", "Mathematics", "DataStructure", "Backtracking", "Greedy",
            "Simulation", "Recursion", "InputOutput", "GeneralProgramming", "Unknown"
    );

    /**
     * Cac thuat toan duoc chap nhan. Day khong phai danh sach dong kin: LLM co
     * the tra ve thuat toan khac mien la ten van la ASCII identifier. Danh sach
     * nay chu yeu de phat hien output rac (vi du "Here", "The", "Answer").
     */
    public static final Set<String> KNOWN_ALGORITHMS = Set.of(
            "BubbleSort", "SelectionSort", "InsertionSort", "MergeSort", "QuickSort",
            "HeapSort", "CountingSort", "RadixSort", "ShellSort", "BucketSort",
            "BinarySearch", "LinearSearch", "TernarySearch", "BFS", "DFS", "Dijkstra",
            "BellmanFord", "FloydWarshall", "Kruskal", "Prim", "TopologicalSort",
            "DynamicProgramming", "Memoization", "Backtracking", "TwoPointers",
            "SlidingWindow", "Greedy", "Hashing", "Recursion", "BinaryTreeTraversal",
            "LinkedListOperations", "StackOperations", "QueueOperations", "MatrixTraversal",
            "StringMatching", "BruteForce", "PrefixSum", "UnionFind", "BinarySearchTree",
            "SegmentTree", "FenwickTree", "Trie", "Heap", "HashMap", "GenericScript",
            "EuclideanAlgorithm", "SieveOfEratosthenes", "Kadane", "Manacher", "KMP",
            "RabinKarp", "ZAlgorithm", "FloodFill", "BitManipulation", "Unknown"
    );

    private final ChatModel chatModel;
    private final ObjectMapper objectMapper = new ObjectMapper();

    // Cache ket qua theo hash noi dung code (on-the-fly, khong persist).
    private final Map<String, AlgorithmDetectionResult> cache = new ConcurrentHashMap<>();

    public AlgorithmDetectionService(ChatModel chatModel) {
        this.chatModel = chatModel;
    }

    /**
     * Ket qua nhan dien co cau truc. {@code valid=false} nghia la LLM tra ve
     * du lieu khong dat rang buoc; noi goi co the van dung gia tri fallback.
     */
    public record AlgorithmDetectionResult(
            String algorithmName,
            String algorithmType,
            String problemName,
            String rawResponse,
            boolean valid
    ) {
        public static AlgorithmDetectionResult unknown(String raw) {
            return new AlgorithmDetectionResult("Unknown", "Unknown", "Unknown", raw, false);
        }

        /** Ten gop de tuong thich voi cot {@code algorithm_name} cu. */
        public String legacyName() {
            return algorithmName == null ? "Unknown" : algorithmName;
        }

        /** Chuoi gop day du, chi dung de log/response. */
        public String compact() {
            return "ALGORITHM=" + algorithmName + "_TYPE=" + algorithmType + "_PROBLEM=" + problemName;
        }
    }

    /**
     * API cu: tra ve ten thuat toan. Giu nguyen de khong pha vo noi goi hien co.
     */
    public String detectAlgorithmName(String code, String language) {
        AlgorithmDetectionResult result = detectAlgorithm(code, language);
        return result.legacyName();
    }

    /**
     * Nhan dien day du 3 truong. Khong nem exception ra ngoai: loi LLM duoc log
     * va tra ve ket qua {@code Unknown}.
     */
    public AlgorithmDetectionResult detectAlgorithm(String code, String language) {
        if (code == null || code.trim().isEmpty()) {
            return AlgorithmDetectionResult.unknown("empty-code");
        }

        String languageKey = language == null ? "" : language.toLowerCase(Locale.ROOT);
        String cacheKey = sha256(code + "|" + languageKey);
        AlgorithmDetectionResult cached = cache.get(cacheKey);
        if (cached != null) {
            log.debug("Algorithm cache hit for {}", cacheKey.substring(0, 8));
            return cached;
        }

        String preparedCode = prepareCode(code);
        AlgorithmDetectionResult result = callModel(preparedCode, language, false);
        if (!result.valid()) {
            log.warn("Algorithm output invalid ({}), retrying once with stricter prompt.",
                    abbreviate(result.rawResponse()));
            result = callModel(preparedCode, language, true);
        }

        if (cache.size() < MAX_CACHE_ENTRIES) {
            cache.put(cacheKey, result);
        }
        return result;
    }

    // =====================================================================
    // GOI LLM + PARSE
    // =====================================================================

    private AlgorithmDetectionResult callModel(String code, String language, boolean strictRetry) {
        String promptText = buildPrompt(code, language, strictRetry);
        String raw = null;
        try {
            ChatResponse response = chatModel.call(new Prompt(promptText));
            if (response != null && response.getResult() != null
                    && response.getResult().getOutput() != null) {
                raw = response.getResult().getOutput().getText();
            }
        } catch (Exception e) {
            log.error("Error calling AI for algorithm detection: {}", e.getMessage());
            return AlgorithmDetectionResult.unknown("llm-error: " + e.getMessage());
        }
        if (raw == null || raw.isBlank()) {
            return AlgorithmDetectionResult.unknown(raw);
        }
        return parse(raw);
    }

    /**
     * Parse output LLM: JSON truoc, regex format cu sau. Khong xoa ky tu.
     */
    AlgorithmDetectionResult parse(String raw) {
        String cleaned = stripMarkdownFences(raw == null ? "" : raw.trim());

        // 1) JSON (uu tien)
        String jsonCandidate = extractJsonObject(cleaned);
        if (jsonCandidate != null) {
            try {
                JsonNode node = objectMapper.readTree(jsonCandidate);
                String algorithm = textOf(node, "algorithm", "algorithmName", "algorithm_name");
                String type = textOf(node, "type", "problemType", "problem_type", "category");
                String problem = textOf(node, "problem", "problemName", "problem_name", "task");
                AlgorithmDetectionResult parsed = normalize(algorithm, type, problem, raw);
                if (parsed.valid()) {
                    return parsed;
                }
                // JSON dung cu phap nhung gia tri sai -> thu regex ben duoi.
                log.debug("JSON parsed but values invalid: {}", parsed.compact());
            } catch (Exception e) {
                log.debug("LLM output is not valid JSON: {}", e.getMessage());
            }
        }

        // 2) Fallback: format ALGORITHM=x_TYPE=y_PROBLEM=z (khong xoa '=' hoac '_')
        Matcher m = FIELD_PATTERN.matcher(cleaned);
        if (m.find()) {
            return normalize(m.group(1), m.group(2), m.group(3), raw);
        }

        // 3) Fallback cuoi: chi co mot identifier tren dong dau
        String firstLine = cleaned.split("\\R", 2)[0].trim();
        if (ASCII_IDENTIFIER.matcher(firstLine).matches()) {
            return normalize(firstLine, "Unknown", "Unknown", raw);
        }

        return AlgorithmDetectionResult.unknown(raw);
    }

    private AlgorithmDetectionResult normalize(String algorithm,
                                               String type,
                                               String problem,
                                               String raw) {
        String alg = sanitizeIdentifier(algorithm);
        String typ = sanitizeType(type);
        String prob = sanitizeIdentifier(problem);

        if (alg == null) {
            return AlgorithmDetectionResult.unknown(raw);
        }

        boolean valid = typ != null && prob != null;
        String normalizedType = typ != null ? typ : "Unknown";
        String normalizedProblem = prob != null ? prob : "Unknown";

        // Neu LLM tra ve ten thuat toan la tu tieng Anh thong thuong (khong phai
        // thuat toan va cung khong nam trong danh sach), ha xuong Unknown de
        // tranh luu rac vao DB. Van giu type/problem neu chung hop le.
        boolean known = KNOWN_ALGORITHMS.contains(alg);
        if (!known && !alg.endsWith("Sort") && !alg.endsWith("Search")
                && !alg.endsWith("Traversal") && !alg.endsWith("Algorithm")
                && !alg.endsWith("DP") && !alg.equals("Unknown")) {
            valid = false;
        }

        return new AlgorithmDetectionResult(alg, normalizedType, normalizedProblem, raw, valid);
    }

    private String textOf(JsonNode node, String... keys) {
        for (String key : keys) {
            JsonNode value = node.get(key);
            if (value != null && !value.isNull()) {
                String text = value.asText();
                if (text != null && !text.isBlank()) {
                    return text;
                }
            }
        }
        return null;
    }

    private String sanitizeIdentifier(String value) {
        if (value == null) {
            return null;
        }
        String v = value.trim();
        if (v.isEmpty()) {
            return null;
        }
        // Giu nguyen cac ky tu ASCII; thay khoang trang/gach ngang bang '_'.
        v = v.replaceAll("[^A-Za-z0-9_]", "");
        if (v.isEmpty()) {
            return null;
        }
        if (!ASCII_IDENTIFIER.matcher(v).matches()) {
            return null;
        }
        // Chuan hoa PascalCase cho ten thuat toan/bai toan.
        return Character.toUpperCase(v.charAt(0)) + v.substring(1);
    }

    private String sanitizeType(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String v = value.trim().replaceAll("[^A-Za-z]", "");
        if (v.isEmpty()) {
            return null;
        }
        for (String allowed : ALLOWED_TYPES) {
            if (allowed.equalsIgnoreCase(v)) {
                return allowed;
            }
        }
        // Chap nhan alias pho bien.
        String lower = v.toLowerCase(Locale.ROOT);
        if (lower.contains("sort")) return "Sorting";
        if (lower.contains("search")) return "Searching";
        if (lower.contains("graph") || lower.contains("path")) return "Graph";
        if (lower.contains("dynamic") || lower.contains("dp")) return "DynamicProgramming";
        if (lower.contains("string")) return "StringProcessing";
        if (lower.contains("array") || lower.contains("list")) return "ArrayProcessing";
        if (lower.contains("math") || lower.contains("number")) return "Mathematics";
        if (lower.contains("structure") || lower.contains("tree") || lower.contains("stack")
                || lower.contains("queue")) return "DataStructure";
        if (lower.contains("backtrack")) return "Backtracking";
        if (lower.contains("greedy")) return "Greedy";
        if (lower.contains("recurs")) return "Recursion";
        if (lower.contains("input") || lower.contains("output")) return "InputOutput";
        if (lower.contains("simulation")) return "Simulation";
        return null;
    }

    private String extractJsonObject(String text) {
        int start = text.indexOf('{');
        int end = text.lastIndexOf('}');
        if (start >= 0 && end > start) {
            return text.substring(start, end + 1);
        }
        return null;
    }

    private String stripMarkdownFences(String text) {
        String t = text.trim();
        if (t.startsWith("```")) {
            int firstNewline = t.indexOf('\n');
            if (firstNewline >= 0) {
                t = t.substring(firstNewline + 1);
            }
            if (t.endsWith("```")) {
                t = t.substring(0, t.length() - 3);
            }
        }
        return t.trim();
    }

    private String prepareCode(String code) {
        if (code.length() <= MAX_CODE_CHARS) {
            return code;
        }
        int head = Math.min(HEAD_CHARS, code.length());
        int tail = Math.min(TAIL_CHARS, code.length() - head);
        return code.substring(0, head)
                + "\n\n// ... (middle omitted: " + (code.length() - head - tail) + " chars) ...\n\n"
                + code.substring(code.length() - tail);
    }

    private String abbreviate(String value) {
        if (value == null) return "null";
        String oneLine = value.replaceAll("\\s+", " ").trim();
        return oneLine.length() <= 160 ? oneLine : oneLine.substring(0, 160) + "...";
    }

    private static String sha256(String input) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] bytes = md.digest(input.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder(bytes.length * 2);
            for (byte b : bytes) sb.append(String.format("%02x", b));
            return sb.toString();
        } catch (NoSuchAlgorithmException e) {
            return Integer.toHexString(input.hashCode());
        }
    }

    // =====================================================================
    // PROMPT
    // =====================================================================

    private String buildPrompt(String codeSnippet, String language, boolean strictRetry) {
        String lang = (language != null && !language.isBlank()) ? language : "unknown";
        String languageHint = languageHint(lang);
        String outputFormat = strictRetry
                ? """
                  YOUR PREVIOUS ANSWER WAS INVALID. Reply with ONLY this JSON object and nothing else:
                  {"algorithm":"BubbleSort","type":"Sorting","problem":"SapXepMangTangDan"}
                  """
                : """
                  Return ONLY one JSON object, no Markdown, no explanation:
                  {"algorithm":"<algorithm>","type":"<type>","problem":"<problem>"}
                  """;

        return ("""
                You are an expert %s source-code classifier.

                TASK
                1) Identify the primary algorithm actually implemented in the code.
                2) Pick exactly one problem type from the allowed list.
                3) Give a concise ASCII PascalCase name for the programming task.

                ALLOWED TYPES:
                %s

                RULES
                - Base the decision on control flow, data structures and actual operations,
                  not on comments, file names or variable names.
                - If several algorithms appear, choose the one that solves the main task.
                - If the code only prints a greeting or is a generic utility, use
                  algorithm=GenericScript, type=GeneralProgramming, problem=Unknown.
                - If evidence is insufficient, use Unknown for the fields you cannot infer.
                - algorithm/type/problem must contain only ASCII letters, digits and underscores.
                - Do not invent constraints, problem statements or judge identities.
                %s

                OUTPUT FORMAT
                %s

                LANGUAGE: %s
                %s

                SOURCE CODE:
                %s
                """).formatted(
                lang,
                String.join(", ", new LinkedHashSet<>(ALLOWED_TYPES)),
                languageHint,
                outputFormat,
                lang,
                languageHint,
                codeSnippet == null ? "" : codeSnippet
        ).trim();
    }

    private String languageHint(String language) {
        String lang = language.toLowerCase(Locale.ROOT);
        if (lang.contains("cpp") || lang.equals("c") || lang.contains("c++") || lang.contains("cc")) {
            return "Language notes: this is C/C++. Look for std:: usage, range-based for, "
                    + "auto/constexpr, manual memory management and iostream/cstdio I/O.";
        }
        if (lang.contains("java")) {
            return "Language notes: this is Java. Look for class/interface structure, "
                    + "collections (ArrayList/HashMap), streams and exception handling.";
        }
        if (lang.contains("py") || lang.contains("python")) {
            return "Language notes: this is Python. Look for def/class structure, "
                    + "list/dict/set comprehensions, itertools and indentation-based blocks.";
        }
        if (lang.contains("js") || lang.contains("javascript") || lang.contains("ts")) {
            return "Language notes: this is JavaScript/TypeScript. Look for function/arrow "
                    + "functions, array methods and module structure.";
        }
        return "";
    }
}
