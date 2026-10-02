package makko.dev.infrastructure.persistence.model.view;

import makko.dev.domain.enums.OrchestratorStatus;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.Immutable;

import java.math.BigDecimal;
import java.time.LocalDate;

@Entity
@Immutable
@Table(name = "v_processing_stats")
@IdClass(ProcessingStatsView.ProcessingStatsId.class)
@Getter
@Setter
@NoArgsConstructor
public class ProcessingStatsView {

    @Id
    @Column(name = "processing_date")
    private LocalDate processingDate;

    @Id
    @Enumerated(EnumType.STRING)
    @Column(name = "status")
    private OrchestratorStatus status;

    @Column(name = "execution_count")
    private Long executionCount;

    @Column(name = "avg_snippets")
    private BigDecimal avgSnippets;

    @Column(name = "avg_execution_time_ms", precision = 10, scale = 2)
    private BigDecimal avgExecutionTimeMs;

    @Getter @Setter @NoArgsConstructor @AllArgsConstructor @EqualsAndHashCode
    public static class ProcessingStatsId implements java.io.Serializable {
        private LocalDate processingDate;
        private OrchestratorStatus status;
    }
}