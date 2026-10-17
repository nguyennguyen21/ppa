package makko.dev.infrastructure.persistence.repository.impl;

import makko.dev.domain.entity.SystemConfig;
import makko.dev.domain.enums.ConfigType;
import makko.dev.domain.repository.SystemConfigRepository;
import makko.dev.infrastructure.persistence.mapper.SystemConfigMapper;
import makko.dev.infrastructure.persistence.repository.SystemConfigJpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public class SystemConfigRepositoryImpl implements SystemConfigRepository {

    private final SystemConfigJpaRepository jpa;
    private final SystemConfigMapper mapper;

    public SystemConfigRepositoryImpl(SystemConfigJpaRepository jpa, SystemConfigMapper mapper) {
        this.jpa = jpa;
        this.mapper = mapper;
    }

    @Override
    public Optional<SystemConfig> findByKey(String configKey) {
        return jpa.findById(configKey).map(mapper::toDomain);
    }

    @Override
    public List<SystemConfig> findAll() {
        return mapper.toDomainList(jpa.findAll());
    }

    @Override
    public SystemConfig save(SystemConfig d) {
        return mapper.toDomain(jpa.save(mapper.toEntity(d)));
    }

    @Override
    public SystemConfig update(SystemConfig d) {
        return mapper.toDomain(jpa.save(mapper.toEntity(d)));
    }

    @Override
    public void deleteByKey(String configKey) {
        // configKey là Primary Key, dùng deleteById có sẵn
        jpa.deleteById(configKey);
    }

    @Override
    public boolean existsByKey(String configKey) {
        // Dùng method đã có trong JPA interface của bạn
        return jpa.existsByConfigKey(configKey);
    }

    @Override
    public String getValue(String configKey) {
        return jpa.findById(configKey)
                .map(mapper::toDomain)
                .map(SystemConfig::getConfigValue)
                .orElse(null);
    }

    @Override
    public String getValue(String configKey, String defaultValue) {
        return jpa.findById(configKey)
                .map(mapper::toDomain)
                .map(SystemConfig::getConfigValue)
                .orElse(defaultValue);
    }

    @Override
    public List<SystemConfig> findByConfigType(ConfigType t) {
        return mapper.toDomainList(jpa.findByConfigType(t));
    }

    @Override
    public List<SystemConfig> findByIsEditable(Boolean e) {
        return mapper.toDomainList(jpa.findByIsEditable(e));
    }
}