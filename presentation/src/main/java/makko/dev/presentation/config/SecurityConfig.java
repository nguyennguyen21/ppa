package makko.dev.presentation.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.HeadersConfigurer; // <-- Thêm import này
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.security.web.csrf.CsrfTokenRequestAttributeHandler;
import org.springframework.security.web.csrf.CsrfTokenRequestHandler;
import org.springframework.security.web.csrf.XorCsrfTokenRequestAttributeHandler;
import org.springframework.util.StringUtils;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.function.Supplier;

/**
 * Cau hinh bao mat HTTP.
 *
 * <p>Mac dinh giu che do dev (mo tat ca endpoint) de khong lam hong moi truong
 * hien tai. Khi trien khai nhieu nguoi dung, bat
 * {@code ppa.security.require-auth=true} va cung cap
 * {@code ppa.security.username}/{@code ppa.security.password}; khi do toan bo
 * {@code /api/**} yeu cau xac thuc HTTP Basic.</p>
 */
@Configuration
@EnableWebSecurity
public class SecurityConfig {

    private static final Logger log = LoggerFactory.getLogger(SecurityConfig.class);

    @Bean
    public SecurityFilterChain securityFilterChain(
            HttpSecurity http,
            @Value("${ppa.security.require-auth:false}") boolean requireAuth,
            @Value("${ppa.security.h2-console-enabled:false}") boolean h2ConsoleEnabled,
            @Value("${ppa.security.csrf-enabled:false}") boolean csrfEnabled) throws Exception {

        if (!requireAuth) {
            log.warn("ppa.security.require-auth=false: API dang mo cho moi nguoi. "
                    + "Chi dung cho dev; dat PPA_SECURITY_PASSWORD va require-auth=true khi trien khai.");
        }
        if (!csrfEnabled) {
            log.warn("ppa.security.csrf-enabled=false: CSRF protection dang tat. "
                    + "API dung HTTP Basic nen rui ro thap hon cookie, nhung nen bat khi co the.");
        }
        if (h2ConsoleEnabled) {
            log.warn("ppa.security.h2-console-enabled=true: H2 console duoc mo. "
                    + "Chi bat trong moi truong dev va khong bao gio o production.");
        }

        http
                .csrf(csrf -> {
                    if (csrfEnabled) {
                        csrf.csrfTokenRepository(CookieCsrfTokenRepository.withHttpOnlyFalse())
                                .csrfTokenRequestHandler(new SpaCsrfTokenRequestHandler());
                    } else {
                        csrf.disable();
                    }
                })
                // H2 console can frame; production mac dinh DENY frame de chong clickjacking.
                .headers(headers -> {
                    if (h2ConsoleEnabled) {
                        headers.frameOptions(HeadersConfigurer.FrameOptionsConfig::disable);
                    } else {
                        headers.frameOptions(HeadersConfigurer.FrameOptionsConfig::deny);
                    }
                })
                .sessionManagement(session ->
                        session.sessionCreationPolicy(SessionCreationPolicy.STATELESS));

        if (requireAuth) {
            http
                    .authorizeHttpRequests(auth -> {
                        if (h2ConsoleEnabled) {
                            auth.requestMatchers("/h2-console/**").permitAll();
                        } else {
                            auth.requestMatchers("/h2-console/**").denyAll();
                        }
                        auth
                                // Tac vu quan tri / ton tai nguyen: chi ADMIN.
                                .requestMatchers("/api/v1/ml/**").hasRole("ADMIN")
                                .requestMatchers("/api/v1/actors/relabel").hasRole("ADMIN")
                                .requestMatchers(HttpMethod.POST, "/api/v1/snippets/upload").hasRole("ADMIN")
                                .requestMatchers(HttpMethod.POST, "/api/v1/jobs/analysis").hasRole("ADMIN")
                                .requestMatchers(HttpMethod.POST, "/api/v1/similarity/calculate/**").hasRole("ADMIN")
                                .requestMatchers(HttpMethod.POST, "/api/v1/plagiarism/**").hasRole("ADMIN")
                                .requestMatchers("/api/ai/**").hasRole("ADMIN")
                                // API nghiep vu con lai yeu cau dang nhap.
                                .requestMatchers("/api/**").authenticated()
                                // Tai nguyen tinh/trang chu van mo de giao dien hoat dong.
                                .anyRequest().permitAll();
                    })
                    .httpBasic(Customizer.withDefaults());
        } else {
            http.authorizeHttpRequests(auth -> {
                if (h2ConsoleEnabled) {
                    auth.requestMatchers("/h2-console/**").permitAll();
                } else {
                    auth.requestMatchers("/h2-console/**").denyAll();
                }
                auth
                        .requestMatchers("/api/**").permitAll()   // Chi dung khi dev
                        .anyRequest().permitAll();
            });
        }

        return http.build();
    }

    /**
     * Chi tao user trong bo nho khi bat xac thuc. Mat khau phai duoc cung cap
     * qua cau hinh; khong dat mat khau mac dinh de tranh mo cong voi mat khau
     * yeu.
     */
    @Bean
    @ConditionalOnProperty(name = "ppa.security.require-auth", havingValue = "true")
    public UserDetailsService userDetailsService(
            @Value("${ppa.security.username:admin}") String username,
            @Value("${ppa.security.password:}") String password,
            PasswordEncoder passwordEncoder) {
        if (password == null || password.isBlank()) {
            throw new IllegalStateException(
                    "ppa.security.require-auth=true nhung ppa.security.password dang trong. "
                            + "Hay dat mat khau qua bien moi truong PPA_SECURITY_PASSWORD.");
        }
        return new InMemoryUserDetailsManager(
                User.withUsername(username)
                        .password(passwordEncoder.encode(password))
                        .roles("ADMIN")
                        .build());
    }

    @Bean
    @ConditionalOnProperty(name = "ppa.security.require-auth", havingValue = "true")
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    /** Supports the raw XSRF-TOKEN cookie/header used by the same-origin SPA. */
    static final class SpaCsrfTokenRequestHandler implements CsrfTokenRequestHandler {
        private final CsrfTokenRequestHandler plain = new CsrfTokenRequestAttributeHandler();
        private final CsrfTokenRequestHandler xor = new XorCsrfTokenRequestAttributeHandler();

        @Override
        public void handle(HttpServletRequest request, HttpServletResponse response,
                           Supplier<CsrfToken> csrfToken) {
            this.xor.handle(request, response, csrfToken);
            csrfToken.get(); // Materialize the deferred token so the repository writes the cookie.
        }

        @Override
        public String resolveCsrfTokenValue(HttpServletRequest request, CsrfToken csrfToken) {
            String headerValue = request.getHeader(csrfToken.getHeaderName());
            return StringUtils.hasText(headerValue)
                    ? this.plain.resolveCsrfTokenValue(request, csrfToken)
                    : this.xor.resolveCsrfTokenValue(request, csrfToken);
        }
    }
}
