package makko.dev.infrastructure.persistence.model;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

/**
 * JPA mapping for the normalized {@code kgram} dictionary table.
 *
 * <p>One row per distinct k-gram (identified by its rolling-hash).
 * {@code kgram_index} rows reference this dictionary through
 * {@code fk_kgram_index_hash} instead of duplicating the text/size.
 * This removes the transitive dependency that existed before v5.0
 * ({@code kgram_index.kgram_value}, {@code kgram_index.kgram_size}).</p>
 */
@Entity
@Table(name = "kgram", indexes = {
        @Index(name = "idx_kgram_size_lookup", columnList = "kgram_size")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Kgram {

    @Id
    @Column(name = "kgram_hash", nullable = false, length = 128)
    private String kgramHash;

    @Column(name = "kgram_value", columnDefinition = "TEXT")
    private String kgramValue;

    @Column(name = "kgram_size", nullable = false)
    private Integer kgramSize;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;
}
