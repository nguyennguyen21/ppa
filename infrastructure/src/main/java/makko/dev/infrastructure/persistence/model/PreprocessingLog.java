package makko.dev.infrastructure.persistence.model;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "preprocessing_log")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PreprocessingLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "log_id")
    private Integer logId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "codesnippets_id", nullable = false)
    private CodeSnippet codeSnippet;

    @Column(name = "original_lines")
    private Integer originalLines;

    @Column(name = "processed_lines")
    private Integer processedLines;

    @Column(name = "original_chars")
    private Integer originalChars;

    @Column(name = "processed_chars")
    private Integer processedChars;

    @Column(name = "token_count")
    private Integer tokenCount;

    @Column(name = "unique_token_count")
    private Integer uniqueTokenCount;

    @Column(name = "comment_lines_removed")
    private Integer commentLinesRemoved;

    @Column(name = "whitespace_normalized")
    private Boolean whitespaceNormalized;

    @Column(name = "identifiers_normalized")
    private Boolean identifiersNormalized;

    @Column(name = "program_style", columnDefinition = "JSON")
    private String programStyle;

    @Column(name = "processing_time_ms", precision = 10, scale = 2)
    private BigDecimal processingTimeMs;

    @Column(name = "preprocessing_version", length = 20)
    private String preprocessingVersion;

    @Column(name = "notes", columnDefinition = "TEXT")
    private String notes;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;
}