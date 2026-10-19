package makko.dev.infrastructure.persistence.repository;

import makko.dev.infrastructure.persistence.model.LanguageProfiles;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.Optional;

@Repository
public interface LanguageProfileJpaRepository extends JpaRepository<LanguageProfiles, Integer> {
    Optional<LanguageProfiles> findByLanguageCode(String languageCode);
}