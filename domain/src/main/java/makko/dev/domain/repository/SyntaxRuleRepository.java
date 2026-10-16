package makko.dev.domain.repository;

import makko.dev.domain.entity.SyntaxRule;
import java.util.List;
import java.util.Optional;

public interface SyntaxRuleRepository {
    Optional<SyntaxRule> findById(Integer ruleId);
    Optional<SyntaxRule> findByRuleCode(String ruleCode);
    List<SyntaxRule> findAll();
    List<SyntaxRule> findByGroupId(Integer groupId);
    List<SyntaxRule> findByIsAutoFixable(Boolean isAutoFixable);
    SyntaxRule save(SyntaxRule rule);
    SyntaxRule update(SyntaxRule rule);
    void deleteById(Integer ruleId);
    void deleteByGroupId(Integer groupId);
    boolean existsByRuleCode(String ruleCode);
}