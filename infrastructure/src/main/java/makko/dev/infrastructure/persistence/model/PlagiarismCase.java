package makko.dev.infrastructure.persistence.model;

import makko.dev.domain.enums.CaseStatus;
import makko.dev.domain.enums.CaseType;
import makko.dev.domain.enums.Severity;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(name = "plagiarism_cases", indexes = {
        @Index(name = "idx_plag_case_status", columnList = "status"),
        @Index(name = "idx_plag_case_type", columnList = "case_type")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PlagiarismCase {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "case_id")
    private Integer caseId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "report_id")
    private PlagiarismReport report;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "match_id")
    private PlagiarismMatch plagiarismMatch;

    @Enumerated(EnumType.STRING)
    @Column(name = "case_type", nullable = false,
            columnDefinition = "ENUM('copy_paste','modified','translated','restructured','ai_generated','collusion')")
    private CaseType caseType;

    @Column(name = "evidence_json", columnDefinition = "JSON")
    private String evidenceJson;

    @Enumerated(EnumType.STRING)
    @Column(name = "severity", columnDefinition = "ENUM('low','medium','high','critical')")
    private Severity severity;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", columnDefinition = "ENUM('open','investigating','confirmed','dismissed','appealed')")
    private CaseStatus status;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "assigned_to")
    private Actor assignedTo;

    @Column(name = "notes", columnDefinition = "TEXT")
    private String notes;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;
}