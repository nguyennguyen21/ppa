package makko.dev.domain.repository;

import makko.dev.domain.entity.AuditLog;
import makko.dev.domain.enums.AuditAction;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface AuditLogRepository {
    Optional<AuditLog> findById(Integer auditId);
    List<AuditLog> findByTableName(String tableName);
    List<AuditLog> findByTableNameAndRecordId(String tableName, Integer recordId);
    List<AuditLog> findByAction(AuditAction action);
    List<AuditLog> findByPerformedById(Integer performedById);
    List<AuditLog> findRecent(int limit);
    List<AuditLog> findByCreatedBetween(LocalDateTime start, LocalDateTime end);
    AuditLog save(AuditLog log);
    void deleteById(Integer auditId);
    void deleteOlderThan(LocalDateTime timestamp);
    long count();
    long countByTableName(String tableName);
}