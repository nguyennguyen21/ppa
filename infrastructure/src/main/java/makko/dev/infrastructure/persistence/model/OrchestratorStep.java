package makko.dev.infrastructure.persistence.model;

import makko.dev.domain.enums.StepStatus;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "orchestrator_steps", indexes = {
        @Index(name = "idx_orch_step_order", columnList = "orchestrator_id, step_order")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class OrchestratorStep {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "step_id")
    private Integer stepId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "orchestrator_id", nullable = false)
    private Orchestrator orchestrator;

    @Column(name = "step_name", nullable = false, length = 100)
    private String stepName;

    @Column(name = "step_order", nullable = false)
    private Integer stepOrder;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", columnDefinition = "ENUM('pending','running','completed','failed','skipped')")
    private StepStatus status;

    @Column(name = "started_at")
    private LocalDateTime startedAt;

    @Column(name = "finished_at")
    private LocalDateTime finishedAt;

    @Column(name = "duration_ms", precision = 10, scale = 2)
    private BigDecimal durationMs;

    @Column(name = "items_processed")
    private Integer itemsProcessed;

    @Column(name = "items_total")
    private Integer itemsTotal;

    @Column(name = "error_message", columnDefinition = "TEXT")
    private String errorMessage;

    @Column(name = "detail_json", columnDefinition = "JSON")
    private String detailJson;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;
}