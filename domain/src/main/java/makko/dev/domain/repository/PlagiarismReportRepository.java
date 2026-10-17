package makko.dev.domain.repository;

import makko.dev.domain.entity.PlagiarismReport;
import java.util.List;
import java.util.Optional;

public interface PlagiarismReportRepository {
    Optional<PlagiarismReport> findById(Integer plagiarismReportsId);
    List<PlagiarismReport> findAll();
    List<PlagiarismReport> findByAssignmentId(String assignmentId);
    List<PlagiarismReport> findByGeneratedById(Integer generatedById);
    List<PlagiarismReport> findRecent(int limit);
    PlagiarismReport save(PlagiarismReport report);
    PlagiarismReport update(PlagiarismReport report);
    void deleteById(Integer plagiarismReportsId);
    long count();
}