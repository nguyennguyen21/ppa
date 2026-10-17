package makko.dev.infrastructure.persistence.repository.impl;

import makko.dev.domain.entity.SyntaxRule;
import makko.dev.domain.repository.SyntaxRuleRepository;
import makko.dev.infrastructure.persistence.mapper.SyntaxRuleMapper;
import makko.dev.infrastructure.persistence.repository.SyntaxRuleJpaRepository;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Repository
public class SyntaxRuleRepositoryImpl implements SyntaxRuleRepository {
    private final SyntaxRuleJpaRepository jpa;
    private final SyntaxRuleMapper mapper;

    public SyntaxRuleRepositoryImpl(SyntaxRuleJpaRepository jpa, SyntaxRuleMapper mapper) {
        this.jpa = jpa;
        this.mapper = mapper;
    }

    @Override public Optional<SyntaxRule> findById(Integer id) { return jpa.findById(id).map(mapper::toDomain); }
    @Override public Optional<SyntaxRule> findByRuleCode(String code) { return jpa.findByRuleCode(code).map(mapper::toDomain); }
    @Override public List<SyntaxRule> findAll() { return mapper.toDomainList(jpa.findAll()); }
    @Override public List<SyntaxRule> findByGroupId(Integer id) { return mapper.toDomainList(jpa.findByGroup_GroupId(id)); }
    @Override public List<SyntaxRule> findByIsAutoFixable(Boolean v) { return mapper.toDomainList(jpa.findByIsAutoFixable(v)); }
    @Override public SyntaxRule save(SyntaxRule d) { return mapper.toDomain(jpa.save(mapper.toEntity(d))); }
    @Override public SyntaxRule update(SyntaxRule d) { return mapper.toDomain(jpa.save(mapper.toEntity(d))); }
    @Override public void deleteById(Integer id) { jpa.deleteById(id); }
    @Override @Transactional public void deleteByGroupId(Integer id) { jpa.deleteByGroup_GroupId(id); }
    @Override public boolean existsByRuleCode(String code) { return jpa.existsByRuleCode(code); }
}