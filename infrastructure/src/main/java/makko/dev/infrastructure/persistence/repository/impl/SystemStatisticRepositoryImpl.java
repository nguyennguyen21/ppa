package makko.dev.infrastructure.persistence.repository.impl;

import makko.dev.domain.entity.SystemStatistic;
import makko.dev.domain.repository.SystemStatisticRepository;
import makko.dev.infrastructure.persistence.mapper.SystemStatisticMapper;
import makko.dev.infrastructure.persistence.repository.SystemStatisticJpaRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
public class SystemStatisticRepositoryImpl implements SystemStatisticRepository {

    private final SystemStatisticJpaRepository jpa;
    private final SystemStatisticMapper mapper;

    public SystemStatisticRepositoryImpl(SystemStatisticJpaRepository jpa, SystemStatisticMapper mapper) {
        this.jpa = jpa;
        this.mapper = mapper;
    }

    @Override
    public Optional<SystemStatistic> findById(Integer id) {
        return jpa.findById(id).map(mapper::toDomain);
    }

    @Override
    public Optional<SystemStatistic> findByDateAndKey(LocalDate statDate, String statKey) {
        return jpa.findByStatDateAndStatKey(statDate, statKey).map(mapper::toDomain);
    }

    @Override
    public List<SystemStatistic> findByDate(LocalDate statDate) {
        return mapper.toDomainList(jpa.findByStatDate(statDate));
    }

    @Override
    public List<SystemStatistic> findByKey(String statKey) {
        return mapper.toDomainList(jpa.findByStatKey(statKey));
    }

    @Override
    public List<SystemStatistic> findByDateRange(LocalDate start, LocalDate end) {
        return mapper.toDomainList(jpa.findByStatDateBetween(start, end));
    }

    @Override
    public List<SystemStatistic> findRecentByStatKey(String statKey, int limit) {
        return mapper.toDomainList(jpa.findRecentByStatKey(statKey, PageRequest.of(0, Math.max(limit, 1))).getContent());
    }

    @Override
    public SystemStatistic save(SystemStatistic d) {
        return mapper.toDomain(jpa.save(mapper.toEntity(d)));
    }

    @Override
    public SystemStatistic update(SystemStatistic d) {
        return mapper.toDomain(jpa.save(mapper.toEntity(d)));
    }

    @Override
    public void deleteById(Integer id) {
        jpa.deleteById(id);
    }

    @Override
    public long getValue(String statKey, LocalDate date) {
        return jpa.findByStatDateAndStatKey(date, statKey)
                .map(mapper::toDomain)
                .map(SystemStatistic::getStatValue)
                .orElse(0L);
    }
}