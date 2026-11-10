package makko.dev.infrastructure.persistence.model;

import jakarta.persistence.*;
import lombok.*;
import makko.dev.domain.enums.CommentStyle;
import java.time.LocalDateTime;

@Entity
@Table(name = "language_profiles")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class LanguageProfiles {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "profile_id")
    private Integer profileId;

    @Column(name = "language_code", nullable = false, unique = true, length = 20)
    private String languageCode;

    /**
     * Read-only reference to the normalized {@code language} table.
     * {@code language_name} / {@code is_active} are NOT duplicated here anymore (3NF).
     */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "language_code", referencedColumnName = "language_code",
            insertable = false, updatable = false)
    private Language language;

    @Column(name = "case_sensitive")
    private Boolean caseSensitive;

    @Column(name = "ignore_whitespace")
    private Boolean ignoreWhitespace;

    @Enumerated(EnumType.STRING)
    @Column(name = "comment_style")
    private CommentStyle commentStyle;

    @Column(name = "requires_semicolon")
    private Boolean requiresSemicolon;

    @Column(name = "indentation_matters")
    private Boolean indentationMatters;

    @Column(name = "normalization_rules", columnDefinition = "JSON")
    private String normalizationRules;

    @Column(name = "created_at")
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;
}