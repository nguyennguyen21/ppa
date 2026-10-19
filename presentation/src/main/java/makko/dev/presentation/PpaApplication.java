package makko.dev.presentation;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@ComponentScan(basePackages = "makko.dev")
@EnableJpaRepositories(basePackages = "makko.dev.infrastructure.persistence.repository")
@EntityScan(basePackages = "makko.dev.infrastructure.persistence.model")
@EnableScheduling
@EnableAsync
public class PpaApplication {

    public static void main(String[] args) {
        SpringApplication.run(PpaApplication.class, args);
    }

}

