package makko.dev.infrastructure.persistence.mapper;

import org.springframework.stereotype.Component;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

@Component
public class SnippetOverviewCacheMapper {
    private final CodeSnippetMapper codeSnippetMapper;

    public SnippetOverviewCacheMapper(CodeSnippetMapper codeSnippetMapper) {
        this.codeSnippetMapper = codeSnippetMapper;
    }

    public makko.dev.domain.entity.SnippetOverviewCache toDomain(makko.dev.infrastructure.persistence.model.SnippetOverviewCache jpa) {
        if (jpa == null) return null;
        makko.dev.domain.entity.SnippetOverviewCache d = new makko.dev.domain.entity.SnippetOverviewCache();
        d.setCodeId(jpa.getCodeId());
        if (jpa.getCodeSnippet() != null) d.setCodeSnippet(codeSnippetMapper.toDomain(jpa.getCodeSnippet()));
        d.setLanguage(jpa.getLanguage());
        d.setDetectedLanguage(jpa.getDetectedLanguage());
        d.setLanguageConfidence(jpa.getLanguageConfidence());
        d.setStudentName(jpa.getStudentName());
        d.setAlgorithmName(jpa.getAlgorithmName());
        d.setStatus(jpa.getStatus());
        d.setInsertedAt(jpa.getInsertedAt());
        d.setActorCode(jpa.getActorCode());
        d.setAuthorType(jpa.getAuthorType());
        d.setTokenCount(jpa.getTokenCount());
        d.setFunctionCountFeat(jpa.getFunctionCountFeat());
        d.setLoopCountFeat(jpa.getLoopCountFeat());
        d.setConditionalCount(jpa.getConditionalCount());
        d.setCyclomaticComplexityFeat(jpa.getCyclomaticComplexityFeat());
        d.setUniqueIdentifierCount(jpa.getUniqueIdentifierCount());
        d.setLastUpdated(jpa.getLastUpdated());
        return d;
    }

    public makko.dev.infrastructure.persistence.model.SnippetOverviewCache toEntity(makko.dev.domain.entity.SnippetOverviewCache d) {
        if (d == null) return null;
        makko.dev.infrastructure.persistence.model.SnippetOverviewCache jpa = new makko.dev.infrastructure.persistence.model.SnippetOverviewCache();
        jpa.setCodeId(d.getCodeId());
        if (d.getCodeSnippet() != null) jpa.setCodeSnippet(codeSnippetMapper.toEntity(d.getCodeSnippet()));
        jpa.setLanguage(d.getLanguage());
        jpa.setDetectedLanguage(d.getDetectedLanguage());
        jpa.setLanguageConfidence(d.getLanguageConfidence());
        jpa.setStudentName(d.getStudentName());
        jpa.setAlgorithmName(d.getAlgorithmName());
        jpa.setStatus(d.getStatus());
        jpa.setInsertedAt(d.getInsertedAt());
        jpa.setActorCode(d.getActorCode());
        jpa.setAuthorType(d.getAuthorType());
        jpa.setTokenCount(d.getTokenCount());
        jpa.setFunctionCountFeat(d.getFunctionCountFeat());
        jpa.setLoopCountFeat(d.getLoopCountFeat());
        jpa.setConditionalCount(d.getConditionalCount());
        jpa.setCyclomaticComplexityFeat(d.getCyclomaticComplexityFeat());
        jpa.setUniqueIdentifierCount(d.getUniqueIdentifierCount());
        jpa.setLastUpdated(d.getLastUpdated());
        return jpa;
    }

    public List<makko.dev.domain.entity.SnippetOverviewCache> toDomainList(List<makko.dev.infrastructure.persistence.model.SnippetOverviewCache> l) {
        return l == null ? Collections.emptyList() : l.stream().map(this::toDomain).collect(Collectors.toList());
    }

    public List<makko.dev.infrastructure.persistence.model.SnippetOverviewCache> toEntityList(List<makko.dev.domain.entity.SnippetOverviewCache> l) {
        return l == null ? Collections.emptyList() : l.stream().map(this::toEntity).collect(Collectors.toList());
    }
}