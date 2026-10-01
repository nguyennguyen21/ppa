package makko.dev.infrastructure.persistence.model;

import makko.dev.domain.enums.ClusterAlgorithm;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "`cluster`", indexes = {
        @Index(name = "idx_cluster_report", columnList = "report_id"),
        @Index(name = "idx_cluster_suspicious", columnList = "is_suspicious")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Cluster {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "cluster_id")
    private Integer clusterId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "report_id")
    private PlagiarismReport report;

    @Column(name = "cluster_name", length = 200)
    private String clusterName;

    @Enumerated(EnumType.STRING)
    @Column(name = "cluster_algorithm",
            columnDefinition = "ENUM('hierarchical','dbscan','kmeans','agglomerative')")
    private ClusterAlgorithm clusterAlgorithm;

    @Column(name = "average_similarity", precision = 5, scale = 4)
    private BigDecimal averageSimilarity;

    @Column(name = "member_count")
    private Integer memberCount;

    @Column(name = "density", precision = 5, scale = 4)
    private BigDecimal density;

    @Column(name = "is_suspicious")
    private Boolean isSuspicious;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @OneToMany(mappedBy = "cluster", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    @Builder.Default
    private List<ClusterMember> members = new ArrayList<>();
}