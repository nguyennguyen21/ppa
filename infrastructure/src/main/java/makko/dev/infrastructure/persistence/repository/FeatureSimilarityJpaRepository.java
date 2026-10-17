package makko.dev.infrastructure.persistence.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

@Repository
public interface FeatureSimilarityJpaRepository extends JpaRepository<makko.dev.infrastructure.persistence.model.FeatureSimilarity, Integer> {
    List<makko.dev.infrastructure.persistence.model.FeatureSimilarity> findByFirstSnippet_CodeId(Integer id);
    List<makko.dev.infrastructure.persistence.model.FeatureSimilarity> findBySecondSnippet_CodeId(Integer id);
    List<makko.dev.infrastructure.persistence.model.FeatureSimilarity> findByFeatureGroup(String g);
    List<makko.dev.infrastructure.persistence.model.FeatureSimilarity> findBySimilarityScoreGreaterThan(BigDecimal m);

    @Query("SELECT f FROM makko.dev.infrastructure.persistence.model.FeatureSimilarity f WHERE f.firstSnippet.codeId = :x AND f.secondSnippet.codeId = :y")
    List<makko.dev.infrastructure.persistence.model.FeatureSimilarity> findBySnippetPair(@Param("x") Integer x, @Param("y") Integer y);

    @Query("SELECT f FROM makko.dev.infrastructure.persistence.model.FeatureSimilarity f WHERE f.firstSnippet.codeId = :x AND f.secondSnippet.codeId = :y AND f.featureGroup = :g")
    List<makko.dev.infrastructure.persistence.model.FeatureSimilarity> findBySnippetPairAndGroup(@Param("x") Integer x, @Param("y") Integer y, @Param("g") String g);

    @Query("SELECT f FROM makko.dev.infrastructure.persistence.model.FeatureSimilarity f WHERE f.firstSnippet.codeId = :a AND f.secondSnippet.codeId = :b AND f.featureGroup = :g AND f.featureName = :n")
    Optional<makko.dev.infrastructure.persistence.model.FeatureSimilarity> findByFullKey(@Param("a") Integer a, @Param("b") Integer b, @Param("g") String g, @Param("n") String n);

    void deleteByFirstSnippet_CodeIdOrSecondSnippet_CodeId(Integer id1, Integer id2);
}