package makko.dev.domain.repository;

import makko.dev.domain.entity.FeatureSimilarity;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

public interface FeatureSimilarityRepository {
    Optional<FeatureSimilarity> findById(Integer featureSimId);
    List<FeatureSimilarity> findBySnippetPair(Integer firstId, Integer secondId);
    List<FeatureSimilarity> findByFirstSnippetId(Integer firstId);
    List<FeatureSimilarity> findBySecondSnippetId(Integer secondId);
    List<FeatureSimilarity> findByFeatureGroup(String featureGroup);
    List<FeatureSimilarity> findBySnippetPairAndGroup(Integer firstId, Integer secondId, String featureGroup);
    List<FeatureSimilarity> findBySimilarityScoreGreaterThan(BigDecimal minScore);
    Optional<FeatureSimilarity> findByFullKey(Integer firstId, Integer secondId, String featureGroup, String featureName);
    FeatureSimilarity save(FeatureSimilarity similarity);
    List<FeatureSimilarity> saveAll(List<FeatureSimilarity> similarities);
    void deleteById(Integer featureSimId);
    void deleteBySnippetId(Integer snippetId);
}