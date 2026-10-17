package makko.dev.domain.repository;

import makko.dev.domain.entity.FeatureVector;
import java.util.List;
import java.util.Optional;

public interface FeatureVectorRepository {
    Optional<FeatureVector> findById(Integer vectorId);
    List<FeatureVector> findByCodeSnippetId(Integer codeSnippetId);
    List<FeatureVector> findByCodeSnippetIdOrderByDimension(Integer codeSnippetId);
    FeatureVector save(FeatureVector vector);
    List<FeatureVector> saveAll(List<FeatureVector> vectors);
    void deleteById(Integer vectorId);
    void deleteByCodeSnippetId(Integer codeSnippetId);
    long countByCodeSnippetId(Integer codeSnippetId);
    int maxDimension();
}