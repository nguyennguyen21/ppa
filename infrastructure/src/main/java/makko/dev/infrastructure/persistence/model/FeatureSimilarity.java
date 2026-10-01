package makko.dev.infrastructure.persistence.model;

import makko.dev.domain.enums.DistanceMetric;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "feature_similarity",
        uniqueConstraints = @UniqueConstraint(name = "uq_feature_sim_full",
                columnNames = {"snippet_first_id", "snippet_second_id", "feature_group", "feature_name"}),
        indexes = {
                @Index(name = "idx_feature_sim_second", columnList = "snippet_second_id"),
                @Index(name = "idx_feature_sim_group", columnList = "feature_group"),
                @Index(name = "idx_feature_sim_score", columnList = "similarity_score DESC")
        })
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class FeatureSimilarity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "feature_sim_id")
    private Integer featureSimId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "snippet_first_id", nullable = false)
    private CodeSnippet firstSnippet;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "snippet_second_id", nullable = false)
    private CodeSnippet secondSnippet;

    @Column(name = "feature_group", nullable = false, length = 50)
    private String featureGroup;

    @Column(name = "feature_name", nullable = false, length = 200)
    private String featureName;

    @Column(name = "value_first", precision = 10, scale = 4)
    private BigDecimal valueFirst;

    @Column(name = "value_second", precision = 10, scale = 4)
    private BigDecimal valueSecond;

    @Column(name = "similarity_score", precision = 5, scale = 4)
    private BigDecimal similarityScore;

    @Enumerated(EnumType.STRING)
    @Column(name = "distance_metric",
            columnDefinition = "ENUM('euclidean','manhattan','cosine','chebyshev','minkowski')")
    private DistanceMetric distanceMetric;

    @Column(name = "weight", precision = 5, scale = 2)
    private BigDecimal weight;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;
}