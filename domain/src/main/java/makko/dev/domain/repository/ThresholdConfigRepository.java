package makko.dev.domain.repository;

import makko.dev.domain.entity.ThresholdConfig;
import java.util.List;
import java.util.Optional;

public interface ThresholdConfigRepository {
    Optional<ThresholdConfig> findById(Integer configId);
    Optional<ThresholdConfig> findByMethodName(String methodName);
    List<ThresholdConfig> findAll();
    List<ThresholdConfig> findByIsActive(Boolean isActive);
    Optional<ThresholdConfig> findActiveByMethodName(String methodName);
    ThresholdConfig save(ThresholdConfig config);
    ThresholdConfig update(ThresholdConfig config);
    void deleteById(Integer configId);
    boolean existsByMethodName(String methodName);
}