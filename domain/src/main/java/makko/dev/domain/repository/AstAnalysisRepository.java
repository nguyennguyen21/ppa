package makko.dev.domain.repository;

import makko.dev.domain.entity.AstAnalysis;
import java.util.List;
import java.util.Optional;

public interface AstAnalysisRepository {
    Optional<AstAnalysis> findById(Integer astId);
    List<AstAnalysis> findByCodeSnippetId(Integer codeSnippetId);
    Optional<AstAnalysis> findLatestByCodeSnippetId(Integer codeSnippetId);
    Optional<AstAnalysis> findByAstHash(String astHash);
    List<AstAnalysis> findByIsValid(Boolean isValid);
    AstAnalysis save(AstAnalysis analysis);
    AstAnalysis update(AstAnalysis analysis);
    void deleteById(Integer astId);
    void deleteByCodeSnippetId(Integer codeSnippetId);
}