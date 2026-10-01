package makko.dev.infrastructure.persistence.model;

import makko.dev.domain.enums.OrchestratorStatus;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "orchestrator", indexes = {
        @Index(name = "idx_orchestrator_status", columnList = "status")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Orchestrator {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "orchestrator_id")
    private Integer orchestratorId;

    @Column(name = "execution_id", nullable = false, unique = true, length = 100)
    private String executionId;

    @Column(name = "execution_time", precision = 10, scale = 2)
    private BigDecimal executionTime;

    @Enumerated(EnumType.STRING)
    @Column(name = "status",
            columnDefinition = "ENUM('pending','running','completed','failed','cancelled','paused')")
    private OrchestratorStatus status;

    @Column(name = "total_snippets")
    private Integer totalSnippets;

    @Column(name = "total_comparisons")
    private Long totalComparisons;

    @Column(name = "completed_comparisons")
    private Long completedComparisons;

    @Column(name = "progress_percentage", precision = 5, scale = 2)
    private BigDecimal progressPercentage;

    @Column(name = "started_at")
    private LocalDateTime startedAt;

    @Column(name = "finished_at")
    private LocalDateTime finishedAt;

    @Column(name = "config_json", columnDefinition = "JSON")
    private String configJson;

    @Column(name = "error_log", columnDefinition = "TEXT")
    private String errorLog;

    @Column(name = "warning_log", columnDefinition = "TEXT")
    private String warningLog;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "triggered_by")
    private Actor triggeredBy;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @OneToMany(mappedBy = "orchestrator", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    @Builder.Default
    private List<OrchestratorStep> steps = new ArrayList<>();
}