package makko.dev.infrastructure.persistence.model;

import jakarta.persistence.*;
import lombok.*;
import makko.dev.domain.enums.InternetSearchStatus;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * JPA entity cho bang {@code internet_search_jobs}.
 */
@Entity
@Table(name = "internet_search_jobs", indexes = {
        @Index(name = "idx_isj_snippet", columnList = "snippet_id"),
        @Index(name = "idx_isj_assignment", columnList = "assignment_id"),
        @Index(name = "idx_isj_status_created", columnList = "status, created_at")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class InternetSearchJob {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "snippet_id", nullable = false)
    private CodeSnippet snippet;

    @Column(name = "assignment_id", length = 100)
    private String assignmentId;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false,
            columnDefinition = "ENUM('PENDING','RUNNING','COMPLETED','FAILED')")
    @Builder.Default
    private InternetSearchStatus status = InternetSearchStatus.PENDING;

    @Column(name = "providers", columnDefinition = "JSON")
    private String providers;

    @Column(name = "total_queries", nullable = false)
    @Builder.Default
    private Integer totalQueries = 0;

    @Column(name = "total_results", nullable = false)
    @Builder.Default
    private Integer totalResults = 0;

    @Column(name = "started_at")
    private LocalDateTime startedAt;

    @Column(name = "completed_at")
    private LocalDateTime completedAt;

    @Column(name = "error_message", columnDefinition = "TEXT")
    private String errorMessage;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @OneToMany(mappedBy = "searchJob", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    @Builder.Default
    private List<ExternalCodeMatch> matches = new ArrayList<>();
}
