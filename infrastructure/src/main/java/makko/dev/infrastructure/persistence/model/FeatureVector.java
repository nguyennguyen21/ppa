package makko.dev.infrastructure.persistence.model;

import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "feature_vectors",
        uniqueConstraints = @UniqueConstraint(name = "uq_vector",
                columnNames = {"codesnippets_id", "dimension"}),
        indexes = {
                @Index(name = "idx_vector_snippet", columnList = "codesnippets_id"),
                @Index(name = "idx_vector_snippet_dim", columnList = "codesnippets_id, dimension")
        })
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class FeatureVector {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "vector_id")
    private Integer vectorId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "codesnippets_id", nullable = false)
    private CodeSnippet codeSnippet;

    @Column(name = "dimension", nullable = false)
    private Integer dimension;

    @Column(name = "value", nullable = false)
    private Float value;
}