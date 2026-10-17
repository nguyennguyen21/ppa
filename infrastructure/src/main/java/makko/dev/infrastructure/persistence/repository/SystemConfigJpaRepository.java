package makko.dev.infrastructure.persistence.repository;

import io.micrometer.observation.ObservationFilter;
import makko.dev.domain.enums.ConfigType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.List;

@Repository
public interface SystemConfigJpaRepository extends JpaRepository<makko.dev.infrastructure.persistence.model.SystemConfig, String> {
    List<makko.dev.infrastructure.persistence.model.SystemConfig> findByConfigType(ConfigType t);
    List<makko.dev.infrastructure.persistence.model.SystemConfig> findByIsEditable(Boolean e);
    boolean existsByConfigKey(String key);


}