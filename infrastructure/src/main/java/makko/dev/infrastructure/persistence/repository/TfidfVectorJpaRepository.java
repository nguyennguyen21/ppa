package makko.dev.infrastructure.persistence.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;
import java.math.BigDecimal;
import java.util.List;

@Repository
public interface TfidfVectorJpaRepository extends JpaRepository<makko.dev.infrastructure.persistence.model.TfidfVector, Integer> {
    List<makko.dev.infrastructure.persistence.model.TfidfVector> findByCodeSnippet_CodeId(Integer id);
    List<makko.dev.infrastructure.persistence.model.TfidfVector> findByCodeSnippet_CodeIdOrderByTfidfScoreDesc(Integer id);
    List<makko.dev.infrastructure.persistence.model.TfidfVector> findByTerm(String term);
    List<makko.dev.infrastructure.persistence.model.TfidfVector> findByTfidfScoreGreaterThan(BigDecimal min);
    void deleteByCodeSnippet_CodeId(Integer id);

    @Query("SELECT COUNT(DISTINCT t.term) FROM makko.dev.infrastructure.persistence.model.TfidfVector t")
    long countDistinctTerms();

    @Query("SELECT COUNT(DISTINCT t.codeSnippet.codeId) FROM makko.dev.infrastructure.persistence.model.TfidfVector t")
    long countDistinctCodeSnippets();
}