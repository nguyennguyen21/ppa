package makko.dev.domain.repository;

import makko.dev.domain.entity.LanguageProfile;
import java.util.Optional;

public interface LanguageProfileRepository {
    Optional<LanguageProfile> findByLanguageCode(String languageCode);
    LanguageProfile save(LanguageProfile profile);
}