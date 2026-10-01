package makko.dev.infrastructure.persistence.model;

import makko.dev.domain.enums.Severity;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "syntaxrule_group")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SyntaxRuleGroup {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "group_id")
    private Integer groupId;

    @Column(name = "group_rule_code", nullable = false, unique = true, length = 50)
    private String groupRuleCode;

    @Column(name = "group_rule_name", nullable = false, length = 200)
    private String groupRuleName;

    @Column(name = "description", columnDefinition = "TEXT")
    private String description;

    @Column(name = "rule_description", columnDefinition = "TEXT")
    private String ruleDescription;

    @Column(name = "category", length = 100)
    private String category;

    @Enumerated(EnumType.STRING)
    @Column(name = "severity", columnDefinition = "ENUM('low','medium','high','critical')")
    private Severity severity;

    @Column(name = "is_active")
    private Boolean isActive;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @OneToMany(mappedBy = "group", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    @Builder.Default
    private List<SyntaxRule> rules = new ArrayList<>();
}