package makko.dev.domain.repository;

import makko.dev.domain.entity.SegmentFingerprint;
import java.util.List;
import java.util.Optional;

public interface SegmentFingerprintRepository {
    Optional<SegmentFingerprint> findById(Integer matchedSegmentId);
    List<SegmentFingerprint> findByFingerprint(String fingerprint);
    List<SegmentFingerprint> findByIsVerified(Boolean isVerified);
    SegmentFingerprint save(SegmentFingerprint segment);
    List<SegmentFingerprint> saveAll(List<SegmentFingerprint> segments);
    void deleteById(Integer matchedSegmentId);
}