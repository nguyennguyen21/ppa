package makko.dev.domain.entity;

import java.time.LocalDateTime;

public class SyntaxRule {

    private Integer ruleId;
    private SyntaxRuleGroup group;
    private String ruleCode;
    private String ruleName;
    private String ruleDescription;
    private String pattern;
    private String replacement;
    private Boolean isAutoFixable;
    private LocalDateTime createdAt;

    public SyntaxRule() {}

    public Integer getRuleId() { return ruleId; }
    public void setRuleId(Integer ruleId) { this.ruleId = ruleId; }

    public SyntaxRuleGroup getGroup() { return group; }
    public void setGroup(SyntaxRuleGroup group) { this.group = group; }

    public String getRuleCode() { return ruleCode; }
    public void setRuleCode(String ruleCode) { this.ruleCode = ruleCode; }

    public String getRuleName() { return ruleName; }
    public void setRuleName(String ruleName) { this.ruleName = ruleName; }

    public String getRuleDescription() { return ruleDescription; }
    public void setRuleDescription(String ruleDescription) { this.ruleDescription = ruleDescription; }

    public String getPattern() { return pattern; }
    public void setPattern(String pattern) { this.pattern = pattern; }

    public String getReplacement() { return replacement; }
    public void setReplacement(String replacement) { this.replacement = replacement; }

    public Boolean getIsAutoFixable() { return isAutoFixable; }
    public void setIsAutoFixable(Boolean isAutoFixable) { this.isAutoFixable = isAutoFixable; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}