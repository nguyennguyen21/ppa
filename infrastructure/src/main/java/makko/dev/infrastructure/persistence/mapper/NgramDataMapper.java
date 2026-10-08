package makko.dev.infrastructure.persistence.mapper;

import org.springframework.stereotype.Component;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

@Component
public class NgramDataMapper {
    private final CodeSnippetMapper codeSnippetMapper;

    public NgramDataMapper(CodeSnippetMapper codeSnippetMapper) {
        this.codeSnippetMapper = codeSnippetMapper;
    }

    public makko.dev.domain.entity.NgramData toDomain(makko.dev.infrastructure.persistence.model.NgramData jpa) {
        if (jpa == null) return null;
        makko.dev.domain.entity.NgramData d = new makko.dev.domain.entity.NgramData();
        d.setNgramId(jpa.getNgramId());
        if (jpa.getCodeSnippet() != null) d.setCodeSnippet(codeSnippetMapper.toDomain(jpa.getCodeSnippet()));
        d.setNgramValue(jpa.getNgramValue());
        d.setNgramSize(jpa.getNgramSize());
        d.setFrequency(jpa.getFrequency());
        d.setWordFrequency(jpa.getWordFrequency());
        d.setPositions(jpa.getPositions());
        d.setNgramHash(jpa.getNgramHash());
        d.setCreatedAt(jpa.getCreatedAt());
        return d;
    }

    public makko.dev.infrastructure.persistence.model.NgramData toEntity(makko.dev.domain.entity.NgramData d) {
        if (d == null) return null;
        makko.dev.infrastructure.persistence.model.NgramData jpa = new makko.dev.infrastructure.persistence.model.NgramData();
        jpa.setNgramId(d.getNgramId());
        if (d.getCodeSnippet() != null) jpa.setCodeSnippet(codeSnippetMapper.toEntity(d.getCodeSnippet()));
        jpa.setNgramValue(d.getNgramValue());
        jpa.setNgramSize(d.getNgramSize());
        jpa.setFrequency(d.getFrequency());
        jpa.setWordFrequency(d.getWordFrequency());
        jpa.setPositions(d.getPositions());
        jpa.setNgramHash(d.getNgramHash());
        jpa.setCreatedAt(d.getCreatedAt());
        return jpa;
    }

    public List<makko.dev.domain.entity.NgramData> toDomainList(List<makko.dev.infrastructure.persistence.model.NgramData> l) {
        return l == null ? Collections.emptyList() : l.stream().map(this::toDomain).collect(Collectors.toList());
    }

    public List<makko.dev.infrastructure.persistence.model.NgramData> toEntityList(List<makko.dev.domain.entity.NgramData> l) {
        return l == null ? Collections.emptyList() : l.stream().map(this::toEntity).collect(Collectors.toList());
    }
}