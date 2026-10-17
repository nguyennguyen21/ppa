package makko.dev.domain.repository;

import makko.dev.domain.entity.SystemConfig;
import makko.dev.domain.enums.ConfigType;
import java.util.List;
import java.util.Optional;

public interface SystemConfigRepository {
    Optional<SystemConfig> findByKey(String configKey);
    List<SystemConfig> findAll();
    List<SystemConfig> findByConfigType(ConfigType configType);
    List<SystemConfig> findByIsEditable(Boolean isEditable);
    SystemConfig save(SystemConfig config);
    SystemConfig update(SystemConfig config);
    void deleteByKey(String configKey);
    boolean existsByKey(String configKey);
    String getValue(String configKey);
    String getValue(String configKey, String defaultValue);
}