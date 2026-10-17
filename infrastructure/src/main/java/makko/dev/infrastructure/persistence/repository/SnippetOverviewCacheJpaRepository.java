package makko.dev.infrastructure.persistence.repository;

import makko.dev.domain.enums.ActorType;
import makko.dev.domain.enums.SnippetStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;
import java.util.List;

@Repository
public interface SnippetOverviewCacheJpaRepository extends JpaRepository<makko.dev.infrastructure.persistence.model.SnippetOverviewCache, Integer> {
    List<makko.dev.infrastructure.persistence.model.SnippetOverviewCache> findByStatus(SnippetStatus s);
    List<makko.dev.infrastructure.persistence.model.SnippetOverviewCache> findByAuthorType(ActorType t);
    List<makko.dev.infrastructure.persistence.model.SnippetOverviewCache> findByLanguage(String l);

    @Modifying
    @Query(value = "CALL sp_refresh_snippet_overview()", nativeQuery = true)
    void refreshCache();
}