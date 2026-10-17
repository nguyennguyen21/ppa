package makko.dev.infrastructure.persistence.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

@Repository
public interface FeatureSimilarityCacheJpaRepository extends JpaRepository<makko.dev.infrastructure.persistence.model.FeatureSimilarityCache, Integer> {
    List<makko.dev.infrastructure.persistence.model.FeatureSimilarityCache> findByFirstSnippet_CodeId(Integer id);
    List<makko.dev.infrastructure.persistence.model.FeatureSimilarityCache> findBySecondSnippet_CodeId(Integer id);
    List<makko.dev.infrastructure.persistence.model.FeatureSimilarityCache> findByOverallFeatureSimGreaterThan(BigDecimal m);

    @Query("SELECT c FROM makko.dev.infrastructure.persistence.model.FeatureSimilarityCache c WHERE c.firstSnippet.codeId = :f AND c.secondSnippet.codeId = :s")
    Optional<makko.dev.infrastructure.persistence.model.FeatureSimilarityCache> findBySnippetPair(@Param("f") Integer f, @Param("s") Integer s);

    @Modifying
    @Query(value = "CALL sp_refresh_feature_similarity_cache()", nativeQuery = true)
    void refreshCache();

    void deleteByFirstSnippet_CodeIdOrSecondSnippet_CodeId(Integer id1, Integer id2);
}