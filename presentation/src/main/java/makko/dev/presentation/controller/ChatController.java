package makko.dev.presentation.controller;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/ai")
public class ChatController {

    private static final int MAX_PROMPT_CHARS = 4000;

    private final ChatClient chatClient;

    // Spring AI tu dong inject ChatClient.Builder dua tren cau hinh Ollama
    public ChatController(ChatClient.Builder chatClientBuilder) {
        this.chatClient = chatClientBuilder.build();
    }

    /**
     * Nhan prompt tu JSON body.
     * Gioi han do dai prompt de giam nguy co lam dung tai nguyen AI.
     */
    @PostMapping("/chat")
    public String chatWithPrompt(@RequestBody ChatRequest request) {
        String prompt = request == null ? null : request.prompt();
        if (prompt == null || prompt.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Prompt must not be blank");
        }
        if (prompt.length() > MAX_PROMPT_CHARS) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Prompt is too long (max " + MAX_PROMPT_CHARS + " characters)");
        }
        return this.chatClient.prompt()
                .user(prompt)
                .call()
                .content();
    }

    /**
     * JSON body: { "prompt": "..." }
     */
    public record ChatRequest(String prompt) {
    }
}
