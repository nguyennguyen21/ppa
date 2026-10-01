package makko.dev.infrastructure.persistence.model;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "plagiarism_reports", indexes = {
        @Index(name = "idx_plag_report_assignment", columnList = "assignment_id")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PlagiarismReport {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "plagiarism_reports_id")
    private Integer plagiarismReportsId;

    @Column(name = "report_name", length = 200)
    private String reportName;

    @Column(name = "assignment_id", length = 100)
    private String assignmentId;

    @Column(name = "total_codesnippets_submissions", nullable = false)
    private Integer totalCodesnippetsSubmissions;

    @Column(name = "total_codesnippets_comparisons", nullable = false)
    private Long totalCodesnippetsComparisons;

    @Column(name = "total_unique_comparisons", nullable = false)
    private Long totalUniqueComparisons;

    @Column(name = "plagiarism", precision = 5, scale = 2)
    private BigDecimal plagiarism;

    @Column(name = "avg_plagiarism", precision = 5, scale = 2)
    private BigDecimal avgPlagiarism;

    @Column(name = "innocent", precision = 5, scale = 2)
    private BigDecimal innocent;

    @Column(name = "suspicious_count")
    private Integer suspiciousCount;

    @Column(name = "confirmed_count")
    private Integer confirmedCount;

    @Column(name = "execution_time_ms", precision = 10, scale = 2)
    private BigDecimal executionTimeMs;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "generated_by")
    private Actor generatedBy;

    @Column(name = "report_json", columnDefinition = "JSON")
    private String reportJson;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @OneToMany(mappedBy = "report", fetch = FetchType.LAZY)
    @Builder.Default
    private List<PlagiarismCase> cases = new ArrayList<>();

    @OneToMany(mappedBy = "report", fetch = FetchType.LAZY)
    @Builder.Default
    private List<Cluster> clusters = new ArrayList<>();
}