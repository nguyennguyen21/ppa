package makko.dev.infrastructure.persistence.model;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "threshold_config")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ThresholdConfig {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "config_id")
    private Integer configId;

    @Column(name = "method_name", nullable = false, unique = true,
            columnDefinition = "ENUM('TF-IDF','N-GRAM','DAMERAU','AST','FINGERPRINT','COMPOSITE','FEATURE_BASED','OVERALL')")
    private String methodName;

    @Column(name = "threshold_value", nullable = false, precision = 5, scale = 4)
    private BigDecimal thresholdValue;

    @Column(name = "min_threshold", precision = 5, scale = 4)
    private BigDecimal minThreshold;

    @Column(name = "max_threshold", precision = 5, scale = 4)
    private BigDecimal maxThreshold;

    @Column(name = "is_active")
    private Boolean isActive;

    @Column(name = "description", columnDefinition = "TEXT")
    private String description;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "created_by")
    private Actor createdBy;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;
}