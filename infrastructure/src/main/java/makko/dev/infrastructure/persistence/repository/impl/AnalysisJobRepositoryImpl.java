package makko.dev.infrastructure.persistence.repository.impl;

import makko.dev.domain.entity.AnalysisJob;
import makko.dev.domain.enums.AnalysisJobStatus;
import makko.dev.domain.repository.AnalysisJobRepository;
import makko.dev.infrastructure.persistence.mapper.AnalysisJobMapper;
import makko.dev.infrastructure.persistence.repository.AnalysisJobJpaRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public class AnalysisJobRepositoryImpl implements AnalysisJobRepository {

    private final AnalysisJobJpaRepository jpa;
    private final AnalysisJobMapper mapper;

    public AnalysisJobRepositoryImpl(AnalysisJobJpaRepository jpa, AnalysisJobMapper mapper) {
        this.jpa = jpa;
        this.mapper = mapper;
    }

    @Override
    @Transactional
    public AnalysisJob save(AnalysisJob job) {
        return mapper.toDomain(jpa.save(mapper.toEntity(job)));
    }

    @Override
    @Transactional
    public AnalysisJob update(AnalysisJob job) {
        return mapper.toDomain(jpa.save(mapper.toEntity(job)));
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<AnalysisJob> findById(String jobId) {
        return jpa.findById(jobId).map(mapper::toDomain);
    }

    @Override
    @Transactional(readOnly = true)
    public List<AnalysisJob> findQueued(int limit) {
        return mapper.toDomainList(
                jpa.findByStatusOrderByCreatedAtAsc(
                        AnalysisJobStatus.QUEUED,
                        PageRequest.of(0, Math.max(limit, 1))
                )
        );
    }

    @Override
    @Transactional(readOnly = true)
    public List<AnalysisJob> findRecent(int limit) {
        return mapper.toDomainList(
                jpa.findAllByOrderByCreatedAtDesc(PageRequest.of(0, Math.max(limit, 1)))
        );
    }

    @Override
    @Transactional(readOnly = true)
    public List<AnalysisJob> findRunningStartedBefore(LocalDateTime before) {
        return mapper.toDomainList(
                jpa.findByStatusAndStartedAtBefore(AnalysisJobStatus.RUNNING, before)
        );
    }

    @Override
    @Transactional
    public boolean claimQueued(String jobId, LocalDateTime startedAt) {
        if (jobId == null || startedAt == null) {
            return false;
        }
        return jpa.claimQueued(jobId, startedAt,
                AnalysisJobStatus.RUNNING, AnalysisJobStatus.QUEUED) == 1;
    }

    @Override
    @Transactional(readOnly = true)
    public long countByStatus(AnalysisJobStatus status) {
        return jpa.countByStatus(status);
    }
}
