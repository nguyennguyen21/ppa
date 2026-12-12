package makko.dev.domain.repository;

import makko.dev.domain.entity.InternetSearchJob;
import makko.dev.domain.enums.InternetSearchStatus;

import java.util.List;
import java.util.Optional;

/**
 * Cang doc/ghi cho bang {@code internet_search_jobs}.
 */
public interface InternetSearchJobRepository {

    InternetSearchJob save(InternetSearchJob job);

    InternetSearchJob update(InternetSearchJob job);

    Optional<InternetSearchJob> findById(Long id);

    List<InternetSearchJob> findBySnippetId(Integer snippetId);

    List<InternetSearchJob> findByAssignmentId(String assignmentId);

    List<InternetSearchJob> findByStatus(InternetSearchStatus status);

    /** Cac job moi nhat, moi nhat truoc. */
    List<InternetSearchJob> findRecent(int limit);

    long countByStatus(InternetSearchStatus status);

    void deleteById(Long id);
}
