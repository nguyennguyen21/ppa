package makko.dev.infrastructure.persistence.model;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "ast_agiarism", indexes = {
        @Index(name = "idx_ast_hash", columnList = "ast_hash")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AstAnalysis {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "ast_id")
    private Integer astId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "codesnippets_id", nullable = false)
    private CodeSnippet codeSnippet;

    @Column(name = "ast_node_count", nullable = false)
    private Integer astNodeCount;

    @Column(name = "ast_depth")
    private Integer astDepth;

    @Column(name = "ast_leaf_count")
    private Integer astLeafCount;

    @Column(name = "ast_branch_count")
    private Integer astBranchCount;

    @Column(name = "ast_json", columnDefinition = "JSON")
    private String astJson;

    @Column(name = "ast_hash", length = 128)
    private String astHash;

    @Column(name = "parser_used", length = 50)
    private String parserUsed;

    @Column(name = "parser_version", length = 20)
    private String parserVersion;

    @Column(name = "parsing_time_ms", precision = 10, scale = 2)
    private BigDecimal parsingTimeMs;

    @Column(name = "is_valid")
    private Boolean isValid;

    @Column(name = "parse_errors", columnDefinition = "TEXT")
    private String parseErrors;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @OneToMany(mappedBy = "astAnalysis", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    @Builder.Default
    private List<AstNode> nodes = new ArrayList<>();
}