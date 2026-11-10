package makko.dev.infrastructure.persistence.model;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

/**
 * JPA mapping for the normalized {@code language} reference table.
 *
 * <p>This table is the single source of truth for language metadata
 * (name + family + active flag). Denormalized copies such as
 * {@code code_snippets.language_family} and {@code language_profiles.language_name}
 * were removed in schema v5.0 in order to reach 3NF.</p>
 */
@Entity
@Table(name = "language")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Language {

    @Id
    @Column(name = "language_code", nullable = false, length = 20)
    private String languageCode;

    @Column(name = "language_name", nullable = false, length = 50)
    private String languageName;

    @Column(name = "language_family", length = 50)
    private String languageFamily;

    @Column(name = "is_active")
    private Boolean isActive;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;
}
