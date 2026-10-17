package makko.dev.infrastructure.persistence.repository.impl;

import makko.dev.domain.entity.FeatureSimilarityCache;
import makko.dev.domain.repository.FeatureSimilarityCacheRepository;
import makko.dev.infrastructure.persistence.mapper.FeatureSimilarityCacheMapper;
import makko.dev.infrastructure.persistence.repository.FeatureSimilarityCacheJpaRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Repository
public class FeatureSimilarityCacheRepositoryImpl implements FeatureSimilarityCacheRepository {

    private final FeatureSimilarityCacheJpaRepository jpa;
    private final FeatureSimilarityCacheMapper mapper;

    public FeatureSimilarityCacheRepositoryImpl(FeatureSimilarityCacheJpaRepository jpa, FeatureSimilarityCacheMapper mapper) {
        this.jpa = jpa;
        this.mapper = mapper;
    }

    @Override
    public FeatureSimilarityCache save(FeatureSimilarityCache d) {
        return mapper.toDomain(jpa.save(mapper.toEntity(d)));
    }

    @Override
    public FeatureSimilarityCache update(FeatureSimilarityCache d) {
        return mapper.toDomain(jpa.save(mapper.toEntity(d)));
    }

    @Override
    @Transactional
    public void deleteBySnippetId(Integer snippetId) {
        if (snippetId == null) {
            return;
        }
        // Thu thập tất cả cache records có liên quan đến snippet này
        // (dù snippet đóng vai trò first hay second)
        List<makko.dev.infrastructure.persistence.model.FeatureSimilarityCache> toDelete = new ArrayList<>();
        toDelete.addAll(jpa.findByFirstSnippet_CodeId(snippetId));
        toDelete.addAll(jpa.findBySecondSnippet_CodeId(snippetId));

        if (!toDelete.isEmpty()) {
            jpa.deleteAll(toDelete);
        }
    }

    @Override
    @Transactional
    public void refresh() {
        // Gọi stored procedure sp_refresh_feature_similarity_cache()
        // để tính toán lại toàn bộ cache feature similarity
        jpa.refreshCache();
    }

    @Override
    public List<FeatureSimilarityCache> findByFirstSnippetId(Integer id) {
        return mapper.toDomainList(jpa.findByFirstSnippet_CodeId(id));
    }

    @Override
    public List<FeatureSimilarityCache> findBySecondSnippetId(Integer id) {
        return mapper.toDomainList(jpa.findBySecondSnippet_CodeId(id));
    }

    @Override
    public List<FeatureSimilarityCache> findByOverallFeatureSimGreaterThan(BigDecimal m) {
        return mapper.toDomainList(jpa.findByOverallFeatureSimGreaterThan(m));
    }

    @Override
    public Optional<FeatureSimilarityCache> findBySnippetPair(Integer f, Integer s) {
        return jpa.findBySnippetPair(f, s).map(mapper::toDomain);
    }

    @Override
    public long count() {
        return jpa.count();
    }
}