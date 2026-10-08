package makko.dev.infrastructure.persistence.mapper;

import org.springframework.stereotype.Component;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

@Component
public class AstAnalysisMapper {
    private final CodeSnippetMapper codeSnippetMapper;

    public AstAnalysisMapper(CodeSnippetMapper codeSnippetMapper) {
        this.codeSnippetMapper = codeSnippetMapper;
    }

    public makko.dev.domain.entity.AstAnalysis toDomain(makko.dev.infrastructure.persistence.model.AstAnalysis jpa) {
        if (jpa == null) return null;
        makko.dev.domain.entity.AstAnalysis d = new makko.dev.domain.entity.AstAnalysis();
        d.setAstId(jpa.getAstId());
        if (jpa.getCodeSnippet() != null) d.setCodeSnippet(codeSnippetMapper.toDomain(jpa.getCodeSnippet()));
        d.setAstNodeCount(jpa.getAstNodeCount());
        d.setAstDepth(jpa.getAstDepth());
        d.setAstLeafCount(jpa.getAstLeafCount());
        d.setAstBranchCount(jpa.getAstBranchCount());
        d.setAstJson(jpa.getAstJson());
        d.setAstHash(jpa.getAstHash());
        d.setParserUsed(jpa.getParserUsed());
        d.setParserVersion(jpa.getParserVersion());
        d.setParsingTimeMs(jpa.getParsingTimeMs());
        d.setIsValid(jpa.getIsValid());
        d.setParseErrors(jpa.getParseErrors());
        d.setCreatedAt(jpa.getCreatedAt());
        d.setUpdatedAt(jpa.getUpdatedAt());
        return d;
    }

    public makko.dev.infrastructure.persistence.model.AstAnalysis toEntity(makko.dev.domain.entity.AstAnalysis d) {
        if (d == null) return null;
        makko.dev.infrastructure.persistence.model.AstAnalysis jpa = new makko.dev.infrastructure.persistence.model.AstAnalysis();
        jpa.setAstId(d.getAstId());
        if (d.getCodeSnippet() != null) jpa.setCodeSnippet(codeSnippetMapper.toEntity(d.getCodeSnippet()));
        jpa.setAstNodeCount(d.getAstNodeCount());
        jpa.setAstDepth(d.getAstDepth());
        jpa.setAstLeafCount(d.getAstLeafCount());
        jpa.setAstBranchCount(d.getAstBranchCount());
        jpa.setAstJson(d.getAstJson());
        jpa.setAstHash(d.getAstHash());
        jpa.setParserUsed(d.getParserUsed());
        jpa.setParserVersion(d.getParserVersion());
        jpa.setParsingTimeMs(d.getParsingTimeMs());
        jpa.setIsValid(d.getIsValid());
        jpa.setParseErrors(d.getParseErrors());
        jpa.setCreatedAt(d.getCreatedAt());
        jpa.setUpdatedAt(d.getUpdatedAt());
        return jpa;
    }

    public List<makko.dev.domain.entity.AstAnalysis> toDomainList(List<makko.dev.infrastructure.persistence.model.AstAnalysis> l) {
        return l == null ? Collections.emptyList() : l.stream().map(this::toDomain).collect(Collectors.toList());
    }

    public List<makko.dev.infrastructure.persistence.model.AstAnalysis> toEntityList(List<makko.dev.domain.entity.AstAnalysis> l) {
        return l == null ? Collections.emptyList() : l.stream().map(this::toEntity).collect(Collectors.toList());
    }
}