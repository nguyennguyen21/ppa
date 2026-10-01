package makko.dev.infrastructure.persistence.model;

import makko.dev.domain.enums.Severity;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "plagiarism_matches",
        uniqueConstraints = @UniqueConstraint(name = "uq_plag_pair",
                columnNames = {"snippet_first_id", "snippet_second_id"}),
        indexes = {
                @Index(name = "idx_plag_match_second", columnList = "snippet_second_id"),
                @Index(name = "idx_plag_match_severity", columnList = "severity_level"),
                @Index(name = "idx_plag_match_reviewed", columnList = "is_reviewed"),
                @Index(name = "idx_plag_match_percentage", columnList = "similarity_percentage DESC")
        })
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PlagiarismMatch {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "plagiarism_matches_id")
    private Integer plagiarismMatchesId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "snippet_first_id", nullable = false)
    private CodeSnippet firstSnippet;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "snippet_second_id", nullable = false)
    private CodeSnippet secondSnippet;

    @Column(name = "total_tokens_first")
    private Integer totalTokensFirst;

    @Column(name = "total_tokens_second")
    private Integer totalTokensSecond;

    @Column(name = "similarity_percentage", precision = 5, scale = 2)
    private BigDecimal similarityPercentage;

    @Column(name = "similarity_first_percentage", precision = 5, scale = 2)
    private BigDecimal similarityFirstPercentage;

    @Column(name = "similarity_second_percentage", precision = 5, scale = 2)
    private BigDecimal similaritySecondPercentage;

    @Column(name = "matched_tokens")
    private Integer matchedTokens;

    @Column(name = "match_methods_used", length = 200)
    private String matchMethodsUsed;

    @Enumerated(EnumType.STRING)
    @Column(name = "severity_level", columnDefinition = "ENUM('low','medium','high','critical')")
    private Severity severityLevel;

    @Column(name = "is_reviewed")
    private Boolean isReviewed;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "reviewed_by")
    private Actor reviewedBy;

    @Column(name = "review_notes", columnDefinition = "TEXT")
    private String reviewNotes;

    @Column(name = "compared_at")
    private LocalDateTime comparedAt;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;
}