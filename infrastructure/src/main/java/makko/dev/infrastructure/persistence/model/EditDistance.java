package makko.dev.infrastructure.persistence.model;

import makko.dev.domain.enums.EditMatchType;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "edit_distance",
        uniqueConstraints = @UniqueConstraint(name = "uq_edit_pair",
                columnNames = {"snippet_first_id", "snippet_second_id"}),
        indexes = {
                @Index(name = "idx_edit_second", columnList = "snippet_second_id"),
                @Index(name = "idx_edit_score", columnList = "similarity_score DESC")
        })
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class EditDistance {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "distance_id")
    private Integer distanceId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "snippet_first_id", nullable = false)
    private CodeSnippet firstSnippet;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "snippet_second_id", nullable = false)
    private CodeSnippet secondSnippet;

    @Column(name = "edit_distance", nullable = false)
    private Integer editDistanceValue;

    @Column(name = "similarity_score", precision = 5, scale = 4)
    private BigDecimal similarityScore;

    @Column(name = "min_edit_distance")
    private Integer minEditDistance;

    @Column(name = "max_possible_distance")
    private Integer maxPossibleDistance;

    @Enumerated(EnumType.STRING)
    @Column(name = "match_type",
            columnDefinition = "ENUM('exact','insertion','deletion','substitution','transposition','mixed')")
    private EditMatchType matchType;

    @Column(name = "operations_json", columnDefinition = "JSON")
    private String operationsJson;

    @Column(name = "execution_time_ms", precision = 10, scale = 2)
    private BigDecimal executionTimeMs;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;
}