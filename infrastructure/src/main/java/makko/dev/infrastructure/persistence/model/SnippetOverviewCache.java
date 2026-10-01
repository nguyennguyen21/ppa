package makko.dev.infrastructure.persistence.model;

import makko.dev.domain.enums.ActorType;
import makko.dev.domain.enums.SnippetStatus;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "snippet_overview_cache", indexes = {
        @Index(name = "idx_cache_overview_status", columnList = "status"),
        @Index(name = "idx_cache_overview_actor", columnList = "author_type")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SnippetOverviewCache {

    @Id
    @Column(name = "code_id")
    private Integer codeId;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "code_id", insertable = false, updatable = false)
    private CodeSnippet codeSnippet;

    @Column(name = "language", length = 50)
    private String language;

    @Column(name = "detected_language", length = 50)
    private String detectedLanguage;

    @Column(name = "language_confidence", precision = 5, scale = 4)
    private BigDecimal languageConfidence;

    @Column(name = "student_name", length = 200)
    private String studentName;

    @Column(name = "algorithm_name", length = 200)
    private String algorithmName;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", columnDefinition = "ENUM('pending','processed','failed','skipped')")
    private SnippetStatus status;

    @Column(name = "inserted_at")
    private LocalDateTime insertedAt;

    @Column(name = "actor_code", length = 50)
    private String actorCode;

    @Enumerated(EnumType.STRING)
    @Column(name = "author_type", columnDefinition = "ENUM('human','ai')")
    private ActorType authorType;

    @Column(name = "token_count")
    private Integer tokenCount;

    @Column(name = "function_count_feat")
    private Integer functionCountFeat;

    @Column(name = "loop_count_feat")
    private Integer loopCountFeat;

    @Column(name = "conditional_count")
    private Integer conditionalCount;

    @Column(name = "cyclomatic_complexity_feat")
    private Integer cyclomaticComplexityFeat;

    @Column(name = "unique_identifier_count")
    private Integer uniqueIdentifierCount;

    @Column(name = "last_updated")
    private LocalDateTime lastUpdated;
}