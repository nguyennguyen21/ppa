package makko.dev.infrastructure.persistence.model.view;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.Immutable;

import java.math.BigDecimal;

@Entity
@Immutable
@Table(name = "v_feature_similarity_summary")
@IdClass(FeatureSimilaritySummaryView.FeatureSimSummaryId.class)
@Getter
@Setter
@NoArgsConstructor
public class FeatureSimilaritySummaryView {

    @Id
    @Column(name = "snippet_first_id")
    private Integer snippetFirstId;

    @Id
    @Column(name = "snippet_second_id")
    private Integer snippetSecondId;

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

    @Getter @Setter @NoArgsConstructor @AllArgsConstructor @EqualsAndHashCode
    public static class FeatureSimSummaryId implements java.io.Serializable {
        private Integer snippetFirstId;
        private Integer snippetSecondId;
    }
}