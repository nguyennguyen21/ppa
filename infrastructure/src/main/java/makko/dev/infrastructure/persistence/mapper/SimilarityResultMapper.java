package makko.dev.infrastructure.persistence.mapper;

import org.springframework.stereotype.Component;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

@Component
public class SimilarityResultMapper {
    private final CodeSnippetMapper codeSnippetMapper;

    public SimilarityResultMapper(CodeSnippetMapper codeSnippetMapper) {
        this.codeSnippetMapper = codeSnippetMapper;
    }

    public makko.dev.domain.entity.SimilarityResult toDomain(makko.dev.infrastructure.persistence.model.SimilarityResult jpa) {
        if (jpa == null) return null;
        makko.dev.domain.entity.SimilarityResult d = new makko.dev.domain.entity.SimilarityResult();
        d.setResultId(jpa.getResultId());
        if (jpa.getFirstSnippet() != null) d.setFirstSnippet(codeSnippetMapper.toDomain(jpa.getFirstSnippet()));
        if (jpa.getSecondSnippet() != null) d.setSecondSnippet(codeSnippetMapper.toDomain(jpa.getSecondSnippet()));
        d.setMethodType(jpa.getMethodType());
        d.setSimScore(jpa.getSimScore());
        d.setThresholdPassed(jpa.getThresholdPassed());
        d.setThresholdValue(jpa.getThresholdValue());
        d.setWeightConfig(jpa.getWeightConfig());
        d.setExecutionTimeMs(jpa.getExecutionTimeMs());
        d.setDetailJson(jpa.getDetailJson());
        d.setCreatedAt(jpa.getCreatedAt());
        return d;
    }

    public makko.dev.infrastructure.persistence.model.SimilarityResult toEntity(makko.dev.domain.entity.SimilarityResult d) {
        if (d == null) return null;
        makko.dev.infrastructure.persistence.model.SimilarityResult jpa = new makko.dev.infrastructure.persistence.model.SimilarityResult();
        jpa.setResultId(d.getResultId());
        if (d.getFirstSnippet() != null) jpa.setFirstSnippet(codeSnippetMapper.toEntity(d.getFirstSnippet()));
        if (d.getSecondSnippet() != null) jpa.setSecondSnippet(codeSnippetMapper.toEntity(d.getSecondSnippet()));
        jpa.setMethodType(d.getMethodType());
        jpa.setSimScore(d.getSimScore());
        jpa.setThresholdPassed(d.getThresholdPassed());
        jpa.setThresholdValue(d.getThresholdValue());
        jpa.setWeightConfig(d.getWeightConfig());
        jpa.setExecutionTimeMs(d.getExecutionTimeMs());
        jpa.setDetailJson(d.getDetailJson());
        jpa.setCreatedAt(d.getCreatedAt());
        return jpa;
    }

    public List<makko.dev.domain.entity.SimilarityResult> toDomainList(List<makko.dev.infrastructure.persistence.model.SimilarityResult> l) {
        return l == null ? Collections.emptyList() : l.stream().map(this::toDomain).collect(Collectors.toList());
    }

    public List<makko.dev.infrastructure.persistence.model.SimilarityResult> toEntityList(List<makko.dev.domain.entity.SimilarityResult> l) {
        return l == null ? Collections.emptyList() : l.stream().map(this::toEntity).collect(Collectors.toList());
    }
}