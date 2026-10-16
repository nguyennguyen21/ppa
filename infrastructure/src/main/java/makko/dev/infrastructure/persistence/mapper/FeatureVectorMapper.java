package makko.dev.infrastructure.persistence.mapper;

import org.springframework.stereotype.Component;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

@Component
public class FeatureVectorMapper {
    private final CodeSnippetMapper codeSnippetMapper;

    public FeatureVectorMapper(CodeSnippetMapper codeSnippetMapper) {
        this.codeSnippetMapper = codeSnippetMapper;
    }

    public makko.dev.domain.entity.FeatureVector toDomain(makko.dev.infrastructure.persistence.model.FeatureVector jpa) {
        if (jpa == null) return null;
        makko.dev.domain.entity.FeatureVector d = new makko.dev.domain.entity.FeatureVector();
        d.setVectorId(jpa.getVectorId());
        if (jpa.getCodeSnippet() != null) d.setCodeSnippet(codeSnippetMapper.toDomain(jpa.getCodeSnippet()));
        d.setDimension(jpa.getDimension());
        d.setValue(jpa.getValue());
        return d;
    }

    public makko.dev.infrastructure.persistence.model.FeatureVector toEntity(makko.dev.domain.entity.FeatureVector d) {
        if (d == null) return null;
        makko.dev.infrastructure.persistence.model.FeatureVector jpa = new makko.dev.infrastructure.persistence.model.FeatureVector();
        jpa.setVectorId(d.getVectorId());
        if (d.getCodeSnippet() != null) jpa.setCodeSnippet(codeSnippetMapper.toEntity(d.getCodeSnippet()));
        jpa.setDimension(d.getDimension());
        jpa.setValue(d.getValue());
        return jpa;
    }

    public List<makko.dev.domain.entity.FeatureVector> toDomainList(List<makko.dev.infrastructure.persistence.model.FeatureVector> l) {
        return l == null ? Collections.emptyList() : l.stream().map(this::toDomain).collect(Collectors.toList());
    }

    public List<makko.dev.infrastructure.persistence.model.FeatureVector> toEntityList(List<makko.dev.domain.entity.FeatureVector> l) {
        return l == null ? Collections.emptyList() : l.stream().map(this::toEntity).collect(Collectors.toList());
    }
}