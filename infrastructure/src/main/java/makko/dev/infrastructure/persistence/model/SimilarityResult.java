package makko.dev.infrastructure.persistence.model;

import makko.dev.infrastructure.persistence.converter.MethodTypeConverter;
import makko.dev.domain.enums.MethodType;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "similarity_results",
        uniqueConstraints = @UniqueConstraint(name = "uq_sim_pair_method",
                columnNames = {"snippet_first_id", "snippet_second_id", "method_type"}),
        indexes = {
                @Index(name = "idx_sim_second", columnList = "snippet_second_id"),
                @Index(name = "idx_sim_score", columnList = "sim_score DESC"),
                @Index(name = "idx_sim_threshold", columnList = "threshold_passed")
        })
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SimilarityResult {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "result_id")
    private Integer resultId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "snippet_first_id", nullable = false)
    private CodeSnippet firstSnippet;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "snippet_second_id", nullable = false)
    private CodeSnippet secondSnippet;

    @Convert(converter = MethodTypeConverter.class)
    @Column(name = "method_type", nullable = false,
            columnDefinition = "ENUM('TF-IDF','N-GRAM','DAMERAU','AST','FINGERPRINT','COMPOSITE','FEATURE_BASED')")
    private MethodType methodType;

    @Column(name = "sim_score", nullable = false, precision = 5, scale = 4)
    private BigDecimal simScore;

    @Column(name = "threshold_passed")
    private Boolean thresholdPassed;

    @Column(name = "threshold_value", precision = 5, scale = 4)
    private BigDecimal thresholdValue;

    @Column(name = "weight_config", columnDefinition = "JSON")
    private String weightConfig;

    @Column(name = "execution_time_ms", precision = 10, scale = 2)
    private BigDecimal executionTimeMs;

    @Column(name = "detail_json", columnDefinition = "JSON")
    private String detailJson;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;
}