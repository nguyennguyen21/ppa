package makko.dev.infrastructure.persistence.repository;

import makko.dev.domain.enums.AlgorithmUsed;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import java.util.List;
import java.util.Optional;

@Repository
public interface StscIlcsResultJpaRepository extends JpaRepository<makko.dev.infrastructure.persistence.model.StscIlcsResult, Integer> {
    List<makko.dev.infrastructure.persistence.model.StscIlcsResult> findByFirstSnippet_CodeId(Integer id);
    List<makko.dev.infrastructure.persistence.model.StscIlcsResult> findBySecondSnippet_CodeId(Integer id);

    @Query("SELECT r FROM makko.dev.infrastructure.persistence.model.StscIlcsResult r WHERE r.firstSnippet.codeId = :f AND r.secondSnippet.codeId = :s")
    List<makko.dev.infrastructure.persistence.model.StscIlcsResult> findBySnippetPair(@Param("f") Integer f, @Param("s") Integer s);

    @Query("SELECT r FROM makko.dev.infrastructure.persistence.model.StscIlcsResult r WHERE r.firstSnippet.codeId = :f AND r.secondSnippet.codeId = :s AND r.algorithmUsed = :a")
    Optional<makko.dev.infrastructure.persistence.model.StscIlcsResult> findBySnippetPairAndAlgorithm(@Param("f") Integer f, @Param("s") Integer s, @Param("a") AlgorithmUsed a);

    void deleteByFirstSnippet_CodeIdOrSecondSnippet_CodeId(Integer id1, Integer id2);
}