package makko.dev.infrastructure.persistence.mapper;

import org.springframework.stereotype.Component;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

@Component
public class SyntaxRuleMapper {
    private final SyntaxRuleGroupMapper groupMapper;

    public SyntaxRuleMapper(SyntaxRuleGroupMapper groupMapper) {
        this.groupMapper = groupMapper;
    }

    public makko.dev.domain.entity.SyntaxRule toDomain(makko.dev.infrastructure.persistence.model.SyntaxRule jpa) {
        if (jpa == null) return null;
        makko.dev.domain.entity.SyntaxRule d = new makko.dev.domain.entity.SyntaxRule();
        d.setRuleId(jpa.getRuleId());
        if (jpa.getGroup() != null) d.setGroup(groupMapper.toDomain(jpa.getGroup()));
        d.setRuleCode(jpa.getRuleCode());
        d.setRuleName(jpa.getRuleName());
        d.setRuleDescription(jpa.getRuleDescription());
        d.setPattern(jpa.getPattern());
        d.setReplacement(jpa.getReplacement());
        d.setIsAutoFixable(jpa.getIsAutoFixable());
        d.setCreatedAt(jpa.getCreatedAt());
        return d;
    }

    public makko.dev.infrastructure.persistence.model.SyntaxRule toEntity(makko.dev.domain.entity.SyntaxRule d) {
        if (d == null) return null;
        makko.dev.infrastructure.persistence.model.SyntaxRule jpa = new makko.dev.infrastructure.persistence.model.SyntaxRule();
        jpa.setRuleId(d.getRuleId());
        if (d.getGroup() != null) jpa.setGroup(groupMapper.toEntity(d.getGroup()));
        jpa.setRuleCode(d.getRuleCode());
        jpa.setRuleName(d.getRuleName());
        jpa.setRuleDescription(d.getRuleDescription());
        jpa.setPattern(d.getPattern());
        jpa.setReplacement(d.getReplacement());
        jpa.setIsAutoFixable(d.getIsAutoFixable());
        jpa.setCreatedAt(d.getCreatedAt());
        return jpa;
    }

    public List<makko.dev.domain.entity.SyntaxRule> toDomainList(List<makko.dev.infrastructure.persistence.model.SyntaxRule> l) {
        return l == null ? Collections.emptyList() : l.stream().map(this::toDomain).collect(Collectors.toList());
    }

    public List<makko.dev.infrastructure.persistence.model.SyntaxRule> toEntityList(List<makko.dev.domain.entity.SyntaxRule> l) {
        return l == null ? Collections.emptyList() : l.stream().map(this::toEntity).collect(Collectors.toList());
    }
}