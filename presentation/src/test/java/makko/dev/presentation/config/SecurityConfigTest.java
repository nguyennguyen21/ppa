package makko.dev.presentation.config;

import makko.dev.application.service.actor.ActorService;
import makko.dev.presentation.controller.ActorController;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = ActorController.class)
@Import(SecurityConfig.class)
@TestPropertySource(properties = "ppa.security.require-auth=true")
class SecurityConfigTest {

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private ActorService actorService;

    @Test
    @DisplayName("Khi bat auth, API can dang nhap")
    void apiRequiresAuthentication() throws Exception {
        mvc.perform(get("/api/v1/actors"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Endpoint quan tri relabel tu choi user khong phai ADMIN")
    @WithMockUser(username = "user", roles = "USER")
    void relabelRequiresAdminRole() throws Exception {
        mvc.perform(post("/api/v1/actors/relabel")
                        .param("assignmentId", "DE_02")
                        .param("actorType", "ai"))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("ADMIN duoc phep goi relabel")
    @WithMockUser(username = "admin", roles = "ADMIN")
    void adminCanRelabel() throws Exception {
        mvc.perform(post("/api/v1/actors/relabel")
                        .param("assignmentId", "DE_02")
                        .param("actorType", "ai"))
                .andExpect(status().isOk());
    }
}
