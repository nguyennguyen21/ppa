package makko.dev.infrastructure.persistence.repository.impl;

import makko.dev.domain.entity.SyntaxRuleGroup;
import makko.dev.domain.enums.Severity;
import makko.dev.domain.repository.SyntaxRuleGroupRepository;
import makko.dev.infrastructure.persistence.mapper.SyntaxRuleGroupMapper;
import makko.dev.infrastructure.persistence.repository.SyntaxRuleGroupJpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public class SyntaxRuleGroupRepositoryImpl implements SyntaxRuleGroupRepository {
    private final SyntaxRuleGroupJpaRepository jpa;
    private final SyntaxRuleGroupMapper mapper;

    public SyntaxRuleGroupRepositoryImpl(SyntaxRuleGroupJpaRepository jpa, SyntaxRuleGroupMapper mapper) {
        this.jpa = jpa;
        this.mapper = mapper;
    }

    @Override public Optional<SyntaxRuleGroup> findById(Integer id) { return jpa.findById(id).map(mapper::toDomain); }
    @Override public Optional<SyntaxRuleGroup> findByGroupRuleCode(String code) { return jpa.findByGroupRuleCode(code).map(mapper::toDomain); }
    @Override public List<SyntaxRuleGroup> findAll() { return mapper.toDomainList(jpa.findAll()); }
    @Override public List<SyntaxRuleGroup> findBySeverity(Severity s) { return mapper.toDomainList(jpa.findBySeverity(s)); }
    @Override public List<SyntaxRuleGroup> findByCategory(String c) { return mapper.toDomainList(jpa.findByCategory(c)); }
    @Override public List<SyntaxRuleGroup> findByIsActive(Boolean a) { return mapper.toDomainList(jpa.findByIsActive(a)); }
    @Override public SyntaxRuleGroup save(SyntaxRuleGroup d) { return mapper.toDomain(jpa.save(mapper.toEntity(d))); }
    @Override public SyntaxRuleGroup update(SyntaxRuleGroup d) { return mapper.toDomain(jpa.save(mapper.toEntity(d))); }
    @Override public void deleteById(Integer id) { jpa.deleteById(id); }
    @Override public boolean existsByGroupRuleCode(String code) { return jpa.existsByGroupRuleCode(code); }
}