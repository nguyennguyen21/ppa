package makko.dev.infrastructure.persistence.model;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * JPA entity cho bang {@code external_code_sources}.
 */
@Entity
@Table(name = "external_code_sources",
        uniqueConstraints = @UniqueConstraint(name = "uq_ecs_provider_external",
                columnNames = {"provider", "external_id"}),
        indexes = {
                @Index(name = "idx_ecs_provider", columnList = "provider"),
                @Index(name = "idx_ecs_content_hash", columnList = "content_hash"),
                @Index(name = "idx_ecs_language", columnList = "language")
        })
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ExternalCodeSource {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @Column(name = "provider", length = 50, nullable = false)
    private String provider;

    @Column(name = "external_id", length = 255)
    private String externalId;

    @Column(name = "repository_name", length = 500)
    private String repositoryName;

    @Column(name = "file_path", length = 1000)
    private String filePath;

    @Column(name = "source_url", columnDefinition = "TEXT")
    private String sourceUrl;

    @Column(name = "language", length = 50)
    private String language;

    @Column(name = "content_hash", length = 64)
    private String contentHash;

    @Column(name = "source_excerpt", columnDefinition = "MEDIUMTEXT")
    private String sourceExcerpt;

    @Column(name = "fetched_at")
    private LocalDateTime fetchedAt;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @OneToMany(mappedBy = "source", fetch = FetchType.LAZY)
    @Builder.Default
    private List<ExternalCodeMatch> matches = new ArrayList<>();
}
