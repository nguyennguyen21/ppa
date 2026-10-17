package makko.dev.infrastructure.persistence.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;
import java.util.List;

@Repository
public interface PlagiarismReportJpaRepository extends JpaRepository<makko.dev.infrastructure.persistence.model.PlagiarismReport, Integer> {
    List<makko.dev.infrastructure.persistence.model.PlagiarismReport> findByAssignmentId(String id);
    List<makko.dev.infrastructure.persistence.model.PlagiarismReport> findByGeneratedBy_ActorId(Integer id);

    @Query("SELECT r FROM makko.dev.infrastructure.persistence.model.PlagiarismReport r ORDER BY r.createdAt DESC")
    Page<makko.dev.infrastructure.persistence.model.PlagiarismReport> findRecent(Pageable pageable);
}