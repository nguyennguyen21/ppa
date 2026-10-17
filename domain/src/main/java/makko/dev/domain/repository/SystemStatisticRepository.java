package makko.dev.domain.repository;

import makko.dev.domain.entity.SystemStatistic;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface SystemStatisticRepository {
    Optional<SystemStatistic> findById(Integer statId);
    Optional<SystemStatistic> findByDateAndKey(LocalDate statDate, String statKey);
    List<SystemStatistic> findByDate(LocalDate statDate);
    List<SystemStatistic> findByKey(String statKey);
    List<SystemStatistic> findByDateRange(LocalDate start, LocalDate end);
    List<SystemStatistic> findRecentByStatKey(String statKey, int limit);
    SystemStatistic save(SystemStatistic stat);
    SystemStatistic update(SystemStatistic stat);
    void deleteById(Integer statId);
    long getValue(String statKey, LocalDate date);
}