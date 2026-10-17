package makko.dev.domain.repository;

import makko.dev.domain.entity.CodeSnippetArchive;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface CodeSnippetArchiveRepository {
    Optional<CodeSnippetArchive> findByCodeId(Integer codeId);
    List<CodeSnippetArchive> findAll();
    List<CodeSnippetArchive> findByLanguage(String language);
    List<CodeSnippetArchive> findByAssignmentId(String assignmentId);
    List<CodeSnippetArchive> findByArchivedBetween(LocalDateTime start, LocalDateTime end);
    CodeSnippetArchive save(CodeSnippetArchive archive);
    List<CodeSnippetArchive> saveAll(List<CodeSnippetArchive> archives);
    void deleteByCodeId(Integer codeId);
    long count();
}