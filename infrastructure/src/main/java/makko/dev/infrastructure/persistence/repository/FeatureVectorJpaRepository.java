package makko.dev.infrastructure.persistence.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;
import java.util.List;

@Repository
public interface FeatureVectorJpaRepository extends JpaRepository<makko.dev.infrastructure.persistence.model.FeatureVector, Integer> {
    List<makko.dev.infrastructure.persistence.model.FeatureVector> findByCodeSnippet_CodeId(Integer id);
    List<makko.dev.infrastructure.persistence.model.FeatureVector> findByCodeSnippet_CodeIdOrderByDimension(Integer id);
    void deleteByCodeSnippet_CodeId(Integer id);
    long countByCodeSnippet_CodeId(Integer id);

    @Query("SELECT MAX(v.dimension) FROM makko.dev.infrastructure.persistence.model.FeatureVector v")
    Integer maxDimension();


}