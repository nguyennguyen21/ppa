package makko.dev.infrastructure.persistence.mapper;

import org.springframework.stereotype.Component;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

@Component
public class TfidfVectorMapper {
    private final CodeSnippetMapper codeSnippetMapper;

    public TfidfVectorMapper(CodeSnippetMapper codeSnippetMapper) {
        this.codeSnippetMapper = codeSnippetMapper;
    }

    public makko.dev.domain.entity.TfidfVector toDomain(makko.dev.infrastructure.persistence.model.TfidfVector jpa) {
        if (jpa == null) return null;
        makko.dev.domain.entity.TfidfVector d = new makko.dev.domain.entity.TfidfVector();
        d.setTfidfId(jpa.getTfidfId());
        if (jpa.getCodeSnippet() != null) d.setCodeSnippet(codeSnippetMapper.toDomain(jpa.getCodeSnippet()));
        d.setTerm(jpa.getTerm());
        d.setTf(jpa.getTf());
        d.setIdf(jpa.getIdf());
        d.setTfidfScore(jpa.getTfidfScore());
        d.setDocumentFrequency(jpa.getDocumentFrequency());
        d.setTotalDocuments(jpa.getTotalDocuments());
        d.setTermType(jpa.getTermType());
        d.setCreatedAt(jpa.getCreatedAt());
        return d;
    }

    public makko.dev.infrastructure.persistence.model.TfidfVector toEntity(makko.dev.domain.entity.TfidfVector d) {
        if (d == null) return null;
        makko.dev.infrastructure.persistence.model.TfidfVector jpa = new makko.dev.infrastructure.persistence.model.TfidfVector();
        jpa.setTfidfId(d.getTfidfId());
        if (d.getCodeSnippet() != null) jpa.setCodeSnippet(codeSnippetMapper.toEntity(d.getCodeSnippet()));
        jpa.setTerm(d.getTerm());
        jpa.setTf(d.getTf());
        jpa.setIdf(d.getIdf());
        jpa.setTfidfScore(d.getTfidfScore());
        jpa.setDocumentFrequency(d.getDocumentFrequency());
        jpa.setTotalDocuments(d.getTotalDocuments());
        jpa.setTermType(d.getTermType());
        jpa.setCreatedAt(d.getCreatedAt());
        return jpa;
    }

    public List<makko.dev.domain.entity.TfidfVector> toDomainList(List<makko.dev.infrastructure.persistence.model.TfidfVector> l) {
        return l == null ? Collections.emptyList() : l.stream().map(this::toDomain).collect(Collectors.toList());
    }

    public List<makko.dev.infrastructure.persistence.model.TfidfVector> toEntityList(List<makko.dev.domain.entity.TfidfVector> l) {
        return l == null ? Collections.emptyList() : l.stream().map(this::toEntity).collect(Collectors.toList());
    }
}