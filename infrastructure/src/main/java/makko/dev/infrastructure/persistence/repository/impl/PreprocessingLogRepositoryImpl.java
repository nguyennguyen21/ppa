package makko.dev.infrastructure.persistence.repository.impl;

import makko.dev.domain.entity.PreprocessingLog;
import makko.dev.domain.repository.PreprocessingLogRepository;
import makko.dev.infrastructure.persistence.mapper.PreprocessingLogMapper;
import makko.dev.infrastructure.persistence.repository.PreprocessingLogJpaRepository;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Repository
public class PreprocessingLogRepositoryImpl implements PreprocessingLogRepository {
    private final PreprocessingLogJpaRepository jpa;
    private final PreprocessingLogMapper mapper;

    public PreprocessingLogRepositoryImpl(PreprocessingLogJpaRepository jpa, PreprocessingLogMapper mapper) {
        this.jpa = jpa;
        this.mapper = mapper;
    }

    @Override public Optional<PreprocessingLog> findById(Integer id) { return jpa.findById(id).map(mapper::toDomain); }
    @Override public List<PreprocessingLog> findByCodeSnippetId(Integer id) { return mapper.toDomainList(jpa.findByCodeSnippet_CodeId(id)); }
    @Override public Optional<PreprocessingLog> findLatestByCodeSnippetId(Integer id) { return jpa.findLatestByCodeSnippetId(id).map(mapper::toDomain); }
    @Override public PreprocessingLog save(PreprocessingLog d) { return mapper.toDomain(jpa.save(mapper.toEntity(d))); }
    @Override public void deleteById(Integer id) { jpa.deleteById(id); }
    @Override @Transactional public void deleteByCodeSnippetId(Integer id) { jpa.deleteByCodeSnippet_CodeId(id); }
}