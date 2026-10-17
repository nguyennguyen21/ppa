package makko.dev.infrastructure.persistence.repository.impl;

import makko.dev.domain.entity.StscIlcsResult;
import makko.dev.domain.enums.AlgorithmUsed;
import makko.dev.domain.repository.StscIlcsResultRepository;
import makko.dev.infrastructure.persistence.mapper.StscIlcsResultMapper;
import makko.dev.infrastructure.persistence.repository.StscIlcsResultJpaRepository;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Repository
public class StscIlcsResultRepositoryImpl implements StscIlcsResultRepository {
    private final StscIlcsResultJpaRepository jpa;
    private final StscIlcsResultMapper mapper;

    public StscIlcsResultRepositoryImpl(StscIlcsResultJpaRepository jpa, StscIlcsResultMapper mapper) {
        this.jpa = jpa;
        this.mapper = mapper;
    }

    @Override public Optional<StscIlcsResult> findById(Integer id) { return jpa.findById(id).map(mapper::toDomain); }
    @Override public List<StscIlcsResult> findByFirstSnippetId(Integer id) { return mapper.toDomainList(jpa.findByFirstSnippet_CodeId(id)); }
    @Override public List<StscIlcsResult> findBySecondSnippetId(Integer id) { return mapper.toDomainList(jpa.findBySecondSnippet_CodeId(id)); }
    @Override public List<StscIlcsResult> findBySnippetPair(Integer f, Integer s) { return mapper.toDomainList(jpa.findBySnippetPair(f, s)); }
    @Override public Optional<StscIlcsResult> findBySnippetPairAndAlgorithm(Integer f, Integer s, AlgorithmUsed a) { return jpa.findBySnippetPairAndAlgorithm(f, s, a).map(mapper::toDomain); }
    @Override public StscIlcsResult save(StscIlcsResult d) { return mapper.toDomain(jpa.save(mapper.toEntity(d))); }
    @Override public void deleteById(Integer id) { jpa.deleteById(id); }
    @Override @Transactional public void deleteBySnippetId(Integer id) { jpa.deleteByFirstSnippet_CodeIdOrSecondSnippet_CodeId(id, id); }
}