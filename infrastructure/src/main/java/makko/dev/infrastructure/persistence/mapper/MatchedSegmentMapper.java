package makko.dev.infrastructure.persistence.mapper;

import org.springframework.stereotype.Component;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

@Component
public class MatchedSegmentMapper {
    private final CodeSnippetMapper codeSnippetMapper;
    private final ActorMapper actorMapper;

    public MatchedSegmentMapper(CodeSnippetMapper codeSnippetMapper, ActorMapper actorMapper) {
        this.codeSnippetMapper = codeSnippetMapper;
        this.actorMapper = actorMapper;
    }

    public makko.dev.domain.entity.MatchedSegment toDomain(makko.dev.infrastructure.persistence.model.MatchedSegment jpa) {
        if (jpa == null) return null;
        makko.dev.domain.entity.MatchedSegment d = new makko.dev.domain.entity.MatchedSegment();
        d.setSegmentId(jpa.getSegmentId());
        if (jpa.getFirstSnippet() != null) d.setFirstSnippet(codeSnippetMapper.toDomain(jpa.getFirstSnippet()));
        if (jpa.getSecondSnippet() != null) d.setSecondSnippet(codeSnippetMapper.toDomain(jpa.getSecondSnippet()));
        d.setStartLineFirst(jpa.getStartLineFirst());
        d.setEndLineFirst(jpa.getEndLineFirst());
        d.setStartLineSecond(jpa.getStartLineSecond());
        d.setEndLineSecond(jpa.getEndLineSecond());
        d.setStartColumnFirst(jpa.getStartColumnFirst());
        d.setEndColumnFirst(jpa.getEndColumnFirst());
        d.setStartColumnSecond(jpa.getStartColumnSecond());
        d.setEndColumnSecond(jpa.getEndColumnSecond());
        d.setMatchedLength(jpa.getMatchedLength());
        d.setMatchType(jpa.getMatchType());
        d.setSimilarityScore(jpa.getSimilarityScore());
        d.setSegmentOrder(jpa.getSegmentOrder());
        d.setSegmentOrderSecondary(jpa.getSegmentOrderSecondary());
        d.setIsConfirmed(jpa.getIsConfirmed());
        if (jpa.getConfirmedBy() != null) d.setConfirmedBy(actorMapper.toDomain(jpa.getConfirmedBy()));
        d.setNotes(jpa.getNotes());
        d.setCreatedAt(jpa.getCreatedAt());
        d.setUpdatedAt(jpa.getUpdatedAt());
        return d;
    }

    public makko.dev.infrastructure.persistence.model.MatchedSegment toEntity(makko.dev.domain.entity.MatchedSegment d) {
        if (d == null) return null;
        makko.dev.infrastructure.persistence.model.MatchedSegment jpa = new makko.dev.infrastructure.persistence.model.MatchedSegment();
        jpa.setSegmentId(d.getSegmentId());
        if (d.getFirstSnippet() != null) jpa.setFirstSnippet(codeSnippetMapper.toEntity(d.getFirstSnippet()));
        if (d.getSecondSnippet() != null) jpa.setSecondSnippet(codeSnippetMapper.toEntity(d.getSecondSnippet()));
        jpa.setStartLineFirst(d.getStartLineFirst());
        jpa.setEndLineFirst(d.getEndLineFirst());
        jpa.setStartLineSecond(d.getStartLineSecond());
        jpa.setEndLineSecond(d.getEndLineSecond());
        jpa.setStartColumnFirst(d.getStartColumnFirst());
        jpa.setEndColumnFirst(d.getEndColumnFirst());
        jpa.setStartColumnSecond(d.getStartColumnSecond());
        jpa.setEndColumnSecond(d.getEndColumnSecond());
        jpa.setMatchedLength(d.getMatchedLength());
        jpa.setMatchType(d.getMatchType());
        jpa.setSimilarityScore(d.getSimilarityScore());
        jpa.setSegmentOrder(d.getSegmentOrder());
        jpa.setSegmentOrderSecondary(d.getSegmentOrderSecondary());
        jpa.setIsConfirmed(d.getIsConfirmed());
        if (d.getConfirmedBy() != null) jpa.setConfirmedBy(actorMapper.toEntity(d.getConfirmedBy()));
        jpa.setNotes(d.getNotes());
        jpa.setCreatedAt(d.getCreatedAt());
        jpa.setUpdatedAt(d.getUpdatedAt());
        return jpa;
    }

    public List<makko.dev.domain.entity.MatchedSegment> toDomainList(List<makko.dev.infrastructure.persistence.model.MatchedSegment> l) {
        return l == null ? Collections.emptyList() : l.stream().map(this::toDomain).collect(Collectors.toList());
    }

    public List<makko.dev.infrastructure.persistence.model.MatchedSegment> toEntityList(List<makko.dev.domain.entity.MatchedSegment> l) {
        return l == null ? Collections.emptyList() : l.stream().map(this::toEntity).collect(Collectors.toList());
    }
}