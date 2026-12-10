package makko.dev.infrastructure.persistence.repository.impl;

import makko.dev.domain.entity.InternetSearchJob;
import makko.dev.domain.enums.InternetSearchStatus;
import makko.dev.domain.repository.InternetSearchJobRepository;
import makko.dev.infrastructure.persistence.mapper.InternetSearchJobMapper;
import makko.dev.infrastructure.persistence.repository.InternetSearchJobJpaRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public class InternetSearchJobRepositoryImpl implements InternetSearchJobRepository {

    private final InternetSearchJobJpaRepository jpa;
    private final InternetSearchJobMapper mapper;

    public InternetSearchJobRepositoryImpl(InternetSearchJobJpaRepository jpa,
                                           InternetSearchJobMapper mapper) {
        this.jpa = jpa;
        this.mapper = mapper;
    }

    @Override public InternetSearchJob save(InternetSearchJob job) { return mapper.toDomain(jpa.save(mapper.toEntity(job))); }
    @Override public InternetSearchJob update(InternetSearchJob job) { return mapper.toDomain(jpa.save(mapper.toEntity(job))); }
    @Override public Optional<InternetSearchJob> findById(Long id) { return jpa.findById(id).map(mapper::toDomain); }
    @Override public List<InternetSearchJob> findBySnippetId(Integer snippetId) { return mapper.toDomainList(jpa.findBySnippet_CodeId(snippetId)); }
    @Override public List<InternetSearchJob> findByAssignmentId(String assignmentId) { return mapper.toDomainList(jpa.findByAssignmentId(assignmentId)); }
    @Override public List<InternetSearchJob> findByStatus(InternetSearchStatus status) { return mapper.toDomainList(jpa.findByStatus(status)); }
    @Override public List<InternetSearchJob> findRecent(int limit) { return mapper.toDomainList(jpa.findAllByOrderByCreatedAtDesc(PageRequest.of(0, limit)).getContent()); }
    @Override public long countByStatus(InternetSearchStatus status) { return jpa.countByStatus(status); }
    @Override public void deleteById(Long id) { jpa.deleteById(id); }
}
