package makko.dev.infrastructure.persistence.repository;

import makko.dev.domain.enums.TokenType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import java.util.List;

@Repository
public interface CodeSnippetTokenJpaRepository extends JpaRepository<makko.dev.infrastructure.persistence.model.CodeSnippetToken, Integer> {
    List<makko.dev.infrastructure.persistence.model.CodeSnippetToken> findByCodeSnippet_CodeId(Integer codeSnippetId);
    List<makko.dev.infrastructure.persistence.model.CodeSnippetToken> findByCodeSnippet_CodeIdOrderByTokenPosition(Integer codeSnippetId);
    List<makko.dev.infrastructure.persistence.model.CodeSnippetToken> findByCodeSnippet_CodeIdAndTokenType(Integer codeSnippetId, TokenType type);
    List<makko.dev.infrastructure.persistence.model.CodeSnippetToken> findByCodeSnippet_CodeIdAndTokenData(Integer codeSnippetId, String tokenData);
    void deleteByCodeSnippet_CodeId(Integer codeSnippetId);
    long countByCodeSnippet_CodeId(Integer codeSnippetId);

    @Query("SELECT COUNT(DISTINCT t.tokenData) FROM makko.dev.infrastructure.persistence.model.CodeSnippetToken t WHERE t.codeSnippet.codeId = :id")
    long countDistinctDataByCodeSnippetId(@Param("id") Integer id);

    @Query("SELECT AVG(LENGTH(t.tokenData)) FROM makko.dev.infrastructure.persistence.model.CodeSnippetToken t WHERE t.codeSnippet.codeId = :id AND t.tokenType = :type")
    Double averageLengthByCodeSnippetIdAndType(@Param("id") Integer id, @Param("type") TokenType type);

    @Query("SELECT MAX(t.tokenVersion) FROM CodeSnippetToken t WHERE t.codeSnippet.codeId = :codeId")
    Integer findMaxTokenVersionByCodeSnippetId(@Param("codeId") Integer codeId);


}