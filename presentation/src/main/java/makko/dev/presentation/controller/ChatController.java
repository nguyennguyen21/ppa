package makko.dev.presentation.controller;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/ai") // ThÃªm prefix /api/ Ä‘á»ƒ khá»›p vá»›i cáº¥u hÃ¬nh SecurityConfig Ä‘Ã£ cho phÃ©p truy cáº­p
public class ChatController {

    private final ChatClient chatClient;

    // Spring AI tá»± Ä‘á»™ng inject ChatClient.Builder dá»±a trÃªn cáº¥u hÃ¬nh Ollama
    public ChatController(ChatClient.Builder chatClientBuilder) {
        this.chatClient = chatClientBuilder.build();
    }

    /**
     * CÃ¡ch 1: DÃ¹ng POST Ä‘á»ƒ nháº­n prompt tá»« JSON Body (KhuyÃªn dÃ¹ng)
     * PhÃ¹ há»£p khi prompt dÃ i, cÃ³ nhiá»u dÃ²ng, hoáº·c tÃ­ch há»£p vá»›i Frontend/Postman
     */
    @PostMapping("/chat")
    public String chatWithPrompt(@RequestBody ChatRequest request) {
        return this.chatClient.prompt()
                .user(request.prompt())
                .call()
                .content();
    }

    /**
     * CÃ¡ch 2: Giá»¯ láº¡i GET Ä‘á»ƒ test nhanh trá»±c tiáº¿p trÃªn thanh Ä‘á»‹a chá»‰ trÃ¬nh duyá»‡t
     */
    @GetMapping("/chat")
    public String chatGet(@RequestParam(value = "message", defaultValue = "Xin chÃ o, báº¡n lÃ  ai?") String message) {
        return this.chatClient.prompt()
                .user(message)
                .call()
                .content();
    }

    /**
     * Record dÃ¹ng Ä‘á»ƒ map dá»¯ liá»‡u tá»« JSON Body gá»­i lÃªn
     * VÃ­ dá»¥ JSON: { "prompt": "HÃ£y giáº£i thÃ­ch vá» Spring Boot" }
     */
    public record ChatRequest(String prompt) {
    }
}

