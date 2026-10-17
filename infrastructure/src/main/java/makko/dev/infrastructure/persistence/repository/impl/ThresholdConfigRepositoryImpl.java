package makko.dev.infrastructure.persistence.repository.impl;

import makko.dev.domain.entity.ThresholdConfig;
import makko.dev.domain.repository.ThresholdConfigRepository;
import makko.dev.infrastructure.persistence.mapper.ThresholdConfigMapper;
import makko.dev.infrastructure.persistence.repository.ThresholdConfigJpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public class ThresholdConfigRepositoryImpl implements ThresholdConfigRepository {

    private final ThresholdConfigJpaRepository jpa;
    private final ThresholdConfigMapper mapper;

    public ThresholdConfigRepositoryImpl(ThresholdConfigJpaRepository jpa, ThresholdConfigMapper mapper) {
        this.jpa = jpa;
        this.mapper = mapper;
    }

    @Override
    public Optional<ThresholdConfig> findById(Integer id) {
        return jpa.findById(id).map(mapper::toDomain);
    }

    @Override
    public List<ThresholdConfig> findAll() {
        return mapper.toDomainList(jpa.findAll());
    }

    @Override
    public ThresholdConfig save(ThresholdConfig d) {
        return mapper.toDomain(jpa.save(mapper.toEntity(d)));
    }

    @Override
    public ThresholdConfig update(ThresholdConfig d) {
        return mapper.toDomain(jpa.save(mapper.toEntity(d)));
    }

    @Override
    public void deleteById(Integer id) {
        jpa.deleteById(id);
    }

    @Override
    public Optional<ThresholdConfig> findByMethodName(String name) {
        return jpa.findByMethodName(name).map(mapper::toDomain);
    }

    @Override
    public List<ThresholdConfig> findByIsActive(Boolean active) {
        return mapper.toDomainList(jpa.findByIsActive(active));
    }

    @Override
    public Optional<ThresholdConfig> findActiveByMethodName(String methodName) {
        return jpa.findByMethodName(methodName)
                .map(mapper::toDomain)
                .filter(config -> Boolean.TRUE.equals(config.getIsActive()));
    }

    @Override
    public boolean existsByMethodName(String name) {
        return jpa.existsByMethodName(name);
    }
}