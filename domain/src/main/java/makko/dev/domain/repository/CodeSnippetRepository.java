package makko.dev.domain.repository;

import makko.dev.domain.entity.CodeSnippet;
import makko.dev.domain.enums.SnippetStatus;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface CodeSnippetRepository {
    Optional<CodeSnippet> findById(Integer codeId);
    List<CodeSnippet> findAll();
    List<CodeSnippet> findAll(int limit, int offset);
    CodeSnippet save(CodeSnippet snippet);
    CodeSnippet update(CodeSnippet snippet);
    void deleteById(Integer codeId);

    List<CodeSnippet> findByStatus(SnippetStatus status);
    List<CodeSnippet> findByStatus(SnippetStatus status, int limit, int offset);
    List<CodeSnippet> findByLanguage(String language);
    List<CodeSnippet> findByLanguageAndStatus(String language, SnippetStatus status);
    List<CodeSnippet> findByAssignmentId(String assignmentId);
    List<CodeSnippet> findBySubmissionBatch(String batch);
    List<CodeSnippet> findByBatchAndStatusAndLanguage(String batch, SnippetStatus status, String language);
    Optional<CodeSnippet> findByDigest(String digest);
    List<CodeSnippet> findByActorId(Integer actorId);
    List<CodeSnippet> findByUpdatedAfter(LocalDateTime timestamp);
    List<CodeSnippet> findProcessedUpdatedBefore(LocalDateTime timestamp);

    long count();
    long countByStatus(SnippetStatus status);
    boolean existsByDigest(String digest);

    /** So snippet co nhan human/ai (khong tinh unknown/null). */
    long countLabeled();

    /**
     * Tat ca snippet kem actor duoc fetch join. Dung cho export dataset: mapper
     * can doc actorType trong session (findAll() thuong map ngoai transaction
     * nen actor la proxy detached).
     */
    List<CodeSnippet> findAllWithActor();

    /** Id cac snippet da xu ly nhung chua co ket qua phan loai human/AI. */
    java.util.List<Integer> findIdsWithoutOriginClassification(SnippetStatus status);

    List<CodeSnippet> findByAssignmentIdAndStatus(String assignmentId, SnippetStatus snippetStatus);

    /**
     * Snippet theo tien to ten file + trang thai.
     * Dung de lay thu vien code AI tham chieu (ten file bat dau bang "AI_").
     */
    List<CodeSnippet> findByFileNameStartingWithAndStatus(String fileNamePrefix, SnippetStatus snippetStatus);
}