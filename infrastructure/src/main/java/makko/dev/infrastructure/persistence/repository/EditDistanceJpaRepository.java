package makko.dev.infrastructure.persistence.repository;

import makko.dev.domain.enums.EditMatchType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import java.util.List;
import java.util.Optional;

@Repository
public interface EditDistanceJpaRepository extends JpaRepository<makko.dev.infrastructure.persistence.model.EditDistance, Integer> {
    List<makko.dev.infrastructure.persistence.model.EditDistance> findByFirstSnippet_CodeId(Integer id);
    List<makko.dev.infrastructure.persistence.model.EditDistance> findBySecondSnippet_CodeId(Integer id);
    List<makko.dev.infrastructure.persistence.model.EditDistance> findByMatchType(EditMatchType t);

    @Query("SELECT e FROM makko.dev.infrastructure.persistence.model.EditDistance e WHERE e.firstSnippet.codeId = :f AND e.secondSnippet.codeId = :s")
    Optional<makko.dev.infrastructure.persistence.model.EditDistance> findBySnippetPair(@Param("f") Integer f, @Param("s") Integer s);

    void deleteByFirstSnippet_CodeIdOrSecondSnippet_CodeId(Integer id1, Integer id2);
}