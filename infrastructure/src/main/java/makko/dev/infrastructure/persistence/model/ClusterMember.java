package makko.dev.infrastructure.persistence.model;

import makko.dev.domain.enums.ClusterRole;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "cluster_member", indexes = {
        @Index(name = "idx_cluster_member_snippet", columnList = "snippet_id")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ClusterMember {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "cluster_member_id")
    private Integer clusterMemberId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "cluster_id", nullable = false)
    private Cluster cluster;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "snippet_id", nullable = false)
    private CodeSnippet snippet;

    @Enumerated(EnumType.STRING)
    @Column(name = "role_in_cluster",
            columnDefinition = "ENUM('original','suspect','reference','member','outlier')")
    private ClusterRole roleInCluster;

    @Column(name = "similarity_to_center", precision = 5, scale = 4)
    private BigDecimal similarityToCenter;

    @Column(name = "joined_at")
    private LocalDateTime joinedAt;
}