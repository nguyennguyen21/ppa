package makko.dev.infrastructure.persistence.model;

import makko.dev.domain.enums.ActorType;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "actor")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Actor {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "actor_id")
    private Integer actorId;

    @Column(name = "actor_code", nullable = false, unique = true, length = 50)
    private String actorCode;

    @Enumerated(EnumType.STRING)
    @Column(name = "actor_type", nullable = false, columnDefinition = "ENUM('human','ai')")
    private ActorType actorType;

    @Column(name = "description", columnDefinition = "TEXT")
    private String description;

    @Column(name = "is_active")
    private Boolean isActive;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "code_id")
    private CodeSnippet codeSnippet;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    // --- Inverse side: all snippets authored by this actor ---
    @OneToMany(mappedBy = "actor", fetch = FetchType.LAZY)
    @Builder.Default
    private List<CodeSnippet> authoredSnippets = new ArrayList<>();

    @OneToMany(mappedBy = "confirmedBy", fetch = FetchType.LAZY)
    @Builder.Default
    private List<MatchedSegment> confirmedSegments = new ArrayList<>();

    @OneToMany(mappedBy = "reviewedBy", fetch = FetchType.LAZY)
    @Builder.Default
    private List<PlagiarismMatch> reviewedPlagiarismMatches = new ArrayList<>();

    @OneToMany(mappedBy = "generatedBy", fetch = FetchType.LAZY)
    @Builder.Default
    private List<PlagiarismReport> generatedReports = new ArrayList<>();

    @OneToMany(mappedBy = "assignedTo", fetch = FetchType.LAZY)
    @Builder.Default
    private List<PlagiarismCase> assignedCases = new ArrayList<>();

    @OneToMany(mappedBy = "createdBy", fetch = FetchType.LAZY)
    @Builder.Default
    private List<ThresholdConfig> createdThresholds = new ArrayList<>();

    @OneToMany(mappedBy = "triggeredBy", fetch = FetchType.LAZY)
    @Builder.Default
    private List<Orchestrator> triggeredOrchestrators = new ArrayList<>();

    @OneToMany(mappedBy = "updatedBy", fetch = FetchType.LAZY)
    @Builder.Default
    private List<SystemConfig> updatedConfigs = new ArrayList<>();

    @OneToMany(mappedBy = "performedBy", fetch = FetchType.LAZY)
    @Builder.Default
    private List<AuditLog> auditLogs = new ArrayList<>();
}