package makko.dev.infrastructure.persistence.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

@Repository
public interface CodeFeatureMetricsJpaRepository extends JpaRepository<makko.dev.infrastructure.persistence.model.CodeFeatureMetrics, Integer> {
    Optional<makko.dev.infrastructure.persistence.model.CodeFeatureMetrics> findByCodeSnippet_CodeId(Integer id);
    List<makko.dev.infrastructure.persistence.model.CodeFeatureMetrics> findAllByCodeSnippet_CodeIdIn(List<Integer> ids);
    List<makko.dev.infrastructure.persistence.model.CodeFeatureMetrics> findByCyclomaticComplexityFeatGreaterThan(Integer min);
    List<makko.dev.infrastructure.persistence.model.CodeFeatureMetrics> findByFunctionNamingConsistencyGreaterThan(BigDecimal min);
    List<makko.dev.infrastructure.persistence.model.CodeFeatureMetrics> findByCommentRatioGreaterThan(BigDecimal min);
    void deleteByCodeSnippet_CodeId(Integer id);
}