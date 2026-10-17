package makko.dev.infrastructure.persistence.repository;

import makko.dev.domain.enums.MatchType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import java.math.BigDecimal;
import java.util.List;

@Repository
public interface MatchedSegmentJpaRepository extends JpaRepository<makko.dev.infrastructure.persistence.model.MatchedSegment, Integer> {
    List<makko.dev.infrastructure.persistence.model.MatchedSegment> findByFirstSnippet_CodeId(Integer id);
    List<makko.dev.infrastructure.persistence.model.MatchedSegment> findBySecondSnippet_CodeId(Integer id);

    @Query("SELECT m FROM makko.dev.infrastructure.persistence.model.MatchedSegment m WHERE m.firstSnippet.codeId = :f AND m.secondSnippet.codeId = :s")
    List<makko.dev.infrastructure.persistence.model.MatchedSegment> findBySnippetPair(@Param("f") Integer f, @Param("s") Integer s);

    List<makko.dev.infrastructure.persistence.model.MatchedSegment> findByMatchType(MatchType t);
    List<makko.dev.infrastructure.persistence.model.MatchedSegment> findBySimilarityScoreGreaterThan(BigDecimal min);
    List<makko.dev.infrastructure.persistence.model.MatchedSegment> findByIsConfirmed(Boolean c);
    List<makko.dev.infrastructure.persistence.model.MatchedSegment> findByConfirmedBy_ActorId(Integer id);
    void deleteByFirstSnippet_CodeIdOrSecondSnippet_CodeId(Integer id1, Integer id2);
}