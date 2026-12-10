package makko.dev.infrastructure.persistence.repository;

import makko.dev.domain.enums.InternetSearchStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface InternetSearchJobJpaRepository
        extends JpaRepository<makko.dev.infrastructure.persistence.model.InternetSearchJob, Long> {

    List<makko.dev.infrastructure.persistence.model.InternetSearchJob> findBySnippet_CodeId(Integer snippetId);

    List<makko.dev.infrastructure.persistence.model.InternetSearchJob> findByAssignmentId(String assignmentId);

    List<makko.dev.infrastructure.persistence.model.InternetSearchJob> findByStatus(InternetSearchStatus status);

    Page<makko.dev.infrastructure.persistence.model.InternetSearchJob> findAllByOrderByCreatedAtDesc(Pageable pageable);

    long countByStatus(InternetSearchStatus status);
}
