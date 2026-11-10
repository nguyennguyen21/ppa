package makko.dev.domain.repository;

import makko.dev.domain.entity.CodeFeatureMetrics;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

public interface CodeFeatureMetricsRepository {
    Optional<CodeFeatureMetrics> findById(Integer featureId);
    Optional<CodeFeatureMetrics> findByCodeSnippetId(Integer codeSnippetId);
    List<CodeFeatureMetrics> findAll();
    List<CodeFeatureMetrics> findAllByCodeSnippetIdIn(List<Integer> codeSnippetIds);
    List<CodeFeatureMetrics> findByCyclomaticComplexityGreaterThan(Integer min);
    List<CodeFeatureMetrics> findByNamingConsistencyGreaterThan(BigDecimal minConsistency);
    List<CodeFeatureMetrics> findByCommentRatioGreaterThan(BigDecimal minRatio);
    CodeFeatureMetrics save(CodeFeatureMetrics metrics);
    CodeFeatureMetrics update(CodeFeatureMetrics metrics);
    void deleteById(Integer featureId);
    void deleteByCodeSnippetId(Integer codeSnippetId);
    long count();
}