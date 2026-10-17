package makko.dev.infrastructure.persistence.repository.impl;

import makko.dev.domain.entity.NgramData;
import makko.dev.domain.repository.NgramDataRepository;
import makko.dev.infrastructure.persistence.mapper.NgramDataMapper;
import makko.dev.infrastructure.persistence.repository.NgramDataJpaRepository;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Repository
public class NgramDataRepositoryImpl implements NgramDataRepository {

    private final NgramDataJpaRepository jpa;
    private final NgramDataMapper mapper;

    public NgramDataRepositoryImpl(NgramDataJpaRepository jpa, NgramDataMapper mapper) {
        this.jpa = jpa;
        this.mapper = mapper;
    }

    @Override
    public Optional<NgramData> findById(Integer id) {
        return jpa.findById(id).map(mapper::toDomain);
    }

    @Override
    public NgramData save(NgramData d) {
        return mapper.toDomain(jpa.save(mapper.toEntity(d)));
    }

    @Override
    public List<NgramData> saveAll(List<NgramData> ngrams) {
        return mapper.toDomainList(jpa.saveAll(mapper.toEntityList(ngrams)));
    }

    @Override
    public void deleteById(Integer id) {
        jpa.deleteById(id);
    }

    @Override
    public List<NgramData> findByCodeSnippetId(Integer id) {
        return mapper.toDomainList(jpa.findByCodeSnippet_CodeId(id));
    }

    @Override
    public List<NgramData> findByNgramSize(Integer size) {
        return mapper.toDomainList(jpa.findByNgramSize(size));
    }

    @Override
    public List<NgramData> findByCodeSnippetIdAndSize(Integer codeSnippetId, Integer size) {
        return mapper.toDomainList(jpa.findByCodeSnippet_CodeIdAndNgramSize(codeSnippetId, size));
    }

    @Override
    public List<NgramData> findByNgramHash(String hash) {
        return mapper.toDomainList(jpa.findByNgramHash(hash));
    }

    @Override
    @Transactional
    public void deleteByCodeSnippetId(Integer id) {
        jpa.deleteByCodeSnippet_CodeId(id);
    }

    @Override
    public long countByCodeSnippetId(Integer id) {
        return jpa.countByCodeSnippet_CodeId(id);
    }
}