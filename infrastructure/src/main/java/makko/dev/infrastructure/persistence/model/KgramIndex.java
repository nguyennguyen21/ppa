package makko.dev.infrastructure.persistence.model;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(name = "kgram_index", indexes = {
        @Index(name = "idx_kgram_hash", columnList = "kgram_hash"),
        @Index(name = "idx_kgram_hash_snippet", columnList = "kgram_hash, codesnippets_id")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class KgramIndex {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "kgram_id")
    private Integer kgramId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "codesnippets_id", nullable = false)
    private CodeSnippet codeSnippet;

    @Column(name = "kgram_hash", nullable = false, length = 128)
    private String kgramHash;

    /**
     * Read-only association to the normalized kgram dictionary.
     * {@code kgram_value} / {@code kgram_size} are no longer stored in kgram_index (3NF).
     */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "kgram_hash", referencedColumnName = "kgram_hash",
            insertable = false, updatable = false)
    private Kgram kgram;

    @Column(name = "positions", nullable = false, columnDefinition = "JSON")
    private String positions;

    @Column(name = "token_sequence", columnDefinition = "TEXT")
    private String tokenSequence;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;
}
