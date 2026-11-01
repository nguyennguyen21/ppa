package makko.dev.domain.repository;

import makko.dev.domain.entity.CodeSnippetToken;
import makko.dev.domain.enums.TokenType;
import java.util.List;
import java.util.Optional;

public interface CodeSnippetTokenRepository {
    Optional<CodeSnippetToken> findById(Integer tokenId);
    List<CodeSnippetToken> findByCodeSnippetId(Integer codeSnippetId);
    List<CodeSnippetToken> findByCodeSnippetIdOrderByPosition(Integer codeSnippetId);
    List<CodeSnippetToken> findByCodeSnippetIdAndType(Integer codeSnippetId, TokenType type);
    List<CodeSnippetToken> findByCodeSnippetIdAndData(Integer codeSnippetId, String tokenData);
    CodeSnippetToken save(CodeSnippetToken token);
    List<CodeSnippetToken> saveAll(List<CodeSnippetToken> tokens);
    void deleteByCodeSnippetId(Integer codeSnippetId);
    void deleteById(Integer tokenId);
    long countByCodeSnippetId(Integer codeSnippetId);
    long countDistinctDataByCodeSnippetId(Integer codeSnippetId);
    double averageLengthByCodeSnippetIdAndType(Integer codeSnippetId, TokenType type);
    Integer findMaxTokenVersionByCodeSnippetId(Integer codeSnippetId);

}