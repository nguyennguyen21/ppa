package makko.dev.application.service.ai;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class AlgorithmDetectionService {

    private static final Logger log = LoggerFactory.getLogger(AlgorithmDetectionService.class);
    private final ChatModel chatModel;

    // Cache ket qua theo hash noi dung code (on-the-fly, khong persist)
    private final Map<String, String> cache = new ConcurrentHashMap<>();

    public AlgorithmDetectionService(ChatModel chatModel) {
        this.chatModel = chatModel;
    }

    public String detectAlgorithmName(String code, String language) {
        if (code == null || code.trim().isEmpty()) {
            return "Unknown";
        }

        String cacheKey = sha256(code + "|" + (language == null ? "" : language));
        String cached = cache.get(cacheKey);
        if (cached != null) {
            log.debug("Algorithm cache hit for {}", cacheKey.substring(0, 8));
            return cached;
        }

        String codeSnippet = code.length() > 1500 ? code.substring(0, 1500) + "\n..." : code;
        String promptText = buildPrompt(codeSnippet, language);

        String result = "Unknown";
        try {
            Prompt prompt = new Prompt(promptText);
            ChatResponse response = chatModel.call(prompt);

            if (response != null && response.getResult() != null && response.getResult().getOutput() != null) {
                String raw = response.getResult().getOutput().getText();
                if (raw != null) {
                    result = raw.trim().replaceAll("[^a-zA-Z0-9]", "").trim();
                    if (result.isEmpty()) result = "Unknown";
                }
            }
        } catch (Exception e) {
            log.error("Error calling AI for algorithm detection: {}", e.getMessage());
        }

        cache.put(cacheKey, result);
        return result;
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

    private String buildPrompt(String codeSnippet, String language) {
        return """
            You are an expert C/C++ programming problem classifier
            specializing in source-code analysis.

            YOUR TASK:
            Analyze the provided source code and identify:
            1. The primary algorithm actually implemented.
            2. The main problem category.
            3. A concise name describing the programming problem.

            Programming language: %s

            ============================================================
            CLASSIFICATION RULES
            ============================================================

            1. ALGORITHM IDENTIFICATION

            Identify the primary algorithm based on the actual
            operations, control flow, data structures, and logic
            implemented in the source code.

            Possible algorithms include:
            BubbleSort, SelectionSort, InsertionSort, MergeSort,
            QuickSort, HeapSort, CountingSort, RadixSort,
            BinarySearch, LinearSearch, BFS, DFS, Dijkstra,
            BellmanFord, FloydWarshall, Kruskal, Prim,
            TopologicalSort, DynamicProgramming, Backtracking,
            TwoPointers, SlidingWindow, Greedy, Hashing,
            Recursion, BinaryTreeTraversal, LinkedListOperations,
            StackOperations, QueueOperations, MatrixTraversal,
            StringMatching, BruteForce, PrefixSum, UnionFind,
            and other clearly identifiable algorithms.

            These examples are not an exhaustive list.
            Select the most specific algorithm supported by the code.

            Do not identify an algorithm solely from:
            - Comments or documentation.
            - Function names or variable names.
            - Included libraries or imported headers.
            - The presence of a data structure without evidence
              that a particular algorithm is implemented.

            Analyze the actual implementation.
            If multiple algorithms are present, select the primary
            algorithm that solves the main task.
            If no specific algorithm can be established, use Unknown.

            2. PROBLEM TYPE

            Select exactly one primary category from:

            Sorting,
            Searching,
            Graph,
            DynamicProgramming,
            StringProcessing,
            ArrayProcessing,
            Mathematics,
            DataStructure,
            Backtracking,
            Greedy,
            Simulation,
            Recursion,
            InputOutput,
            GeneralProgramming,
            Unknown.

            Choose the category according to the main task,
            not merely the data structures used internally.

            Examples:
            - Sorting an array: Sorting.
            - Finding an element: Searching.
            - Finding a shortest path: Graph.
            - Calculating Fibonacci using memoization: DynamicProgramming.
            - Reversing a string: StringProcessing.
            - Calculating a factorial recursively: Recursion.
            - Implementing a stack: DataStructure.
            - Performing a basic input/output operation: InputOutput.

            3. SPECIFIC PROBLEM NAME

            Generate a concise, descriptive name for the task
            that can reasonably be inferred from the source code.

            Use ASCII PascalCase without spaces or accents.

            Examples:
            SapXepMangTangDan,
            SapXepMangGiamDan,
            TimViTriPhanTuTrongMang,
            TimDuongDiNganNhat,
            DuyetDoThiTheoChieuRong,
            DemSoNguyenTo,
            TinhGiaiThua,
            TinhDayFibonacci,
            DaoNguocChuoi,
            KiemTraSoNguyenTo,
            TimUocChungLonNhat,
            ChuyenDoiCoSo,
            QuanLyDanhSachLienKet.

            The problem name must describe the task, not simply
            repeat the algorithm name.

            Do not invent:
            - Input constraints or output requirements.
            - A problem statement that is not present in the code.
            - Story details or an online judge problem identity.
            - A specific task when the source code does not provide
              sufficient evidence.

            If the exact task is uncertain but the general task
            is clear, use the most conservative descriptive name.
            If the task itself cannot be determined reliably,
            use Unknown.

            4. SPECIAL CASES AND UNCERTAINTY

            - If the code is empty, incomplete, or insufficient
              to identify the main logic, use Unknown for any
              field that cannot be determined reliably.
            - If the program only prints Hello World or performs
              a generic utility operation, use:
              ALGORITHM=GenericScript_TYPE=GeneralProgramming_PROBLEM=Unknown
            - If the code contains multiple independent tasks,
              classify the main task indicated by the entry point
              and the primary execution flow.
            - If an algorithm is partially implemented, do not
              assume that the intended algorithm is fully working.
              Classify only what the code supports.
            - Do not claim certainty about the original assignment
              when only source code is available.

            5. OUTPUT FORMAT

            Return exactly one line using this format:

            ALGORITHM=<algorithm>_TYPE=<problem_type>_PROBLEM=<problem_name>

            Examples:

            ALGORITHM=BubbleSort_TYPE=Sorting_PROBLEM=SapXepMangTangDan

            ALGORITHM=BinarySearch_TYPE=Searching_PROBLEM=TimViTriPhanTuTrongMang

            ALGORITHM=Dijkstra_TYPE=Graph_PROBLEM=TimDuongDiNganNhat

            ALGORITHM=Unknown_TYPE=Unknown_PROBLEM=Unknown

            OUTPUT REQUIREMENTS:
            - Return exactly one line.
            - Use only ASCII letters, digits, and underscores.
            - Do not include spaces in the output.
            - Do not include explanations, Markdown, or extra text.
            - Use the exact field labels ALGORITHM, TYPE, and PROBLEM.
            - Do not omit any field.
            - Do not add additional fields.

            SOURCE CODE:
            %s
            """.formatted(
                language != null && !language.isBlank()
                        ? language
                        : "unknown",
                codeSnippet != null
                        ? codeSnippet
                        : ""
        ).trim();
    }
}
