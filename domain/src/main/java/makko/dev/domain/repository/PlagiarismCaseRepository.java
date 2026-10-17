package makko.dev.domain.repository;

import makko.dev.domain.entity.PlagiarismCase;
import makko.dev.domain.enums.CaseStatus;
import makko.dev.domain.enums.CaseType;
import makko.dev.domain.enums.Severity;
import java.util.List;
import java.util.Optional;

public interface PlagiarismCaseRepository {
    Optional<PlagiarismCase> findById(Integer caseId);
    List<PlagiarismCase> findByReportId(Integer reportId);
    List<PlagiarismCase> findByMatchId(Integer matchId);
    List<PlagiarismCase> findByCaseType(CaseType caseType);
    List<PlagiarismCase> findByStatus(CaseStatus status);
    List<PlagiarismCase> findBySeverity(Severity severity);
    List<PlagiarismCase> findByAssignedToId(Integer assignedToId);
    List<PlagiarismCase> findOpenCases();
    PlagiarismCase save(PlagiarismCase plagiarismCase);
    PlagiarismCase update(PlagiarismCase plagiarismCase);
    void deleteById(Integer caseId);
    long countByStatus(CaseStatus status);
}