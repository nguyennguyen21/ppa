package makko.dev.infrastructure.persistence.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import java.util.List;
import java.util.Optional;

@Repository
public interface ThresholdConfigJpaRepository extends JpaRepository<makko.dev.infrastructure.persistence.model.ThresholdConfig, Integer> {
    Optional<makko.dev.infrastructure.persistence.model.ThresholdConfig> findByMethodName(String m);
    List<makko.dev.infrastructure.persistence.model.ThresholdConfig> findByIsActive(Boolean a);

    @Query("SELECT t FROM makko.dev.infrastructure.persistence.model.ThresholdConfig t WHERE t.methodName = :m AND t.isActive = true")
    Optional<makko.dev.infrastructure.persistence.model.ThresholdConfig> findActiveByMethodName(@Param("m") String m);

    boolean existsByMethodName(String m);
}