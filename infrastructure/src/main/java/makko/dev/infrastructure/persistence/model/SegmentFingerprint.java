package makko.dev.infrastructure.persistence.model;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(name = "segment_fingerprint", indexes = {
        @Index(name = "idx_seg_fp_hash", columnList = "fingerprint")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SegmentFingerprint {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "matched_segment_id")
    private Integer matchedSegmentId;

    @Column(name = "fingerprint", nullable = false, length = 128)
    private String fingerprint;

    @Column(name = "fingerprint_position", nullable = false)
    private Integer fingerprintPosition;

    @Column(name = "segment_hash", length = 128)
    private String segmentHash;

    @Column(name = "segment_length")
    private Integer segmentLength;

    @Column(name = "is_verified")
    private Boolean isVerified;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;
}