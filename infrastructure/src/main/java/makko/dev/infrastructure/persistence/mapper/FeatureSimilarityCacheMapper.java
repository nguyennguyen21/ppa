package makko.dev.infrastructure.persistence.mapper;

import org.springframework.stereotype.Component;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

@Component
public class FeatureSimilarityCacheMapper {
    private final CodeSnippetMapper codeSnippetMapper;

    public FeatureSimilarityCacheMapper(CodeSnippetMapper codeSnippetMapper) {
        this.codeSnippetMapper = codeSnippetMapper;
    }

    public makko.dev.domain.entity.FeatureSimilarityCache toDomain(makko.dev.infrastructure.persistence.model.FeatureSimilarityCache jpa) {
        if (jpa == null) return null;
        makko.dev.domain.entity.FeatureSimilarityCache d = new makko.dev.domain.entity.FeatureSimilarityCache();
        if (jpa.getFirstSnippet() != null) d.setFirstSnippet(codeSnippetMapper.toDomain(jpa.getFirstSnippet()));
        if (jpa.getSecondSnippet() != null) d.setSecondSnippet(codeSnippetMapper.toDomain(jpa.getSecondSnippet()));
        d.setCodeMetricsSim(jpa.getCodeMetricsSim());
        d.setCodeStructureSim(jpa.getCodeStructureSim());
        d.setNamingConsistencySim(jpa.getNamingConsistencySim());
        d.setReadabilitySim(jpa.getReadabilitySim());
        d.setFormattingSim(jpa.getFormattingSim());
        d.setComplexitySim(jpa.getComplexitySim());
        d.setIdentifierSim(jpa.getIdentifierSim());
        d.setOverallFeatureSim(jpa.getOverallFeatureSim());
        d.setLastUpdated(jpa.getLastUpdated());
        return d;
    }

    public makko.dev.infrastructure.persistence.model.FeatureSimilarityCache toEntity(makko.dev.domain.entity.FeatureSimilarityCache d) {
        if (d == null) return null;
        makko.dev.infrastructure.persistence.model.FeatureSimilarityCache jpa = new makko.dev.infrastructure.persistence.model.FeatureSimilarityCache();
        if (d.getFirstSnippet() != null) jpa.setFirstSnippet(codeSnippetMapper.toEntity(d.getFirstSnippet()));
        if (d.getSecondSnippet() != null) jpa.setSecondSnippet(codeSnippetMapper.toEntity(d.getSecondSnippet()));
        jpa.setCodeMetricsSim(d.getCodeMetricsSim());
        jpa.setCodeStructureSim(d.getCodeStructureSim());
        jpa.setNamingConsistencySim(d.getNamingConsistencySim());
        jpa.setReadabilitySim(d.getReadabilitySim());
        jpa.setFormattingSim(d.getFormattingSim());
        jpa.setComplexitySim(d.getComplexitySim());
        jpa.setIdentifierSim(d.getIdentifierSim());
        jpa.setOverallFeatureSim(d.getOverallFeatureSim());
        jpa.setLastUpdated(d.getLastUpdated());
        return jpa;
    }

    public List<makko.dev.domain.entity.FeatureSimilarityCache> toDomainList(List<makko.dev.infrastructure.persistence.model.FeatureSimilarityCache> l) {
        return l == null ? Collections.emptyList() : l.stream().map(this::toDomain).collect(Collectors.toList());
    }

    public List<makko.dev.infrastructure.persistence.model.FeatureSimilarityCache> toEntityList(List<makko.dev.domain.entity.FeatureSimilarityCache> l) {
        return l == null ? Collections.emptyList() : l.stream().map(this::toEntity).collect(Collectors.toList());
    }
}