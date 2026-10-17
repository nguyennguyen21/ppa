package makko.dev.domain.repository;

import makko.dev.domain.entity.SimilarityResult;
import makko.dev.domain.enums.MethodType;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

public interface SimilarityResultRepository {
    Optional<SimilarityResult> findById(Integer resultId);
    List<SimilarityResult> findByFirstSnippetId(Integer firstId);
    List<SimilarityResult> findBySecondSnippetId(Integer secondId);
    List<SimilarityResult> findBySnippetPair(Integer firstId, Integer secondId);
    Optional<SimilarityResult> findBySnippetPairAndMethod(Integer firstId, Integer secondId, MethodType method);
    List<SimilarityResult> findByMethodType(MethodType method);
    List<SimilarityResult> findBySimScoreGreaterThan(BigDecimal minScore);
    List<SimilarityResult> findByThresholdPassed(Boolean passed);
    List<SimilarityResult> findTopBySimScore(int limit);
    SimilarityResult save(SimilarityResult result);
    SimilarityResult update(SimilarityResult result);
    void deleteById(Integer resultId);
    void deleteBySnippetId(Integer snippetId);
    long count();
}