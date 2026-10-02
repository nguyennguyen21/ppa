package makko.dev.infrastructure.persistence.model.view;

import makko.dev.domain.enums.ActorType;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.Immutable;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Immutable
@Table(name = "v_feature_metrics_full")
@Getter
@Setter
@NoArgsConstructor
public class FeatureMetricsFullView {

    @Id
    @Column(name = "feature_id")
    private Integer featureId;

    @Column(name = "code_id")
    private Integer codeId;

    @Column(name = "language", length = 50)
    private String language;

    @Column(name = "student_name", length = 200)
    private String studentName;

    @Enumerated(EnumType.STRING)
    @Column(name = "author_type")
    private ActorType authorType;

    @Column(name = "codesnippets_id")
    private Integer codesnippetsId;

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

    @Column(name = "feature_version", length = 20)
    private String featureVersion;

    @Column(name = "calculation_time_ms", precision = 10, scale = 2)
    private BigDecimal calculationTimeMs;

    @Column(name = "created_at")
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;
}