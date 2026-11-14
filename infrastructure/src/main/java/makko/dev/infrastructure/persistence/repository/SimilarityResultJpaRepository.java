package makko.dev.infrastructure.persistence.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import makko.dev.domain.enums.MethodType;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

@Repository
public interface SimilarityResultJpaRepository extends JpaRepository<makko.dev.infrastructure.persistence.model.SimilarityResult, Integer> {
    List<makko.dev.infrastructure.persistence.model.SimilarityResult> findByFirstSnippet_CodeId(Integer id);
    List<makko.dev.infrastructure.persistence.model.SimilarityResult> findBySecondSnippet_CodeId(Integer id);

    @Query("SELECT r FROM makko.dev.infrastructure.persistence.model.SimilarityResult r WHERE r.firstSnippet.codeId = :f AND r.secondSnippet.codeId = :s")
    List<makko.dev.infrastructure.persistence.model.SimilarityResult> findBySnippetPair(@Param("f") Integer f, @Param("s") Integer s);

    @Query("SELECT r FROM makko.dev.infrastructure.persistence.model.SimilarityResult r WHERE r.firstSnippet.codeId = :f AND r.secondSnippet.codeId = :s AND r.methodType = :m")
    Optional<makko.dev.infrastructure.persistence.model.SimilarityResult> findBySnippetPairAndMethod(@Param("f") Integer f, @Param("s") Integer s, @Param("m") MethodType m);

    @Query("SELECT DISTINCT r FROM makko.dev.infrastructure.persistence.model.SimilarityResult r "
            + "JOIN FETCH r.firstSnippet f JOIN FETCH r.secondSnippet s "
            + "WHERE f.assignmentId = :assignmentId OR s.assignmentId = :assignmentId")
    List<makko.dev.infrastructure.persistence.model.SimilarityResult> findByAssignmentId(
            @Param("assignmentId") String assignmentId);

    List<makko.dev.infrastructure.persistence.model.SimilarityResult> findByMethodType(MethodType method);
    List<makko.dev.infrastructure.persistence.model.SimilarityResult> findBySimScoreGreaterThan(BigDecimal min);
    List<makko.dev.infrastructure.persistence.model.SimilarityResult> findByThresholdPassed(Boolean p);

    @Query("SELECT r FROM makko.dev.infrastructure.persistence.model.SimilarityResult r ORDER BY r.simScore DESC")
    Page<makko.dev.infrastructure.persistence.model.SimilarityResult> findTopBySimScore(Pageable pageable);

    void deleteByFirstSnippet_CodeIdOrSecondSnippet_CodeId(Integer id1, Integer id2);
}