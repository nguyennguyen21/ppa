package makko.dev.infrastructure.persistence.model;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "feature_similarity_cache")
@IdClass(FeatureSimilarityCache.FeatureSimilarityCacheId.class)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class FeatureSimilarityCache {

    @Id
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "snippet_first_id")
    private CodeSnippet firstSnippet;

    @Id
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "snippet_second_id")
    private CodeSnippet secondSnippet;

    @Column(name = "code_metrics_sim", precision = 5, scale = 4)
    private BigDecimal codeMetricsSim;

    @Column(name = "code_structure_sim", precision = 5, scale = 4)
    private BigDecimal codeStructureSim;

    @Column(name = "naming_consistency_sim", precision = 5, scale = 4)
    private BigDecimal namingConsistencySim;

    @Column(name = "readability_sim", precision = 5, scale = 4)
    private BigDecimal readabilitySim;

    @Column(name = "formatting_sim", precision = 5, scale = 4)
    private BigDecimal formattingSim;

    @Column(name = "complexity_sim", precision = 5, scale = 4)
    private BigDecimal complexitySim;

    @Column(name = "identifier_sim", precision = 5, scale = 4)
    private BigDecimal identifierSim;

    @Column(name = "overall_feature_sim", precision = 5, scale = 4)
    private BigDecimal overallFeatureSim;

    @Column(name = "last_updated")
    private LocalDateTime lastUpdated;

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @EqualsAndHashCode
    public static class FeatureSimilarityCacheId implements java.io.Serializable {
        private Integer firstSnippet;
        private Integer secondSnippet;
    }
}