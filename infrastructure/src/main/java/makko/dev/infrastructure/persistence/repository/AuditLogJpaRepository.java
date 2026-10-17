package makko.dev.infrastructure.persistence.repository;

import makko.dev.domain.enums.AuditAction;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;
import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface AuditLogJpaRepository extends JpaRepository<makko.dev.infrastructure.persistence.model.AuditLog, Integer> {
    List<makko.dev.infrastructure.persistence.model.AuditLog> findByTableName(String t);
    List<makko.dev.infrastructure.persistence.model.AuditLog> findByTableNameAndRecordId(String t, Integer r);
    List<makko.dev.infrastructure.persistence.model.AuditLog> findByAction(AuditAction a);
    List<makko.dev.infrastructure.persistence.model.AuditLog> findByPerformedBy_ActorId(Integer id);

    @Query("SELECT a FROM makko.dev.infrastructure.persistence.model.AuditLog a ORDER BY a.createdAt DESC")
    Page<makko.dev.infrastructure.persistence.model.AuditLog> findRecent(Pageable pageable);

    List<makko.dev.infrastructure.persistence.model.AuditLog> findByCreatedAtBetween(LocalDateTime s, LocalDateTime e);
    void deleteByCreatedAtBefore(LocalDateTime ts);
    long countByTableName(String t);
}