package makko.dev.infrastructure.persistence.model;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "code_advanced_metrics")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CodeAdvancedMetrics {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "metric_id")
    private Integer metricId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "codesnippets_id", nullable = false)
    private CodeSnippet codeSnippet;

    @Column(name = "lines_of_code")
    private Integer linesOfCode;

    @Column(name = "lines_of_comment")
    private Integer linesOfComment;

    @Column(name = "lines_of_blank")
    private Integer linesOfBlank;

    @Column(name = "cyclomatic_complexity")
    private Integer cyclomaticComplexity;

    @Column(name = "halstead_volume", precision = 10, scale = 2)
    private BigDecimal halsteadVolume;

    @Column(name = "halstead_difficulty", precision = 10, scale = 2)
    private BigDecimal halsteadDifficulty;

    @Column(name = "halstead_effort", precision = 10, scale = 2)
    private BigDecimal halsteadEffort;

    @Column(name = "maintainability_index", precision = 10, scale = 2)
    private BigDecimal maintainabilityIndex;

    @Column(name = "cognitive_complexity")
    private Integer cognitiveComplexity;

    @Column(name = "code_smell_count")
    private Integer codeSmellCount;

    @Column(name = "duplication_ratio", precision = 5, scale = 4)
    private BigDecimal duplicationRatio;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;
}