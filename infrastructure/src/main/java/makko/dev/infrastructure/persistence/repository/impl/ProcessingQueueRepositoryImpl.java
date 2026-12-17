package makko.dev.infrastructure.persistence.repository.impl;

import makko.dev.domain.entity.ProcessingQueue;
import makko.dev.domain.enums.QueueStatus;
import makko.dev.domain.repository.ProcessingQueueRepository;
import makko.dev.infrastructure.persistence.mapper.ProcessingQueueMapper;
import makko.dev.infrastructure.persistence.repository.ProcessingQueueJpaRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public class ProcessingQueueRepositoryImpl implements ProcessingQueueRepository {

    private final ProcessingQueueJpaRepository jpa;
    private final ProcessingQueueMapper mapper;

    public ProcessingQueueRepositoryImpl(ProcessingQueueJpaRepository jpa, ProcessingQueueMapper mapper) {
        this.jpa = jpa;
        this.mapper = mapper;
    }

    @Override
    public Optional<ProcessingQueue> findById(Integer id) {
        return jpa.findById(id).map(mapper::toDomain);
    }

    @Override
    public ProcessingQueue save(ProcessingQueue d) {
        return mapper.toDomain(jpa.save(mapper.toEntity(d)));
    }

    @Override
    public ProcessingQueue update(ProcessingQueue d) {
        return mapper.toDomain(jpa.save(mapper.toEntity(d)));
    }

    @Override
    public void deleteById(Integer id) {
        jpa.deleteById(id);
    }

    @Override
    public Optional<ProcessingQueue> findByCodeSnippetId(Integer id) {
        return jpa.findByCodeSnippet_CodeId(id).map(mapper::toDomain);
    }

    @Override
    public List<ProcessingQueue> findByStatus(QueueStatus s) {
        return mapper.toDomainList(jpa.findByStatus(s));
    }

    @Override
    public List<ProcessingQueue> findQueuedOrderByPriority(int limit) {
        return mapper.toDomainList(jpa.findQueuedOrderByPriority(QueueStatus.queued, PageRequest.of(0, Math.max(limit, 1))).getContent());
    }

    @Override
    public List<ProcessingQueue> findByAssignedTo(String a) {
        return mapper.toDomainList(jpa.findByAssignedTo(a));
    }

    @Override
    public List<ProcessingQueue> findStuck(LocalDateTime t) {
        return mapper.toDomainList(jpa.findStuck(QueueStatus.processing, t));
    }

    @Override
    @Transactional
    public void deleteByCodeSnippetId(Integer id) {
        jpa.deleteByCodeSnippet_CodeId(id);
    }

    @Override
    @Transactional
    public void deleteCompletedBefore(LocalDateTime timestamp) {
        jpa.deleteByStatusAndFinishedAtBefore(QueueStatus.completed, timestamp);
    }

    @Override
    public long countByStatus(QueueStatus s) {
        return jpa.countByStatus(s);
    }

    @Override
    public long countQueued() {
        return jpa.countByStatus(QueueStatus.queued);
    }

    @Override
    @Transactional
    public boolean claimForProcessing(Integer codeSnippetId, String owner,
                                      LocalDateTime now, LocalDateTime staleBefore) {
        return jpa.claimForProcessing(codeSnippetId, owner, now, staleBefore) == 1;
    }

    @Override
    public List<Integer> findProcessingCodeIds(LocalDateTime staleBefore) {
        return jpa.findProcessingCodeIds(staleBefore);
    }

    @Override
    @Transactional
    public void releaseProcessingClaim(Integer codeSnippetId) {
        jpa.releaseProcessingClaim(codeSnippetId, LocalDateTime.now());
    }
}