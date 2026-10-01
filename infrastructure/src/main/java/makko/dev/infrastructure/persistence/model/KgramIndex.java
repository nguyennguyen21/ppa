package makko.dev.infrastructure.persistence.model;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(name = "kgram_index", indexes = {
        @Index(name = "idx_kgram_hash", columnList = "kgram_hash"),
        @Index(name = "idx_kgram_size", columnList = "kgram_size"),
        @Index(name = "idx_kgram_hash_size", columnList = "kgram_hash, kgram_size, codesnippets_id")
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

    @Column(name = "kgram_value", columnDefinition = "TEXT")
    private String kgramValue;

    @Column(name = "kgram_size", nullable = false)
    private Integer kgramSize;

    @Column(name = "positions", nullable = false, columnDefinition = "JSON")
    private String positions;

    @Column(name = "token_sequence", columnDefinition = "TEXT")
    private String tokenSequence;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;
}