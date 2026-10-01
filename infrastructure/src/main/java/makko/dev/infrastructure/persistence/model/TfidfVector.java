package makko.dev.infrastructure.persistence.model;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "tfidf_vectors", indexes = {
        @Index(name = "idx_tfidf_term", columnList = "term"),
        @Index(name = "idx_tfidf_score", columnList = "tfidf_score DESC"),
        @Index(name = "idx_tfidf_snippet_score", columnList = "codesnippets_id, tfidf_score DESC")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TfidfVector {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "tfidf_id")
    private Integer tfidfId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "codesnippets_id", nullable = false)
    private CodeSnippet codeSnippet;

    @Column(name = "term", nullable = false, columnDefinition = "TEXT")
    private String term;

    @Column(name = "tf", nullable = false, precision = 10, scale = 4)
    private BigDecimal tf;

    @Column(name = "idf", nullable = false, precision = 10, scale = 4)
    private BigDecimal idf;

    @Column(name = "tfidf_score", nullable = false, precision = 10, scale = 4)
    private BigDecimal tfidfScore;

    @Column(name = "document_frequency", nullable = false)
    private Integer documentFrequency;

    @Column(name = "total_documents", nullable = false)
    private Integer totalDocuments;

    @Column(name = "term_type", length = 50)
    private String termType;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;
}