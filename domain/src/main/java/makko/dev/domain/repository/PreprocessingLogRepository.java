package makko.dev.domain.repository;

import makko.dev.domain.entity.PreprocessingLog;
import java.util.List;
import java.util.Optional;

public interface PreprocessingLogRepository {
    Optional<PreprocessingLog> findById(Integer logId);
    List<PreprocessingLog> findByCodeSnippetId(Integer codeSnippetId);
    Optional<PreprocessingLog> findLatestByCodeSnippetId(Integer codeSnippetId);
    PreprocessingLog save(PreprocessingLog log);
    void deleteById(Integer logId);
    void deleteByCodeSnippetId(Integer codeSnippetId);
}