package makko.dev.presentation.controller;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class ChatControllerTest {

    private MockMvc mvc;
    private ChatClient chatClient;

    @BeforeEach
    void setUp() {
        ChatClient.Builder builder = mock(ChatClient.Builder.class);
        chatClient = mock(ChatClient.class);
        when(builder.build()).thenReturn(chatClient);
        mvc = MockMvcBuilders.standaloneSetup(new ChatController(builder)).build();
    }

    @Test
    @DisplayName("POST /api/ai/chat tu choi prompt rong")
    void rejectBlankPrompt() throws Exception {
        mvc.perform(post("/api/ai/chat")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"prompt\":\"   \"}"))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(chatClient);
    }

    @Test
    @DisplayName("POST /api/ai/chat tu choi prompt qua dai")
    void rejectTooLongPrompt() throws Exception {
        String longPrompt = "a".repeat(4001);

        mvc.perform(post("/api/ai/chat")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"prompt\":\"" + longPrompt + "\"}"))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(chatClient);
    }
}
