package makko.dev.infrastructure.persistence.model;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "ast_nodes", indexes = {
        @Index(name = "idx_ast_nodes_type", columnList = "node_type"),
        @Index(name = "idx_ast_nodes_ast_type", columnList = "ast_id, node_type"),
        @Index(name = "idx_ast_nodes_line", columnList = "line_number")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AstNode {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "node_id")
    private Integer nodeId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "ast_id", nullable = false)
    private AstAnalysis astAnalysis;

    @Column(name = "node_type", nullable = false, length = 100)
    private String nodeType;

    @Column(name = "node_value", columnDefinition = "TEXT")
    private String nodeValue;

    // [FIX 1] BỎ cascade = CascadeType.ALL ở phía Cha
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "parent_node_id")
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private AstNode parentNode;

    // [FIX 2] GIỮ cascade = CascadeType.ALL ở phía Con và thêm orphanRemoval
    @OneToMany(mappedBy = "parentNode", fetch = FetchType.LAZY, cascade = CascadeType.ALL, orphanRemoval = true)
    @Builder.Default
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private List<AstNode> children = new ArrayList<>();

    @Column(name = "depth_level")
    private Integer depthLevel;

    @Column(name = "position_start")
    private Integer positionStart;

    @Column(name = "position_end")
    private Integer positionEnd;

    // [FIX] Trước đây domain entity set lineNumber nhưng JPA model không map
    // => cột line_number luôn NULL khi lưu. DB đã có sẵn cột + index
    // idx_ast_nodes_line, giờ map lại cho khớp 100% domain entity.
    @Column(name = "line_number")
    private Integer lineNumber;

    @Column(name = "children_count")
    private Integer childrenCount;

    @Column(name = "node_hash", length = 64)
    private String nodeHash;

    @Column(name = "details", columnDefinition = "JSON")
    private String details;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;
}