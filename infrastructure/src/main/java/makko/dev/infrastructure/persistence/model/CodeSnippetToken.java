package makko.dev.infrastructure.persistence.model;

import makko.dev.domain.enums.TokenType;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(name = "codesnippets_token", indexes = {
        @Index(name = "idx_tokens_data", columnList = "token_data"),
        @Index(name = "idx_tokens_type", columnList = "token_type"),
        @Index(name = "idx_tokens_position", columnList = "codesnippets_id, token_position"),
        @Index(name = "idx_tokens_snippet_type_data", columnList = "codesnippets_id, token_type, token_data")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CodeSnippetToken {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "token_id")
    private Integer tokenId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "codesnippets_id", nullable = false)
    private CodeSnippet codeSnippet;

    @Column(name = "token_data", nullable = false, columnDefinition = "TEXT")
    private String tokenData;

    @Column(name = "token_position", nullable = false)
    private Integer tokenPosition;

    @Enumerated(EnumType.STRING)
    @Column(name = "token_type", nullable = false,
            columnDefinition = "ENUM('identifier','keyword','operator','literal','number','string','comment','whitespace','delimiter','type','function','variable','other')")
    private TokenType tokenType;

    @Column(name = "token_length")
    private Integer tokenLength;

    @Column(name = "line_number")
    private Integer lineNumber;

    @Column(name = "column_number")
    private Integer columnNumber;

    @Column(name = "token_count")
    private Integer tokenCount;

    @Column(name = "total_token_count")
    private Integer totalTokenCount;

    @Column(name = "is_stop_word")
    private Boolean isStopWord;

    @Column(name = "token_version")
    private Integer tokenVersion;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;
}