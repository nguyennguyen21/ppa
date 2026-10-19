package makko.dev.application.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.stereotype.Service;

@Service
public class AlgorithmDetectionService {

    private static final Logger log = LoggerFactory.getLogger(AlgorithmDetectionService.class);
    private final ChatModel chatModel;

    public AlgorithmDetectionService(ChatModel chatModel) {
        this.chatModel = chatModel;
    }

    public String detectAlgorithmName(String code, String language) {
        if (code == null || code.trim().isEmpty()) {
            return "Unknown";
        }

        // Optimize performance: Send only the first 1500 characters.
        // Algorithms are usually identifiable from the main function/loop structure.
        String codeSnippet = code.length() > 1500 ? code.substring(0, 1500) + "\n..." : code;
        String promptText = buildPrompt(codeSnippet, language);

        try {
            Prompt prompt = new Prompt(promptText);
            ChatResponse response = chatModel.call(prompt);

            if (response != null && response.getResult() != null && response.getResult().getOutput() != null) {
                // FIX: Use getText() instead of getContent() for Spring AI 1.0.0+ compatibility
                String result = response.getResult().getOutput().getText();

                if (result != null) {
                    // Clean up AI response: remove extra spaces and non-alphanumeric characters
                    return result.trim().replaceAll("[^a-zA-Z0-9]", "").trim();
                }
            }
        } catch (Exception e) {
            log.error("Error calling AI for algorithm detection: {}", e.getMessage());
        }

        return "Unknown";
    }

    // Extracted method to improve readability and satisfy IntelliJ inspection
    private String buildPrompt(String codeSnippet, String language) {
        return """
                You are an expert code analyzer. Analyze the following %s code snippet.
                Identify the PRIMARY algorithm or data structure pattern it implements.
                
                Common examples: BubbleSort, QuickSort, MergeSort, BinarySearch, LinearSearch,
                Dijkstra, BFS, DFS, Fibonacci, Factorial, LinkedList, HashMap, etc.
                
                RULES:
                1. If it is a generic script, utility, or Hello World, reply with GenericScript.
                2. If you cannot determine the algorithm, reply with Unknown.
                3. CRITICAL: Reply with ONLY the name of the algorithm. NO explanations, NO punctuation, NO extra text.
                
                Code:
                %s
                """.formatted(language != null ? language : "unknown", codeSnippet).trim();
    }
}