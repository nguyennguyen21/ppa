package makko.dev.infrastructure.persistence.mapper;

import makko.dev.domain.enums.TokenType;
import org.springframework.stereotype.Component;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

@Component
public class CodeSnippetTokenMapper {
    private final CodeSnippetMapper codeSnippetMapper;

    public CodeSnippetTokenMapper(CodeSnippetMapper codeSnippetMapper) {
        this.codeSnippetMapper = codeSnippetMapper;
    }

    public makko.dev.domain.entity.CodeSnippetToken toDomain(makko.dev.infrastructure.persistence.model.CodeSnippetToken jpa) {
        if (jpa == null) return null;
        makko.dev.domain.entity.CodeSnippetToken d = new makko.dev.domain.entity.CodeSnippetToken();
        d.setTokenId(jpa.getTokenId());
        if (jpa.getCodeSnippet() != null) d.setCodeSnippet(codeSnippetMapper.toDomain(jpa.getCodeSnippet()));
        d.setTokenData(jpa.getTokenData());
        d.setTokenPosition(jpa.getTokenPosition());
        d.setTokenType(String.valueOf(TokenType.valueOf(jpa.getTokenType())));
        d.setTokenLength(jpa.getTokenLength());
        d.setLineNumber(jpa.getLineNumber());
        d.setColumnNumber(jpa.getColumnNumber());
        d.setTokenCount(jpa.getTokenCount());
        d.setTotalTokenCount(jpa.getTotalTokenCount());
        d.setIsStopWord(jpa.getIsStopWord());
        d.setTokenVersion(jpa.getTokenVersion());
        d.setCreatedAt(jpa.getCreatedAt());
        return d;
    }

    public makko.dev.infrastructure.persistence.model.CodeSnippetToken toEntity(makko.dev.domain.entity.CodeSnippetToken d) {
        if (d == null) return null;
        makko.dev.infrastructure.persistence.model.CodeSnippetToken jpa = new makko.dev.infrastructure.persistence.model.CodeSnippetToken();
        jpa.setTokenId(d.getTokenId());
        if (d.getCodeSnippet() != null) jpa.setCodeSnippet(codeSnippetMapper.toEntity(d.getCodeSnippet()));
        jpa.setTokenData(d.getTokenData());
        jpa.setTokenPosition(d.getTokenPosition());
        jpa.setTokenType(d.getTokenType());
        jpa.setTokenLength(d.getTokenLength());
        jpa.setLineNumber(d.getLineNumber());
        jpa.setColumnNumber(d.getColumnNumber());
        jpa.setTokenCount(d.getTokenCount());
        jpa.setTotalTokenCount(d.getTotalTokenCount());
        jpa.setIsStopWord(d.getIsStopWord());
        jpa.setTokenVersion(d.getTokenVersion());
        jpa.setCreatedAt(d.getCreatedAt());
        return jpa;
    }

    public List<makko.dev.domain.entity.CodeSnippetToken> toDomainList(List<makko.dev.infrastructure.persistence.model.CodeSnippetToken> l) {
        return l == null ? Collections.emptyList() : l.stream().map(this::toDomain).collect(Collectors.toList());
    }

    public List<makko.dev.infrastructure.persistence.model.CodeSnippetToken> toEntityList(List<makko.dev.domain.entity.CodeSnippetToken> l) {
        return l == null ? Collections.emptyList() : l.stream().map(this::toEntity).collect(Collectors.toList());
    }
}