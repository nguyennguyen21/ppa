package makko.dev.domain.repository;

import makko.dev.domain.entity.SnippetOverviewCache;
import makko.dev.domain.enums.ActorType;
import makko.dev.domain.enums.SnippetStatus;
import java.util.List;
import java.util.Optional;

public interface SnippetOverviewCacheRepository {
    Optional<SnippetOverviewCache> findByCodeId(Integer codeId);
    List<SnippetOverviewCache> findAll();
    List<SnippetOverviewCache> findByStatus(SnippetStatus status);
    List<SnippetOverviewCache> findByAuthorType(ActorType authorType);
    List<SnippetOverviewCache> findByLanguage(String language);
    SnippetOverviewCache save(SnippetOverviewCache cache);
    SnippetOverviewCache update(SnippetOverviewCache cache);
    void deleteByCodeId(Integer codeId);
    void refresh();
    long count();
}