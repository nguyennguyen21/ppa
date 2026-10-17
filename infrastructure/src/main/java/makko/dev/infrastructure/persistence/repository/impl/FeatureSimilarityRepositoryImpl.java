package makko.dev.infrastructure.persistence.repository.impl;

import makko.dev.domain.entity.FeatureSimilarity;
import makko.dev.domain.repository.FeatureSimilarityRepository;
import makko.dev.infrastructure.persistence.mapper.FeatureSimilarityMapper;
import makko.dev.infrastructure.persistence.repository.FeatureSimilarityJpaRepository;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

@Repository
public class FeatureSimilarityRepositoryImpl implements FeatureSimilarityRepository {

    private final FeatureSimilarityJpaRepository jpa;
    private final FeatureSimilarityMapper mapper;

    public FeatureSimilarityRepositoryImpl(FeatureSimilarityJpaRepository jpa, FeatureSimilarityMapper mapper) {
        this.jpa = jpa;
        this.mapper = mapper;
    }

    @Override
    public Optional<FeatureSimilarity> findById(Integer id) {
        return jpa.findById(id).map(mapper::toDomain);
    }

    @Override
    public FeatureSimilarity save(FeatureSimilarity d) {
        return mapper.toDomain(jpa.save(mapper.toEntity(d)));
    }

    @Override
    @Transactional
    public List<FeatureSimilarity> saveAll(List<FeatureSimilarity> similarities) {
        if (similarities == null || similarities.isEmpty()) {
            return List.of();
        }
        List<makko.dev.infrastructure.persistence.model.FeatureSimilarity> jpaList =
                similarities.stream()
                        .map(mapper::toEntity)
                        .collect(Collectors.toList());
        return mapper.toDomainList(jpa.saveAll(jpaList));
    }

    @Override
    @Transactional
    public void deleteById(Integer featureSimId) {
        jpa.deleteById(featureSimId);
    }

    @Override
    @Transactional
    public void deleteBySnippetId(Integer snippetId) {
        if (snippetId == null) {
            return;
        }
        // Xóa tất cả các bản ghi mà snippetId đóng vai trò là first HOẶC second
        jpa.deleteByFirstSnippet_CodeIdOrSecondSnippet_CodeId(snippetId, snippetId);
    }

    @Override
    public List<FeatureSimilarity> findByFirstSnippetId(Integer id) {
        return mapper.toDomainList(jpa.findByFirstSnippet_CodeId(id));
    }

    @Override
    public List<FeatureSimilarity> findBySecondSnippetId(Integer id) {
        return mapper.toDomainList(jpa.findBySecondSnippet_CodeId(id));
    }

    @Override
    public List<FeatureSimilarity> findByFeatureGroup(String g) {
        return mapper.toDomainList(jpa.findByFeatureGroup(g));
    }

    @Override
    public List<FeatureSimilarity> findBySimilarityScoreGreaterThan(BigDecimal m) {
        return mapper.toDomainList(jpa.findBySimilarityScoreGreaterThan(m));
    }

    @Override
    public List<FeatureSimilarity> findBySnippetPair(Integer x, Integer y) {
        return mapper.toDomainList(jpa.findBySnippetPair(x, y));
    }

    @Override
    public List<FeatureSimilarity> findBySnippetPairAndGroup(Integer x, Integer y, String g) {
        return mapper.toDomainList(jpa.findBySnippetPairAndGroup(x, y, g));
    }

    @Override
    public Optional<FeatureSimilarity> findByFullKey(Integer a, Integer b, String g, String n) {
        return jpa.findByFullKey(a, b, g, n).map(mapper::toDomain);
    }
}