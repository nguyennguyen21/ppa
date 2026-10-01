package makko.dev.infrastructure.persistence.model;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "ngram_data", indexes = {
        @Index(name = "idx_ngram_value", columnList = "ngram_value"),
        @Index(name = "idx_ngram_size", columnList = "ngram_size"),
        @Index(name = "idx_ngram_snippet_hash", columnList = "codesnippets_id, ngram_hash")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class NgramData {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "ngram_id")
    private Integer ngramId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "codesnippets_id", nullable = false)
    private CodeSnippet codeSnippet;

    @Column(name = "ngram_value", nullable = false, columnDefinition = "TEXT")
    private String ngramValue;

    @Column(name = "ngram_size", nullable = false)
    private Integer ngramSize;

    @Column(name = "frequency", nullable = false)
    private Integer frequency;

    @Column(name = "word_frequency", precision = 10, scale = 4)
    private BigDecimal wordFrequency;

    @Column(name = "positions", columnDefinition = "JSON")
    private String positions;

    @Column(name = "ngram_hash", length = 128)
    private String ngramHash;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;
}