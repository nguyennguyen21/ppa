package makko.dev.infrastructure.persistence.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
public interface SystemStatisticJpaRepository extends JpaRepository<makko.dev.infrastructure.persistence.model.SystemStatistic, Integer> {
    Optional<makko.dev.infrastructure.persistence.model.SystemStatistic> findByStatDateAndStatKey(LocalDate d, String k);
    List<makko.dev.infrastructure.persistence.model.SystemStatistic> findByStatDate(LocalDate d);
    List<makko.dev.infrastructure.persistence.model.SystemStatistic> findByStatKey(String k);
    List<makko.dev.infrastructure.persistence.model.SystemStatistic> findByStatDateBetween(LocalDate s, LocalDate e);

    @Query("SELECT s FROM makko.dev.infrastructure.persistence.model.SystemStatistic s WHERE s.statKey = :k ORDER BY s.statDate DESC")
    Page<makko.dev.infrastructure.persistence.model.SystemStatistic> findRecentByStatKey(@Param("k") String k, Pageable pageable);
}