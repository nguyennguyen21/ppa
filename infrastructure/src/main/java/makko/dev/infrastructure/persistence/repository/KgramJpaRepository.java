package makko.dev.infrastructure.persistence.repository;

import makko.dev.infrastructure.persistence.model.Kgram;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Repository for the normalized {@code kgram} dictionary.
 * {@code INSERT IGNORE} keeps the operation idempotent: the same k-gram may
 * appear in many snippets, but the dictionary stores it exactly once.
 */
@Repository
public interface KgramJpaRepository extends JpaRepository<Kgram, String> {

    @Modifying
    @Transactional
    @Query(value = "INSERT IGNORE INTO kgram (kgram_hash, kgram_value, kgram_size) " +
            "VALUES (:hash, :value, :size)", nativeQuery = true)
    void insertIgnore(@Param("hash") String hash,
                      @Param("value") String value,
                      @Param("size") int size);

    java.util.Optional<Kgram> findByKgramHash(String kgramHash);
}
