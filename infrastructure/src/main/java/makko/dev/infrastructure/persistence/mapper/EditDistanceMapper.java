package makko.dev.infrastructure.persistence.mapper;

import org.springframework.stereotype.Component;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

@Component
public class EditDistanceMapper {
    private final CodeSnippetMapper codeSnippetMapper;

    public EditDistanceMapper(CodeSnippetMapper codeSnippetMapper) {
        this.codeSnippetMapper = codeSnippetMapper;
    }

    public makko.dev.domain.entity.EditDistance toDomain(makko.dev.infrastructure.persistence.model.EditDistance jpa) {
        if (jpa == null) return null;
        makko.dev.domain.entity.EditDistance d = new makko.dev.domain.entity.EditDistance();
        d.setDistanceId(jpa.getDistanceId());
        if (jpa.getFirstSnippet() != null) d.setFirstSnippet(codeSnippetMapper.toDomain(jpa.getFirstSnippet()));
        if (jpa.getSecondSnippet() != null) d.setSecondSnippet(codeSnippetMapper.toDomain(jpa.getSecondSnippet()));
        d.setEditDistanceValue(jpa.getEditDistanceValue());
        d.setSimilarityScore(jpa.getSimilarityScore());
        d.setMinEditDistance(jpa.getMinEditDistance());
        d.setMaxPossibleDistance(jpa.getMaxPossibleDistance());
        d.setMatchType(jpa.getMatchType());
        d.setOperationsJson(jpa.getOperationsJson());
        d.setExecutionTimeMs(jpa.getExecutionTimeMs());
        d.setCreatedAt(jpa.getCreatedAt());
        return d;
    }

    public makko.dev.infrastructure.persistence.model.EditDistance toEntity(makko.dev.domain.entity.EditDistance d) {
        if (d == null) return null;
        makko.dev.infrastructure.persistence.model.EditDistance jpa = new makko.dev.infrastructure.persistence.model.EditDistance();
        jpa.setDistanceId(d.getDistanceId());
        if (d.getFirstSnippet() != null) jpa.setFirstSnippet(codeSnippetMapper.toEntity(d.getFirstSnippet()));
        if (d.getSecondSnippet() != null) jpa.setSecondSnippet(codeSnippetMapper.toEntity(d.getSecondSnippet()));
        jpa.setEditDistanceValue(d.getEditDistanceValue());
        jpa.setSimilarityScore(d.getSimilarityScore());
        jpa.setMinEditDistance(d.getMinEditDistance());
        jpa.setMaxPossibleDistance(d.getMaxPossibleDistance());
        jpa.setMatchType(d.getMatchType());
        jpa.setOperationsJson(d.getOperationsJson());
        jpa.setExecutionTimeMs(d.getExecutionTimeMs());
        jpa.setCreatedAt(d.getCreatedAt());
        return jpa;
    }

    public List<makko.dev.domain.entity.EditDistance> toDomainList(List<makko.dev.infrastructure.persistence.model.EditDistance> l) {
        return l == null ? Collections.emptyList() : l.stream().map(this::toDomain).collect(Collectors.toList());
    }

    public List<makko.dev.infrastructure.persistence.model.EditDistance> toEntityList(List<makko.dev.domain.entity.EditDistance> l) {
        return l == null ? Collections.emptyList() : l.stream().map(this::toEntity).collect(Collectors.toList());
    }
}