package makko.dev.domain.entity;

import makko.dev.domain.enums.ConfigType;

import java.time.LocalDateTime;

public class SystemConfig {

    private String configKey;
    private String configValue;
    private ConfigType configType;
    private String description;
    private Boolean isEditable;
    private Actor updatedBy;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public SystemConfig() {}

    public String getConfigKey() { return configKey; }
    public void setConfigKey(String configKey) { this.configKey = configKey; }

    public String getConfigValue() { return configValue; }
    public void setConfigValue(String configValue) { this.configValue = configValue; }

    public ConfigType getConfigType() { return configType; }
    public void setConfigType(ConfigType configType) { this.configType = configType; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public Boolean getIsEditable() { return isEditable; }
    public void setIsEditable(Boolean isEditable) { this.isEditable = isEditable; }

    public Actor getUpdatedBy() { return updatedBy; }
    public void setUpdatedBy(Actor updatedBy) { this.updatedBy = updatedBy; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }

    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}