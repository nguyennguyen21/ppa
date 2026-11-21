package makko.dev.application.service.classification;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * LLM-as-judge cho truong hop model file-level khong chac chan.
 *
 * <p>Chi duoc goi khi {@code P(AI)} nam trong khoang khong chac chan hoac model
 * chua train, de giam chi phi va do tre. Ket qua duoc cache theo SHA-256 cua
 * code + ngon ngu. Loi LLM khong bao gio lam hong request: tra ve
 * {@code valid=false} va noi goi giu nguyen ket qua cu.</p>
 */
@Service
public class AiOriginLlmJudgeService {

    private static final Logger log = LoggerFactory.getLogger(AiOriginLlmJudgeService.class);
    private static final int MAX_CACHE_ENTRIES = 300;
    private static final int HEAD_CHARS = 6_000;
    private static final int TAIL_CHARS = 3_000;

    private final ChatModel chatModel;
    private final ObjectMapper objectMapper = new ObjectMapper();
    private final boolean enabled;
    private final Map<String, JudgeResult> cache = new ConcurrentHashMap<>();

    public AiOriginLlmJudgeService(ChatModel chatModel,
                                @Value("${ppa.ml.judge-enabled:false}") boolean enabled) {
        this.chatModel = chatModel;
        this.enabled = enabled;
    }

    public record JudgeResult(String origin, double confidence, String reason, boolean valid) {
        public static JudgeResult unavailable() {
            return new JudgeResult("uncertain", 0.0, "judge-disabled-or-failed", false);
        }
    }

    public boolean isEnabled() {
        return enabled;
    }

    /**
     * Phan xet mot doan code. Tra ve {@code uncertain} neu khong goi duoc LLM
     * hoac output khong hop le.
     */
    public JudgeResult judge(String code, String language) {
        if (!enabled) {
            return JudgeResult.unavailable();
        }
        if (code == null || code.isBlank()) {
            return JudgeResult.unavailable();
        }

        String key = sha256(code + "|" + (language == null ? "" : language));
        JudgeResult cached = cache.get(key);
        if (cached != null) {
            return cached;
        }

        try {
            ChatResponse response = chatModel.call(new Prompt(buildPrompt(code, language)));
            String raw = (response != null && response.getResult() != null
                    && response.getResult().getOutput() != null)
                    ? response.getResult().getOutput().getText() : null;
            JudgeResult result = parse(raw);
            if (cache.size() < MAX_CACHE_ENTRIES) {
                cache.put(key, result);
            }
            return result;
        } catch (Exception e) {
            log.warn("AI-origin judge failed: {}", e.getMessage());
            return JudgeResult.unavailable();
        }
    }

    JudgeResult parse(String raw) {
        if (raw == null || raw.isBlank()) {
            return JudgeResult.unavailable();
        }
        String cleaned = raw.trim();
        int start = cleaned.indexOf('{');
        int end = cleaned.lastIndexOf('}');
        if (start >= 0 && end > start) {
            try {
                JsonNode node = objectMapper.readTree(cleaned.substring(start, end + 1));
                String origin = node.path("origin").asText("uncertain").toLowerCase();
                double confidence = node.path("confidence").asDouble(0.0);
                String reason = node.path("reason").asText("");
                if (!origin.equals("ai") && !origin.equals("human") && !origin.equals("uncertain")) {
                    origin = "uncertain";
                }
                return new JudgeResult(origin,
                        Math.max(0.0, Math.min(1.0, confidence)),
                        reason.length() > 300 ? reason.substring(0, 300) : reason,
                        !origin.equals("uncertain"));
            } catch (Exception e) {
                log.debug("Judge output is not valid JSON: {}", e.getMessage());
            }
        }
        String lower = cleaned.toLowerCase();
        if (lower.contains(" ai") || lower.startsWith("ai")) {
            return new JudgeResult("ai", 0.6, cleaned, true);
        }
        if (lower.contains("human") || lower.contains("nguoi")) {
            return new JudgeResult("human", 0.6, cleaned, true);
        }
        return JudgeResult.unavailable();
    }

    private String buildPrompt(String code, String language) {
        String prepared = code.length() <= HEAD_CHARS + TAIL_CHARS
                ? code
                : code.substring(0, HEAD_CHARS)
                + "\n\n// ... middle omitted ...\n\n"
                + code.substring(code.length() - TAIL_CHARS);

        return ("""
                You are a strict code-forensics judge. Decide whether the source code below
                was written by a human student or generated by an AI assistant.

                Consider: identifier naming, comment style, error handling, formatting
                consistency, use of modern language features, and whether the solution looks
                template-generated. Do not use the file name. Do not invent facts.

                Return ONLY one JSON object:
                {"origin":"ai|human|uncertain","confidence":0.0,"reason":"short explanation"}

                Use "uncertain" when evidence is genuinely mixed or the snippet is too short.

                LANGUAGE: %s

                SOURCE CODE:
                %s
                """).formatted(language == null ? "unknown" : language, prepared).trim();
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
}
