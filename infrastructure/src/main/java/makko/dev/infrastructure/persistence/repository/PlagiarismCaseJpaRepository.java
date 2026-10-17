package makko.dev.infrastructure.persistence.repository;

import makko.dev.domain.enums.CaseStatus;
import makko.dev.domain.enums.CaseType;
import makko.dev.domain.enums.Severity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.List;

@Repository
public interface PlagiarismCaseJpaRepository extends JpaRepository<makko.dev.infrastructure.persistence.model.PlagiarismCase, Integer> {
    List<makko.dev.infrastructure.persistence.model.PlagiarismCase> findByReport_PlagiarismReportsId(Integer id);
    List<makko.dev.infrastructure.persistence.model.PlagiarismCase> findByPlagiarismMatch_PlagiarismMatchesId(Integer id);
    List<makko.dev.infrastructure.persistence.model.PlagiarismCase> findByCaseType(CaseType t);
    List<makko.dev.infrastructure.persistence.model.PlagiarismCase> findByStatus(CaseStatus s);
    List<makko.dev.infrastructure.persistence.model.PlagiarismCase> findBySeverity(Severity s);
    List<makko.dev.infrastructure.persistence.model.PlagiarismCase> findByAssignedTo_ActorId(Integer id);
    long countByStatus(CaseStatus s);
}