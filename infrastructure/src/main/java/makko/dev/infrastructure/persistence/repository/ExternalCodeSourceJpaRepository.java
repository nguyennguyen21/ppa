package makko.dev.infrastructure.persistence.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ExternalCodeSourceJpaRepository
        extends JpaRepository<makko.dev.infrastructure.persistence.model.ExternalCodeSource, Long> {

    Optional<makko.dev.infrastructure.persistence.model.ExternalCodeSource>
            findByProviderAndExternalId(String provider, String externalId);

    List<makko.dev.infrastructure.persistence.model.ExternalCodeSource> findByProvider(String provider);

    List<makko.dev.infrastructure.persistence.model.ExternalCodeSource> findByContentHash(String contentHash);

    List<makko.dev.infrastructure.persistence.model.ExternalCodeSource> findByLanguage(String language);

    Page<makko.dev.infrastructure.persistence.model.ExternalCodeSource>
            findAllByOrderByCreatedAtDesc(Pageable pageable);
}
