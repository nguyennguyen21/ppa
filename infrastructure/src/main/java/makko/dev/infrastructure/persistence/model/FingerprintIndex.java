package makko.dev.infrastructure.persistence.model;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "fingerprint_index", indexes = {
        @Index(name = "idx_fingerprint_hash", columnList = "fingerprint_hash")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class FingerprintIndex {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "fingerprint_id")
    private Integer fingerprintId;

    @Column(name = "fingerprint_hash", nullable = false, length = 128)
    private String fingerprintHash;

    @Column(name = "kgram_hashes", nullable = false, columnDefinition = "JSON")
    private String kgramHashes;

    @Column(name = "snippet_ids", nullable = false, columnDefinition = "JSON")
    private String snippetIds;

    @Column(name = "positions", columnDefinition = "JSON")
    private String positions;

    @Column(name = "is_base_file")
    private Boolean isBaseFile;

    @Column(name = "fingerprint_weight", precision = 5, scale = 2)
    private BigDecimal fingerprintWeight;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;
}