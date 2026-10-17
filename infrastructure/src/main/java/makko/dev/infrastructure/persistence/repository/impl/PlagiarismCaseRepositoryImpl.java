package makko.dev.infrastructure.persistence.repository.impl;

import makko.dev.domain.entity.PlagiarismCase;
import makko.dev.domain.enums.CaseStatus;
import makko.dev.domain.enums.CaseType;
import makko.dev.domain.enums.Severity;
import makko.dev.domain.repository.PlagiarismCaseRepository;
import makko.dev.infrastructure.persistence.mapper.PlagiarismCaseMapper;
import makko.dev.infrastructure.persistence.repository.PlagiarismCaseJpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public class PlagiarismCaseRepositoryImpl implements PlagiarismCaseRepository {

    private final PlagiarismCaseJpaRepository jpa;
    private final PlagiarismCaseMapper mapper;

    public PlagiarismCaseRepositoryImpl(PlagiarismCaseJpaRepository jpa, PlagiarismCaseMapper mapper) {
        this.jpa = jpa;
        this.mapper = mapper;
    }

    @Override
    public Optional<PlagiarismCase> findById(Integer id) {
        return jpa.findById(id).map(mapper::toDomain);
    }

    @Override
    public PlagiarismCase save(PlagiarismCase d) {
        return mapper.toDomain(jpa.save(mapper.toEntity(d)));
    }

    @Override
    public PlagiarismCase update(PlagiarismCase d) {
        return mapper.toDomain(jpa.save(mapper.toEntity(d)));
    }

    @Override
    public void deleteById(Integer id) {
        jpa.deleteById(id);
    }

    @Override
    public List<PlagiarismCase> findByReportId(Integer id) {
        return mapper.toDomainList(jpa.findByReport_PlagiarismReportsId(id));
    }

    @Override
    public List<PlagiarismCase> findByMatchId(Integer id) {
        return mapper.toDomainList(jpa.findByPlagiarismMatch_PlagiarismMatchesId(id));
    }

    @Override
    public List<PlagiarismCase> findByCaseType(CaseType t) {
        return mapper.toDomainList(jpa.findByCaseType(t));
    }

    @Override
    public List<PlagiarismCase> findByStatus(CaseStatus s) {
        return mapper.toDomainList(jpa.findByStatus(s));
    }

    @Override
    public List<PlagiarismCase> findBySeverity(Severity s) {
        return mapper.toDomainList(jpa.findBySeverity(s));
    }

    @Override
    public List<PlagiarismCase> findByAssignedToId(Integer assignedToId) {
        return mapper.toDomainList(jpa.findByAssignedTo_ActorId(assignedToId));
    }

    @Override
    public List<PlagiarismCase> findOpenCases() {
        return mapper.toDomainList(jpa.findByStatus(CaseStatus.open));
    }

    @Override
    public long countByStatus(CaseStatus s) {
        return jpa.countByStatus(s);
    }
}