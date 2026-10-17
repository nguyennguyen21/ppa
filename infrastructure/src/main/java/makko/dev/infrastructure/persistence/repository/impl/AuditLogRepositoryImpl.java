package makko.dev.infrastructure.persistence.repository.impl;

import makko.dev.domain.entity.AuditLog;
import makko.dev.domain.enums.AuditAction;
import makko.dev.domain.repository.AuditLogRepository;
import makko.dev.infrastructure.persistence.mapper.AuditLogMapper;
import makko.dev.infrastructure.persistence.repository.AuditLogJpaRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public class AuditLogRepositoryImpl implements AuditLogRepository {

    private final AuditLogJpaRepository jpa;
    private final AuditLogMapper mapper;

    public AuditLogRepositoryImpl(AuditLogJpaRepository jpa, AuditLogMapper mapper) {
        this.jpa = jpa;
        this.mapper = mapper;
    }

    @Override
    public Optional<AuditLog> findById(Integer id) {
        return jpa.findById(id).map(mapper::toDomain);
    }

    @Override
    public AuditLog save(AuditLog d) {
        return mapper.toDomain(jpa.save(mapper.toEntity(d)));
    }

    @Override
    public void deleteById(Integer id) {
        jpa.deleteById(id);
    }

    @Override
    @Transactional
    public void deleteOlderThan(LocalDateTime timestamp) {
        jpa.deleteByCreatedAtBefore(timestamp);
    }

    @Override
    public List<AuditLog> findByTableName(String t) {
        return mapper.toDomainList(jpa.findByTableName(t));
    }

    @Override
    public List<AuditLog> findByTableNameAndRecordId(String t, Integer r) {
        return mapper.toDomainList(jpa.findByTableNameAndRecordId(t, r));
    }

    @Override
    public List<AuditLog> findByAction(AuditAction a) {
        return mapper.toDomainList(jpa.findByAction(a));
    }

    @Override
    public List<AuditLog> findByPerformedById(Integer performedById) {
        return mapper.toDomainList(jpa.findByPerformedBy_ActorId(performedById));
    }

    @Override
    public List<AuditLog> findRecent(int limit) {
        return mapper.toDomainList(
                jpa.findRecent(PageRequest.of(0, Math.max(limit, 1))).getContent()
        );
    }

    @Override
    public List<AuditLog> findByCreatedBetween(LocalDateTime start, LocalDateTime end) {
        return mapper.toDomainList(jpa.findByCreatedAtBetween(start, end));
    }

    @Override
    public long countByTableName(String t) {
        return jpa.countByTableName(t);
    }

    @Override
    public long count() {
        return jpa.count();
    }
}