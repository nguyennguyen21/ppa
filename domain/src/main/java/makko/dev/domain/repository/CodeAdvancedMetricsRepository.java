package makko.dev.domain.repository;

import makko.dev.domain.entity.CodeAdvancedMetrics;
import java.util.List;
import java.util.Optional;

public interface CodeAdvancedMetricsRepository {
    Optional<CodeAdvancedMetrics> findById(Integer metricId);
    List<CodeAdvancedMetrics> findByCodeSnippetId(Integer codeSnippetId);
    Optional<CodeAdvancedMetrics> findLatestByCodeSnippetId(Integer codeSnippetId);
    CodeAdvancedMetrics save(CodeAdvancedMetrics metrics);
    void deleteById(Integer metricId);
    void deleteByCodeSnippetId(Integer codeSnippetId);
}