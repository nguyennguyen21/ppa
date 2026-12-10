package makko.dev.domain.repository;

import makko.dev.domain.entity.ExternalCodeSource;

import java.util.List;
import java.util.Optional;

/**
 * Cang doc/ghi cho bang {@code external_code_sources}.
 */
public interface ExternalCodeSourceRepository {

    ExternalCodeSource save(ExternalCodeSource source);

    ExternalCodeSource update(ExternalCodeSource source);

    Optional<ExternalCodeSource> findById(Long id);

    Optional<ExternalCodeSource> findByProviderAndExternalId(String provider, String externalId);

    List<ExternalCodeSource> findByProvider(String provider);

    List<ExternalCodeSource> findByContentHash(String contentHash);

    List<ExternalCodeSource> findByLanguage(String language);

    /** Cac nguon moi nhat, moi nhat truoc. */
    List<ExternalCodeSource> findRecent(int limit);

    long count();

    void deleteById(Long id);
}
