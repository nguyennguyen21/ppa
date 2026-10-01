package makko.dev.infrastructure.persistence.model;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "system_statistics",
        uniqueConstraints = @UniqueConstraint(name = "uq_stat",
                columnNames = {"stat_date", "stat_key"}),
        indexes = {
                @Index(name = "idx_stats_date", columnList = "stat_date DESC")
        })
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SystemStatistic {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "stat_id")
    private Integer statId;

    @Column(name = "stat_date", nullable = false)
    private LocalDate statDate;

    @Column(name = "stat_key", nullable = false, length = 100)
    private String statKey;

    @Column(name = "stat_value")
    private Long statValue;

    @Column(name = "stat_detail", columnDefinition = "JSON")
    private String statDetail;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;
}