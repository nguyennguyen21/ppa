package makko.dev.infrastructure.persistence.repository.impl;

import makko.dev.domain.entity.FeatureVector;
import makko.dev.domain.repository.FeatureVectorRepository;
import makko.dev.infrastructure.persistence.mapper.FeatureVectorMapper;
import makko.dev.infrastructure.persistence.repository.FeatureVectorJpaRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

@Repository
public class FeatureVectorRepositoryImpl implements FeatureVectorRepository {

    private final FeatureVectorJpaRepository jpa;
    private final FeatureVectorMapper mapper;

    public FeatureVectorRepositoryImpl(FeatureVectorJpaRepository jpa, FeatureVectorMapper mapper) {
        this.jpa = jpa;
        this.mapper = mapper;
    }

    @Override
    public Optional<FeatureVector> findById(Integer id) {
        return jpa.findById(id).map(mapper::toDomain);
    }

    @Override
    public FeatureVector save(FeatureVector d) {
        return mapper.toDomain(jpa.save(mapper.toEntity(d)));
    }

    @Override
    @Transactional
    public List<FeatureVector> saveAll(List<FeatureVector> vectors) {
        if (vectors == null || vectors.isEmpty()) {
            return List.of();
        }
        List<makko.dev.infrastructure.persistence.model.FeatureVector> jpaList =
                vectors.stream()
                        .map(mapper::toEntity)
                        .collect(Collectors.toList());
        return mapper.toDomainList(jpa.saveAll(jpaList));
    }

    @Override
    @Transactional
    public void deleteById(Integer id) {
        jpa.deleteById(id);
    }

    @Override
    public List<FeatureVector> findByCodeSnippetId(Integer id) {
        return mapper.toDomainList(jpa.findByCodeSnippet_CodeId(id));
    }

    @Override
    public List<FeatureVector> findByCodeSnippetIdOrderByDimension(Integer id) {
        return mapper.toDomainList(jpa.findByCodeSnippet_CodeIdOrderByDimension(id));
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

    @Override
    public int maxDimension() {
        Integer maxDim = jpa.maxDimension();
        return maxDim != null ? maxDim : 0;
    }
}