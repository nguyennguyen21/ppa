package makko.dev.infrastructure.persistence.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.List;

@Repository
public interface SegmentFingerprintJpaRepository extends JpaRepository<makko.dev.infrastructure.persistence.model.SegmentFingerprint, Integer> {
    List<makko.dev.infrastructure.persistence.model.SegmentFingerprint> findByFingerprint(String fp);
    List<makko.dev.infrastructure.persistence.model.SegmentFingerprint> findByIsVerified(Boolean v);
}