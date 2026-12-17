package makko.dev.presentation.config;

import makko.dev.application.service.actor.ActorService;
import makko.dev.presentation.controller.ActorController;
import makko.dev.presentation.controller.SecurityController;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;

@WebMvcTest(controllers = {ActorController.class, SecurityController.class})
@ContextConfiguration(classes = SecurityConfigTest.TestConfiguration.class)
@Import(SecurityConfig.class)
@TestPropertySource(properties = {
        "ppa.security.require-auth=true",
        "ppa.security.password=test-password",
        "ppa.security.csrf-enabled=true"
})
class SecurityConfigTest {

    @Configuration(proxyBeanMethods = false)
    @Import({ActorController.class, SecurityController.class})
    static class TestConfiguration {
    }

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
    void relabelRequiresAdminRole() throws Exception {
        mvc.perform(post("/api/v1/actors/relabel")
                        .param("assignmentId", "DE_02")
                        .param("actorType", "ai")
                        .with(user("user").roles("USER"))
                        .with(csrf()))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("ADMIN duoc phep goi relabel")
    void adminCanRelabel() throws Exception {
        mvc.perform(post("/api/v1/actors/relabel")
                        .param("assignmentId", "DE_02")
                        .param("actorType", "ai")
                        .with(user("admin").roles("ADMIN"))
                        .with(csrf()))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("Tu choi request thay doi du lieu khi thieu CSRF token")
    void stateChangingRequestRequiresCsrfToken() throws Exception {
        mvc.perform(post("/api/v1/actors/relabel")
                        .param("assignmentId", "DE_02")
                        .param("actorType", "ai")
                        .with(user("admin").roles("ADMIN")))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Endpoint CSRF cap cookie va token cho SPA")
    void csrfBootstrapReturnsTokenAndCookie() throws Exception {
        mvc.perform(get("/api/v1/security/csrf").with(user("admin").roles("ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isNotEmpty());
    }
}
