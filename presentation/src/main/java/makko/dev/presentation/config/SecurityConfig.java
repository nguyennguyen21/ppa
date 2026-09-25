package makko.dev.presentation.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.HeadersConfigurer; // <-- ThÃªm import nÃ y
import org.springframework.security.web.SecurityFilterChain;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/h2-console/**").permitAll() // Cho phÃ©p truy cáº­p giao diá»‡n H2 Database
                        .requestMatchers("/api/**").permitAll()        // Cho phÃ©p truy cáº­p cÃ¡c API cá»§a báº¡n
                        .anyRequest().permitAll()                      // Táº¡m thá»i cho phÃ©p Táº¤T Cáº¢ request (chá»‰ dÃ¹ng khi dev)
                )
                .csrf(csrf -> csrf.disable()) // Táº¯t báº£o vá»‡ CSRF Ä‘á»ƒ dá»… dÃ ng test API

                // ÄÃƒ Sá»¬A: CÃº phÃ¡p má»›i cho Spring Security 6.4+
                .headers(headers -> headers.frameOptions(HeadersConfigurer.FrameOptionsConfig::disable));

        return http.build();
    }
}

