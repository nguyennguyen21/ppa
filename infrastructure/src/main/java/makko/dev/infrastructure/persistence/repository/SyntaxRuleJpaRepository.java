package makko.dev.infrastructure.persistence.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.List;
import java.util.Optional;

@Repository
public interface SyntaxRuleJpaRepository extends JpaRepository<makko.dev.infrastructure.persistence.model.SyntaxRule, Integer> {
    Optional<makko.dev.infrastructure.persistence.model.SyntaxRule> findByRuleCode(String code);
    List<makko.dev.infrastructure.persistence.model.SyntaxRule> findByGroup_GroupId(Integer groupId);
    List<makko.dev.infrastructure.persistence.model.SyntaxRule> findByIsAutoFixable(Boolean v);
    void deleteByGroup_GroupId(Integer groupId);
    boolean existsByRuleCode(String code);
}