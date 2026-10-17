package makko.dev.domain.repository;

import makko.dev.domain.entity.TfidfVector;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

public interface TfidfVectorRepository {
    Optional<TfidfVector> findById(Integer tfidfId);
    List<TfidfVector> findByCodeSnippetId(Integer codeSnippetId);
    List<TfidfVector> findByCodeSnippetIdOrderByScoreDesc(Integer codeSnippetId);
    List<TfidfVector> findByTerm(String term);
    List<TfidfVector> findByTfidfScoreGreaterThan(BigDecimal minScore);
    TfidfVector save(TfidfVector vector);
    List<TfidfVector> saveAll(List<TfidfVector> vectors);
    void deleteById(Integer tfidfId);
    void deleteByCodeSnippetId(Integer codeSnippetId);
    long countDistinctTerms();
    long countDistinctCodeSnippets();
}