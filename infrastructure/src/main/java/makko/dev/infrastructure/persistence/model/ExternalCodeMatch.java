package makko.dev.infrastructure.persistence.model;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * JPA entity cho bang {@code external_code_matches}.
 */
@Entity
@Table(name = "external_code_matches", indexes = {
        @Index(name = "idx_ecm_search_job", columnList = "search_job_id"),
        @Index(name = "idx_ecm_source", columnList = "source_id"),
        @Index(name = "idx_ecm_score", columnList = "similarity_score DESC")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ExternalCodeMatch {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "search_job_id", nullable = false)
    private InternetSearchJob searchJob;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "source_id", nullable = false)
    private ExternalCodeSource source;

    @Column(name = "local_start_line")
    private Integer localStartLine;

    @Column(name = "local_end_line")
    private Integer localEndLine;

    @Column(name = "source_start_line")
    private Integer sourceStartLine;

    @Column(name = "source_end_line")
    private Integer sourceEndLine;

    /** Ty le tuong dong theo phan tram (0..100). */
    @Column(name = "similarity_score", nullable = false, precision = 5, scale = 2)
    private BigDecimal similarityScore;

    @Column(name = "matching_algorithm", length = 50)
    private String matchingAlgorithm;

    @Column(name = "matched_excerpt", columnDefinition = "MEDIUMTEXT")
    private String matchedExcerpt;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;
}
