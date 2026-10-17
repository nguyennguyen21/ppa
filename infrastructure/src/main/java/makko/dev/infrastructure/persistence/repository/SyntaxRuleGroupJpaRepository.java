package makko.dev.infrastructure.persistence.repository;

import makko.dev.domain.enums.Severity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.List;
import java.util.Optional;

@Repository
public interface SyntaxRuleGroupJpaRepository extends JpaRepository<makko.dev.infrastructure.persistence.model.SyntaxRuleGroup, Integer> {
    Optional<makko.dev.infrastructure.persistence.model.SyntaxRuleGroup> findByGroupRuleCode(String code);
    List<makko.dev.infrastructure.persistence.model.SyntaxRuleGroup> findBySeverity(Severity severity);
    List<makko.dev.infrastructure.persistence.model.SyntaxRuleGroup> findByCategory(String category);
    List<makko.dev.infrastructure.persistence.model.SyntaxRuleGroup> findByIsActive(Boolean isActive);
    boolean existsByGroupRuleCode(String code);
}