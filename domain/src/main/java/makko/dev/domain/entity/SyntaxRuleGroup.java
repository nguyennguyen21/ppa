package makko.dev.domain.entity;

import makko.dev.domain.enums.Severity;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public class SyntaxRuleGroup {

    private Integer groupId;
    private String groupRuleCode;
    private String groupRuleName;
    private String description;
    private String ruleDescription;
    private String category;
    private Severity severity;
    private Boolean isActive;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    // Relationships
    private List<SyntaxRule> rules = new ArrayList<>();

    public SyntaxRuleGroup() {}

    public Integer getGroupId() { return groupId; }
    public void setGroupId(Integer groupId) { this.groupId = groupId; }

    public String getGroupRuleCode() { return groupRuleCode; }
    public void setGroupRuleCode(String groupRuleCode) { this.groupRuleCode = groupRuleCode; }

    public String getGroupRuleName() { return groupRuleName; }
    public void setGroupRuleName(String groupRuleName) { this.groupRuleName = groupRuleName; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public String getRuleDescription() { return ruleDescription; }
    public void setRuleDescription(String ruleDescription) { this.ruleDescription = ruleDescription; }

    public String getCategory() { return category; }
    public void setCategory(String category) { this.category = category; }

    public Severity getSeverity() { return severity; }
    public void setSeverity(Severity severity) { this.severity = severity; }

    public Boolean getIsActive() { return isActive; }
    public void setIsActive(Boolean isActive) { this.isActive = isActive; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }

    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }

    public List<SyntaxRule> getRules() { return rules; }
    public void setRules(List<SyntaxRule> rules) { this.rules = rules; }
}