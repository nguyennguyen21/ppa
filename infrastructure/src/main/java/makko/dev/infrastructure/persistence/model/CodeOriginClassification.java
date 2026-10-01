package makko.dev.infrastructure.persistence.model;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "code_origin_classification")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CodeOriginClassification {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "classification_id")
    private Integer classificationId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "codesnippets_id", nullable = false)
    private CodeSnippet codeSnippet;

    @Column(name = "accuracy", precision = 5, scale = 4)
    private BigDecimal accuracy;

    @Column(name = "precision_macro", precision = 5, scale = 4)
    private BigDecimal precisionMacro;

    @Column(name = "precision_micro", precision = 5, scale = 4)
    private BigDecimal precisionMicro;

    @Column(name = "recall", precision = 5, scale = 4)
    private BigDecimal recall;

    @Column(name = "f1_score", precision = 5, scale = 4)
    private BigDecimal f1Score;

    @Column(name = "inference_time_ms", precision = 10, scale = 2)
    private BigDecimal inferenceTimeMs;

    @Column(name = "model_used", length = 100)
    private String modelUsed;

    @Column(name = "model_version", length = 20)
    private String modelVersion;

    @Column(name = "predicted_origin", length = 100)
    private String predictedOrigin;

    @Column(name = "confidence_score", precision = 5, scale = 4)
    private BigDecimal confidenceScore;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;
}