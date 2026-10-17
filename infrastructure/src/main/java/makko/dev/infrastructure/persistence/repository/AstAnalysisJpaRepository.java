package makko.dev.infrastructure.persistence.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import java.util.List;
import java.util.Optional;

@Repository
public interface AstAnalysisJpaRepository extends JpaRepository<makko.dev.infrastructure.persistence.model.AstAnalysis, Integer> {
    List<makko.dev.infrastructure.persistence.model.AstAnalysis> findByCodeSnippet_CodeId(Integer codeSnippetId);
    Optional<makko.dev.infrastructure.persistence.model.AstAnalysis> findByAstHash(String astHash);
    List<makko.dev.infrastructure.persistence.model.AstAnalysis> findByIsValid(Boolean isValid);

    @Query("SELECT a FROM makko.dev.infrastructure.persistence.model.AstAnalysis a WHERE a.codeSnippet.codeId = :id ORDER BY a.createdAt DESC LIMIT 1")
    Optional<makko.dev.infrastructure.persistence.model.AstAnalysis> findLatestByCodeSnippetId(@Param("id") Integer id);

    void deleteByCodeSnippet_CodeId(Integer codeSnippetId);
}