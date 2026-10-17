package makko.dev.infrastructure.persistence.repository.impl;

import makko.dev.domain.entity.PlagiarismReport;
import makko.dev.domain.repository.PlagiarismReportRepository;
import makko.dev.infrastructure.persistence.mapper.PlagiarismReportMapper;
import makko.dev.infrastructure.persistence.repository.PlagiarismReportJpaRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public class PlagiarismReportRepositoryImpl implements PlagiarismReportRepository {

    private final PlagiarismReportJpaRepository jpa;
    private final PlagiarismReportMapper mapper;

    public PlagiarismReportRepositoryImpl(PlagiarismReportJpaRepository jpa, PlagiarismReportMapper mapper) {
        this.jpa = jpa;
        this.mapper = mapper;
    }

    @Override
    public Optional<PlagiarismReport> findById(Integer id) {
        return jpa.findById(id).map(mapper::toDomain);
    }

    @Override
    public List<PlagiarismReport> findAll() {
        return mapper.toDomainList(jpa.findAll());
    }

    @Override
    public PlagiarismReport save(PlagiarismReport d) {
        return mapper.toDomain(jpa.save(mapper.toEntity(d)));
    }

    @Override
    public PlagiarismReport update(PlagiarismReport d) {
        return mapper.toDomain(jpa.save(mapper.toEntity(d)));
    }

    @Override
    public void deleteById(Integer id) {
        jpa.deleteById(id);
    }

    @Override
    public List<PlagiarismReport> findByAssignmentId(String id) {
        return mapper.toDomainList(jpa.findByAssignmentId(id));
    }

    @Override
    public List<PlagiarismReport> findByGeneratedById(Integer generatedById) {
        return mapper.toDomainList(jpa.findByGeneratedBy_ActorId(generatedById));
    }

    @Override
    public List<PlagiarismReport> findRecent(int limit) {
        return mapper.toDomainList(jpa.findRecent(PageRequest.of(0, Math.max(limit, 1))).getContent());
    }

    @Override
    public long count() {
        return jpa.count();
    }
}