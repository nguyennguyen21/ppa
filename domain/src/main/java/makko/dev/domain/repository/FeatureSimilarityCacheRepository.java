package makko.dev.domain.repository;

import makko.dev.domain.entity.FeatureSimilarityCache;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

public interface FeatureSimilarityCacheRepository {
    Optional<FeatureSimilarityCache> findBySnippetPair(Integer firstId, Integer secondId);
    List<FeatureSimilarityCache> findByFirstSnippetId(Integer firstId);
    List<FeatureSimilarityCache> findBySecondSnippetId(Integer secondId);
    List<FeatureSimilarityCache> findByOverallFeatureSimGreaterThan(BigDecimal minScore);
    FeatureSimilarityCache save(FeatureSimilarityCache cache);
    FeatureSimilarityCache update(FeatureSimilarityCache cache);
    void deleteBySnippetId(Integer snippetId);
    void refresh();
    long count();
}