package makko.dev.infrastructure.persistence.model;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "code_feature_metrics", indexes = {
        @Index(name = "idx_feature_cyclomatic", columnList = "cyclomatic_complexity_feat"),
        @Index(name = "idx_feature_naming", columnList = "function_naming_consistency, variable_naming_consistency"),
        @Index(name = "idx_feature_complexity", columnList = "avg_cyclomatic_complexity"),
        @Index(name = "idx_feature_readability", columnList = "comment_ratio, function_name_length_avg"),
        @Index(name = "idx_feature_structure", columnList = "nesting_depth_max, control_structure_count")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CodeFeatureMetrics {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "feature_id")
    private Integer featureId;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "codesnippets_id", nullable = false, unique = true)
    private CodeSnippet codeSnippet;

    @Column(name = "interpolated_string_count")
    private Integer interpolatedStringCount;

    @Column(name = "statement_count")
    private Integer statementCount;

    @Column(name = "line_count")
    private Integer lineCount;

    @Column(name = "total_lines")
    private Integer totalLines;

    @Column(name = "non_whitespace_lines")
    private Integer nonWhitespaceLines;

    @Column(name = "function_count_feat")
    private Integer functionCountFeat;

    @Column(name = "variable_count_feat")
    private Integer variableCountFeat;

    @Column(name = "parameter_count")
    private Integer parameterCount;

    @Column(name = "loop_count_feat")
    private Integer loopCountFeat;

    @Column(name = "conditional_count")
    private Integer conditionalCount;

    @Column(name = "average_line_length", precision = 10, scale = 2)
    private BigDecimal averageLineLength;

    @Column(name = "blank_line_ratio", precision = 5, scale = 4)
    private BigDecimal blankLineRatio;

    @Column(name = "namespace_count")
    private Integer namespaceCount;

    @Column(name = "expression_statement_count")
    private Integer expressionStatementCount;

    @Column(name = "function_length_avg", precision = 10, scale = 2)
    private BigDecimal functionLengthAvg;

    @Column(name = "function_length_max")
    private Integer functionLengthMax;

    @Column(name = "nesting_depth_avg", precision = 10, scale = 2)
    private BigDecimal nestingDepthAvg;

    @Column(name = "nesting_depth_max")
    private Integer nestingDepthMax;

    @Column(name = "return_statement_count")
    private Integer returnStatementCount;

    @Column(name = "class_count_feat")
    private Integer classCountFeat;

    @Column(name = "control_structure_count")
    private Integer controlStructureCount;

    @Column(name = "indentation_consistency", precision = 5, scale = 4)
    private BigDecimal indentationConsistency;

    @Column(name = "function_naming_consistency", precision = 5, scale = 4)
    private BigDecimal functionNamingConsistency;

    @Column(name = "variable_naming_consistency", precision = 5, scale = 4)
    private BigDecimal variableNamingConsistency;

    @Column(name = "class_naming_consistency", precision = 5, scale = 4)
    private BigDecimal classNamingConsistency;

    @Column(name = "constant_naming_consistency", precision = 5, scale = 4)
    private BigDecimal constantNamingConsistency;

    @Column(name = "comment_ratio", precision = 5, scale = 4)
    private BigDecimal commentRatio;

    @Column(name = "comment_count_feat")
    private Integer commentCountFeat;

    @Column(name = "function_name_length_avg", precision = 10, scale = 2)
    private BigDecimal functionNameLengthAvg;

    @Column(name = "variable_name_length_avg", precision = 10, scale = 2)
    private BigDecimal variableNameLengthAvg;

    @Column(name = "whitespace_ratio", precision = 5, scale = 4)
    private BigDecimal whitespaceRatio;

    @Column(name = "cyclomatic_complexity_feat")
    private Integer cyclomaticComplexityFeat;

    @Column(name = "avg_cyclomatic_complexity", precision = 10, scale = 2)
    private BigDecimal avgCyclomaticComplexity;

    @Column(name = "unique_identifier_count")
    private Integer uniqueIdentifierCount;

    // ===== P2: lexical / stylometric features =====
    @Column(name = "identifier_entropy", precision = 8, scale = 4)
    private BigDecimal identifierEntropy;

    @Column(name = "comment_word_density", precision = 8, scale = 4)
    private BigDecimal commentWordDensity;

    @Column(name = "inline_comment_ratio", precision = 5, scale = 4)
    private BigDecimal inlineCommentRatio;

    @Column(name = "doc_comment_ratio", precision = 5, scale = 4)
    private BigDecimal docCommentRatio;

    @Column(name = "token_count")
    private Integer tokenCount;

    @Column(name = "unique_token_ratio", precision = 5, scale = 4)
    private BigDecimal uniqueTokenRatio;

    @Column(name = "average_token_length", precision = 8, scale = 2)
    private BigDecimal averageTokenLength;

    @Column(name = "line_length_std_dev", precision = 10, scale = 2)
    private BigDecimal lineLengthStdDev;

    @Column(name = "max_line_length")
    private Integer maxLineLength;

    @Column(name = "indentation_variance", precision = 10, scale = 4)
    private BigDecimal indentationVariance;

    @Column(name = "magic_number_ratio", precision = 5, scale = 4)
    private BigDecimal magicNumberRatio;

    @Column(name = "modern_cpp_feature_count")
    private Integer modernCppFeatureCount;

    @Column(name = "range_for_count")
    private Integer rangeForCount;

    @Column(name = "io_statement_count")
    private Integer ioStatementCount;

    @Column(name = "function_length_std_dev", precision = 10, scale = 2)
    private BigDecimal functionLengthStdDev;

    @Column(name = "feature_version", length = 20)
    private String featureVersion;

    @Column(name = "calculation_time_ms", precision = 10, scale = 2)
    private BigDecimal calculationTimeMs;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;
}