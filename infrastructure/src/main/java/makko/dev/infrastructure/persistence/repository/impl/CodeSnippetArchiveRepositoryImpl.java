package makko.dev.infrastructure.persistence.repository.impl;

import makko.dev.domain.entity.CodeSnippetArchive;
import makko.dev.domain.repository.CodeSnippetArchiveRepository;
import makko.dev.infrastructure.persistence.mapper.CodeSnippetArchiveMapper;
import makko.dev.infrastructure.persistence.repository.CodeSnippetArchiveJpaRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

@Repository
public class CodeSnippetArchiveRepositoryImpl implements CodeSnippetArchiveRepository {

    private final CodeSnippetArchiveJpaRepository jpa;
    private final CodeSnippetArchiveMapper mapper;

    public CodeSnippetArchiveRepositoryImpl(CodeSnippetArchiveJpaRepository jpa, CodeSnippetArchiveMapper mapper) {
        this.jpa = jpa;
        this.mapper = mapper;
    }

    @Override
    public Optional<CodeSnippetArchive> findByCodeId(Integer codeId) {
        return jpa.findById(codeId).map(mapper::toDomain);
    }

    @Override
    public List<CodeSnippetArchive> findAll() {
        return mapper.toDomainList(jpa.findAll());
    }

    @Override
    public CodeSnippetArchive save(CodeSnippetArchive d) {
        return mapper.toDomain(jpa.save(mapper.toEntity(d)));
    }

    @Override
    @Transactional
    public List<CodeSnippetArchive> saveAll(List<CodeSnippetArchive> archives) {
        if (archives == null || archives.isEmpty()) {
            return List.of();
        }
        List<makko.dev.infrastructure.persistence.model.CodeSnippetArchive> jpaList =
                archives.stream()
                        .map(mapper::toEntity)
                        .collect(Collectors.toList());
        return mapper.toDomainList(jpa.saveAll(jpaList));
    }

    @Override
    @Transactional
    public void deleteByCodeId(Integer codeId) {
        jpa.deleteById(codeId);
    }

    @Override
    public List<CodeSnippetArchive> findByLanguage(String l) {
        return mapper.toDomainList(jpa.findByLanguage(l));
    }

    @Override
    public List<CodeSnippetArchive> findByAssignmentId(String a) {
        return mapper.toDomainList(jpa.findByAssignmentId(a));
    }

    @Override
    public List<CodeSnippetArchive> findByArchivedBetween(LocalDateTime s, LocalDateTime e) {
        return mapper.toDomainList(jpa.findByArchivedBetween(s, e));
    }

    @Override
    public long count() {
        return jpa.count();
    }
}