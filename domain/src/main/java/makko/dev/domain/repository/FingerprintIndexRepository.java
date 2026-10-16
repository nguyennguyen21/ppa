package makko.dev.domain.repository;

import makko.dev.domain.entity.FingerprintIndex;
import java.util.List;
import java.util.Optional;

public interface FingerprintIndexRepository {
    Optional<FingerprintIndex> findById(Integer fingerprintId);
    Optional<FingerprintIndex> findByFingerprintHash(String hash);
    List<FingerprintIndex> findAll();
    List<FingerprintIndex> findByIsBaseFile(Boolean isBaseFile);
    FingerprintIndex save(FingerprintIndex fingerprint);
    List<FingerprintIndex> saveAll(List<FingerprintIndex> fingerprints);
    void deleteById(Integer fingerprintId);
    long count();
    boolean existsByFingerprintHash(String hash);
}