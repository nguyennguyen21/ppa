package makko.dev.infrastructure.persistence.mapper;

import org.springframework.stereotype.Component;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

@Component
public class SyntaxRuleGroupMapper {
    public makko.dev.domain.entity.SyntaxRuleGroup toDomain(makko.dev.infrastructure.persistence.model.SyntaxRuleGroup jpa) {
        if (jpa == null) return null;
        makko.dev.domain.entity.SyntaxRuleGroup d = new makko.dev.domain.entity.SyntaxRuleGroup();
        d.setGroupId(jpa.getGroupId());
        d.setGroupRuleCode(jpa.getGroupRuleCode());
        d.setGroupRuleName(jpa.getGroupRuleName());
        d.setDescription(jpa.getDescription());
        d.setRuleDescription(jpa.getRuleDescription());
        d.setCategory(jpa.getCategory());
        d.setSeverity(jpa.getSeverity());
        d.setIsActive(jpa.getIsActive());
        d.setCreatedAt(jpa.getCreatedAt());
        d.setUpdatedAt(jpa.getUpdatedAt());
        return d;
    }

    public makko.dev.infrastructure.persistence.model.SyntaxRuleGroup toEntity(makko.dev.domain.entity.SyntaxRuleGroup d) {
        if (d == null) return null;
        makko.dev.infrastructure.persistence.model.SyntaxRuleGroup jpa = new makko.dev.infrastructure.persistence.model.SyntaxRuleGroup();
        jpa.setGroupId(d.getGroupId());
        jpa.setGroupRuleCode(d.getGroupRuleCode());
        jpa.setGroupRuleName(d.getGroupRuleName());
        jpa.setDescription(d.getDescription());
        jpa.setRuleDescription(d.getRuleDescription());
        jpa.setCategory(d.getCategory());
        jpa.setSeverity(d.getSeverity());
        jpa.setIsActive(d.getIsActive());
        jpa.setCreatedAt(d.getCreatedAt());
        jpa.setUpdatedAt(d.getUpdatedAt());
        return jpa;
    }

    public List<makko.dev.domain.entity.SyntaxRuleGroup> toDomainList(List<makko.dev.infrastructure.persistence.model.SyntaxRuleGroup> l) {
        return l == null ? Collections.emptyList() : l.stream().map(this::toDomain).collect(Collectors.toList());
    }

    public List<makko.dev.infrastructure.persistence.model.SyntaxRuleGroup> toEntityList(List<makko.dev.domain.entity.SyntaxRuleGroup> l) {
        return l == null ? Collections.emptyList() : l.stream().map(this::toEntity).collect(Collectors.toList());
    }
}