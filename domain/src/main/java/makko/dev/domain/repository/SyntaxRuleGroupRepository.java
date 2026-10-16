package makko.dev.domain.repository;

import makko.dev.domain.entity.SyntaxRuleGroup;
import makko.dev.domain.enums.Severity;
import java.util.List;
import java.util.Optional;

public interface SyntaxRuleGroupRepository {
    Optional<SyntaxRuleGroup> findById(Integer groupId);
    Optional<SyntaxRuleGroup> findByGroupRuleCode(String groupRuleCode);
    List<SyntaxRuleGroup> findAll();
    List<SyntaxRuleGroup> findBySeverity(Severity severity);
    List<SyntaxRuleGroup> findByCategory(String category);
    List<SyntaxRuleGroup> findByIsActive(Boolean isActive);
    SyntaxRuleGroup save(SyntaxRuleGroup group);
    SyntaxRuleGroup update(SyntaxRuleGroup group);
    void deleteById(Integer groupId);
    boolean existsByGroupRuleCode(String groupRuleCode);
}