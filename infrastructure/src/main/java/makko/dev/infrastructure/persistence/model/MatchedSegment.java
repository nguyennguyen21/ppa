package makko.dev.infrastructure.persistence.model;

import makko.dev.domain.enums.MatchType;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "matched_segments", indexes = {
        @Index(name = "idx_matched_pair", columnList = "snippet_first_id, snippet_second_id"),
        @Index(name = "idx_matched_second", columnList = "snippet_second_id"),
        @Index(name = "idx_matched_type", columnList = "match_type"),
        @Index(name = "idx_matched_score", columnList = "similarity_score DESC")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class MatchedSegment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "segment_id")
    private Integer segmentId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "snippet_first_id", nullable = false)
    private CodeSnippet firstSnippet;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "snippet_second_id", nullable = false)
    private CodeSnippet secondSnippet;

    @Column(name = "start_line_first")
    private Integer startLineFirst;

    @Column(name = "end_line_first")
    private Integer endLineFirst;

    @Column(name = "start_line_second")
    private Integer startLineSecond;

    @Column(name = "end_line_second")
    private Integer endLineSecond;

    @Column(name = "start_column_first")
    private Integer startColumnFirst;

    @Column(name = "end_column_first")
    private Integer endColumnFirst;

    @Column(name = "start_column_second")
    private Integer startColumnSecond;

    @Column(name = "end_column_second")
    private Integer endColumnSecond;

    @Column(name = "matched_length")
    private Integer matchedLength;

    @Enumerated(EnumType.STRING)
    @Column(name = "match_type", columnDefinition = "ENUM('STSC','ILCS','exact','partial','fingerprint')")
    private MatchType matchType;

    @Column(name = "similarity_score", precision = 5, scale = 4)
    private BigDecimal similarityScore;

    @Column(name = "segment_order")
    private Integer segmentOrder;

    @Column(name = "segment_order_secondary")
    private Integer segmentOrderSecondary;

    @Column(name = "is_confirmed")
    private Boolean isConfirmed;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "confirmed_by")
    private Actor confirmedBy;

    @Column(name = "notes", columnDefinition = "TEXT")
    private String notes;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;
}