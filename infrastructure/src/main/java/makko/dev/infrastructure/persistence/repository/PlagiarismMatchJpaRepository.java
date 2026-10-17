package makko.dev.infrastructure.persistence.repository;

import makko.dev.domain.enums.Severity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

@Repository
public interface PlagiarismMatchJpaRepository extends JpaRepository<makko.dev.infrastructure.persistence.model.PlagiarismMatch, Integer> {
    List<makko.dev.infrastructure.persistence.model.PlagiarismMatch> findByFirstSnippet_CodeId(Integer id);
    List<makko.dev.infrastructure.persistence.model.PlagiarismMatch> findBySecondSnippet_CodeId(Integer id);
    List<makko.dev.infrastructure.persistence.model.PlagiarismMatch> findBySeverityLevel(Severity s);
    List<makko.dev.infrastructure.persistence.model.PlagiarismMatch> findByIsReviewed(Boolean r);
    List<makko.dev.infrastructure.persistence.model.PlagiarismMatch> findBySimilarityPercentageGreaterThan(BigDecimal m);
    List<makko.dev.infrastructure.persistence.model.PlagiarismMatch> findByReviewedBy_ActorId(Integer id);

    @Query("SELECT p FROM makko.dev.infrastructure.persistence.model.PlagiarismMatch p WHERE p.firstSnippet.codeId = :f AND p.secondSnippet.codeId = :s")
    Optional<makko.dev.infrastructure.persistence.model.PlagiarismMatch> findBySnippetPair(@Param("f") Integer f, @Param("s") Integer s);

    @Query("SELECT p FROM makko.dev.infrastructure.persistence.model.PlagiarismMatch p WHERE p.similarityPercentage >= :t")
    List<makko.dev.infrastructure.persistence.model.PlagiarismMatch> findSuspicious(@Param("t") BigDecimal t);

    void deleteByFirstSnippet_CodeIdOrSecondSnippet_CodeId(Integer id1, Integer id2);
    long countBySeverityLevel(Severity s);
    long countByIsReviewed(Boolean r);
}