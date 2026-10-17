package makko.dev.infrastructure.persistence.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.List;
import java.util.Optional;

@Repository
public interface FingerprintIndexJpaRepository extends JpaRepository<makko.dev.infrastructure.persistence.model.FingerprintIndex, Integer> {
    Optional<makko.dev.infrastructure.persistence.model.FingerprintIndex> findByFingerprintHash(String hash);
    List<makko.dev.infrastructure.persistence.model.FingerprintIndex> findByIsBaseFile(Boolean v);
    boolean existsByFingerprintHash(String hash);
}