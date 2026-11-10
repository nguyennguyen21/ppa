package makko.dev.infrastructure.persistence.mapper;

import org.springframework.stereotype.Component;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

@Component
public class AstNodeMapper {
    private final AstAnalysisMapper astAnalysisMapper;

    public AstNodeMapper(AstAnalysisMapper astAnalysisMapper) {
        this.astAnalysisMapper = astAnalysisMapper;
    }

    public makko.dev.domain.entity.AstNode toDomain(makko.dev.infrastructure.persistence.model.AstNode jpa) {
        if (jpa == null) return null;
        makko.dev.domain.entity.AstNode d = new makko.dev.domain.entity.AstNode();
        d.setNodeId(jpa.getNodeId());
        if (jpa.getAstAnalysis() != null) d.setAstAnalysis(astAnalysisMapper.toDomain(jpa.getAstAnalysis()));
        d.setNodeType(jpa.getNodeType());
        d.setNodeValue(jpa.getNodeValue());
        if (jpa.getParentNode() != null) {
            makko.dev.domain.entity.AstNode parent = new makko.dev.domain.entity.AstNode();
            parent.setNodeId(jpa.getParentNode().getNodeId());
            d.setParentNode(parent);
        }
        d.setDepthLevel(jpa.getDepthLevel());
        d.setPositionStart(jpa.getPositionStart());
        d.setPositionEnd(jpa.getPositionEnd());
        d.setLineNumber(jpa.getLineNumber());
        d.setChildrenCount(jpa.getChildrenCount());
        d.setNodeHash(jpa.getNodeHash());
        d.setDetails(jpa.getDetails());
        d.setCreatedAt(jpa.getCreatedAt());
        return d;
    }

    public makko.dev.infrastructure.persistence.model.AstNode toEntity(makko.dev.domain.entity.AstNode d) {
        if (d == null) return null;
        makko.dev.infrastructure.persistence.model.AstNode jpa = new makko.dev.infrastructure.persistence.model.AstNode();
        jpa.setNodeId(d.getNodeId());
        if (d.getAstAnalysis() != null) jpa.setAstAnalysis(astAnalysisMapper.toEntity(d.getAstAnalysis()));
        jpa.setNodeType(d.getNodeType());
        jpa.setNodeValue(d.getNodeValue());
        if (d.getParentNode() != null) {
            makko.dev.infrastructure.persistence.model.AstNode parent = new makko.dev.infrastructure.persistence.model.AstNode();
            parent.setNodeId(d.getParentNode().getNodeId());
            jpa.setParentNode(parent);
        }
        jpa.setDepthLevel(d.getDepthLevel());
        jpa.setPositionStart(d.getPositionStart());
        jpa.setPositionEnd(d.getPositionEnd());
        jpa.setLineNumber(d.getLineNumber());
        jpa.setChildrenCount(d.getChildrenCount());
        jpa.setNodeHash(d.getNodeHash());
        jpa.setDetails(d.getDetails());
        jpa.setCreatedAt(d.getCreatedAt());
        return jpa;
    }

    public List<makko.dev.domain.entity.AstNode> toDomainList(List<makko.dev.infrastructure.persistence.model.AstNode> l) {
        return l == null ? Collections.emptyList() : l.stream().map(this::toDomain).collect(Collectors.toList());
    }

    public List<makko.dev.infrastructure.persistence.model.AstNode> toEntityList(List<makko.dev.domain.entity.AstNode> l) {
        return l == null ? Collections.emptyList() : l.stream().map(this::toEntity).collect(Collectors.toList());
    }
}