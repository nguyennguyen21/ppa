package makko.dev.infrastructure.persistence.mapper;

import org.springframework.stereotype.Component;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

@Component
public class FeatureSimilarityMapper {
    private final CodeSnippetMapper codeSnippetMapper;

    public FeatureSimilarityMapper(CodeSnippetMapper codeSnippetMapper) {
        this.codeSnippetMapper = codeSnippetMapper;
    }

    public makko.dev.domain.entity.FeatureSimilarity toDomain(makko.dev.infrastructure.persistence.model.FeatureSimilarity jpa) {
        if (jpa == null) return null;
        makko.dev.domain.entity.FeatureSimilarity d = new makko.dev.domain.entity.FeatureSimilarity();
        d.setFeatureSimId(jpa.getFeatureSimId());
        if (jpa.getFirstSnippet() != null) d.setFirstSnippet(codeSnippetMapper.toDomain(jpa.getFirstSnippet()));
        if (jpa.getSecondSnippet() != null) d.setSecondSnippet(codeSnippetMapper.toDomain(jpa.getSecondSnippet()));
        d.setFeatureGroup(jpa.getFeatureGroup());
        d.setFeatureName(jpa.getFeatureName());
        d.setValueFirst(jpa.getValueFirst());
        d.setValueSecond(jpa.getValueSecond());
        d.setSimilarityScore(jpa.getSimilarityScore());
        d.setDistanceMetric(jpa.getDistanceMetric());
        d.setWeight(jpa.getWeight());
        d.setCreatedAt(jpa.getCreatedAt());
        return d;
    }

    public makko.dev.infrastructure.persistence.model.FeatureSimilarity toEntity(makko.dev.domain.entity.FeatureSimilarity d) {
        if (d == null) return null;
        makko.dev.infrastructure.persistence.model.FeatureSimilarity jpa = new makko.dev.infrastructure.persistence.model.FeatureSimilarity();
        jpa.setFeatureSimId(d.getFeatureSimId());
        if (d.getFirstSnippet() != null) jpa.setFirstSnippet(codeSnippetMapper.toEntity(d.getFirstSnippet()));
        if (d.getSecondSnippet() != null) jpa.setSecondSnippet(codeSnippetMapper.toEntity(d.getSecondSnippet()));
        jpa.setFeatureGroup(d.getFeatureGroup());
        jpa.setFeatureName(d.getFeatureName());
        jpa.setValueFirst(d.getValueFirst());
        jpa.setValueSecond(d.getValueSecond());
        jpa.setSimilarityScore(d.getSimilarityScore());
        jpa.setDistanceMetric(d.getDistanceMetric());
        jpa.setWeight(d.getWeight());
        jpa.setCreatedAt(d.getCreatedAt());
        return jpa;
    }

    public List<makko.dev.domain.entity.FeatureSimilarity> toDomainList(List<makko.dev.infrastructure.persistence.model.FeatureSimilarity> l) {
        return l == null ? Collections.emptyList() : l.stream().map(this::toDomain).collect(Collectors.toList());
    }

    public List<makko.dev.infrastructure.persistence.model.FeatureSimilarity> toEntityList(List<makko.dev.domain.entity.FeatureSimilarity> l) {
        return l == null ? Collections.emptyList() : l.stream().map(this::toEntity).collect(Collectors.toList());
    }
}