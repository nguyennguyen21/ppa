package makko.dev.infrastructure.persistence.model;

import makko.dev.domain.enums.AlgorithmUsed;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "stsc_ilcs_results",
        uniqueConstraints = @UniqueConstraint(name = "uq_stsc_pair_algo",
                columnNames = {"snippet_first_id", "snippet_second_id", "algorithm_used"}),
        indexes = {
                @Index(name = "idx_stsc_second", columnList = "snippet_second_id")
        })
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class StscIlcsResult {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "stsc_ilcs_id")
    private Integer stscIlcsId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "snippet_first_id", nullable = false)
    private CodeSnippet firstSnippet;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "snippet_second_id", nullable = false)
    private CodeSnippet secondSnippet;

    @Enumerated(EnumType.STRING)
    @Column(name = "algorithm_used", nullable = false, columnDefinition = "ENUM('STSC','ILCS')")
    private AlgorithmUsed algorithmUsed;

    @Column(name = "longest_common_substring", columnDefinition = "TEXT")
    private String longestCommonSubstring;

    @Column(name = "lcs_length")
    private Integer lcsLength;

    @Column(name = "similarity_score", precision = 5, scale = 4)
    private BigDecimal similarityScore;

    @Column(name = "execution_time_ms", precision = 10, scale = 2)
    private BigDecimal executionTimeMs;

    @Column(name = "iteration_count")
    private Integer iterationCount;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;
}