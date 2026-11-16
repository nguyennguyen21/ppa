package makko.dev.infrastructure.persistence.repository.impl;

import makko.dev.domain.entity.CodeSnippet;
import makko.dev.domain.enums.SnippetStatus;
import makko.dev.domain.repository.CodeSnippetRepository;
import makko.dev.infrastructure.persistence.mapper.CodeSnippetMapper;
import makko.dev.infrastructure.persistence.repository.CodeSnippetJpaRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public class  CodeSnippetRepositoryImpl implements CodeSnippetRepository {
    private final CodeSnippetJpaRepository jpa;
    private final CodeSnippetMapper mapper;

    public CodeSnippetRepositoryImpl(CodeSnippetJpaRepository jpa, CodeSnippetMapper mapper) {
        this.jpa = jpa;
        this.mapper = mapper;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<CodeSnippet> findById(Integer id) {
        // mapping trong transaction de actor/language proxy duoc khoi tao dung
        return jpa.findById(id).map(mapper::toDomain);
    }
    @Override public List<CodeSnippet> findAll() { return mapper.toDomainList(jpa.findAll()); }
    @Override
    @Transactional(readOnly = true)
    public List<CodeSnippet> findAllWithActor() { return mapper.toDomainList(jpa.findAllWithActor()); }
    @Override public List<CodeSnippet> findAll(int limit, int offset) {
        int page = limit > 0 ? offset / limit : 0;
        return mapper.toDomainList(jpa.findAll(PageRequest.of(page, Math.max(limit, 1))).getContent());
    }
    @Override public CodeSnippet save(CodeSnippet d) { return mapper.toDomain(jpa.save(mapper.toEntity(d))); }
    @Override public CodeSnippet update(CodeSnippet d) { return mapper.toDomain(jpa.save(mapper.toEntity(d))); }
    @Override public void deleteById(Integer id) { jpa.deleteById(id); }
    @Override public List<CodeSnippet> findByStatus(SnippetStatus s) { return mapper.toDomainList(jpa.findWithActorByStatus(s)); }
    @Override public List<CodeSnippet> findByStatus(SnippetStatus s, int limit, int offset) {
        int page = limit > 0 ? offset / limit : 0;
        return mapper.toDomainList(jpa.findWithActorByStatus(s, PageRequest.of(page, Math.max(limit, 1))).getContent());
    }
    @Override public List<CodeSnippet> findByLanguage(String l) { return mapper.toDomainList(jpa.findByLanguage(l)); }
    @Override public List<CodeSnippet> findByLanguageAndStatus(String l, SnippetStatus s) { return mapper.toDomainList(jpa.findByLanguageAndStatus(l, s)); }
    @Override public List<CodeSnippet> findByAssignmentId(String a) { return mapper.toDomainList(jpa.findByAssignmentId(a)); }
    @Override public List<CodeSnippet> findBySubmissionBatch(String b) { return mapper.toDomainList(jpa.findBySubmissionBatch(b)); }
    @Override public List<CodeSnippet> findByBatchAndStatusAndLanguage(String b, SnippetStatus s, String l) { return mapper.toDomainList(jpa.findBySubmissionBatchAndStatusAndLanguage(b, s, l)); }
    @Override public Optional<CodeSnippet> findByDigest(String d) { return jpa.findByDigest(d).map(mapper::toDomain); }
    @Override public List<CodeSnippet> findByActorId(Integer id) { return mapper.toDomainList(jpa.findByActor_ActorId(id)); }
    @Override public List<CodeSnippet> findByUpdatedAfter(LocalDateTime ts) { return mapper.toDomainList(jpa.findByUpdatedAfter(ts)); }
    @Override public List<CodeSnippet> findProcessedUpdatedBefore(LocalDateTime ts) { return mapper.toDomainList(jpa.findProcessedUpdatedBefore(SnippetStatus.processed, ts)); }
    @Override public long count() { return jpa.count(); }
    @Override public long countByStatus(SnippetStatus s) { return jpa.countByStatus(s); }
    @Override public boolean existsByDigest(String d) { return jpa.existsByDigest(d); }

    @Override public long countLabeled() {
        return jpa.countLabeled(makko.dev.domain.enums.ActorType.unknown);
    }

    @Override public List<Integer> findIdsWithoutOriginClassification(SnippetStatus status) {
        return jpa.findIdsWithoutOriginClassification(status);
    }

    public List<CodeSnippet> findByAssignmentIdAndStatus(
            String assignmentId,
            SnippetStatus snippetStatus
    ) {
        return mapper.toDomainList(
                jpa.findByAssignmentIdAndStatus(assignmentId, snippetStatus)
        );
    }

    @Override
    public List<CodeSnippet> findByFileNameStartingWithAndStatus(
            String fileNamePrefix,
            SnippetStatus snippetStatus
    ) {
        return mapper.toDomainList(
                jpa.findByFileNameStartingWithAndStatus(fileNamePrefix, snippetStatus)
        );
    }
}