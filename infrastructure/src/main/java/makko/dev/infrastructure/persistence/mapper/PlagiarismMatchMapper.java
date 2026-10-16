package makko.dev.infrastructure.persistence.mapper;

import org.springframework.stereotype.Component;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

@Component
public class PlagiarismMatchMapper {
    private final CodeSnippetMapper codeSnippetMapper;
    private final ActorMapper actorMapper;

    public PlagiarismMatchMapper(CodeSnippetMapper codeSnippetMapper, ActorMapper actorMapper) {
        this.codeSnippetMapper = codeSnippetMapper;
        this.actorMapper = actorMapper;
    }

    public makko.dev.domain.entity.PlagiarismMatch toDomain(makko.dev.infrastructure.persistence.model.PlagiarismMatch jpa) {
        if (jpa == null) return null;
        makko.dev.domain.entity.PlagiarismMatch d = new makko.dev.domain.entity.PlagiarismMatch();
        d.setPlagiarismMatchesId(jpa.getPlagiarismMatchesId());
        if (jpa.getFirstSnippet() != null) d.setFirstSnippet(codeSnippetMapper.toDomain(jpa.getFirstSnippet()));
        if (jpa.getSecondSnippet() != null) d.setSecondSnippet(codeSnippetMapper.toDomain(jpa.getSecondSnippet()));
        d.setTotalTokensFirst(jpa.getTotalTokensFirst());
        d.setTotalTokensSecond(jpa.getTotalTokensSecond());
        d.setSimilarityPercentage(jpa.getSimilarityPercentage());
        d.setSimilarityFirstPercentage(jpa.getSimilarityFirstPercentage());
        d.setSimilaritySecondPercentage(jpa.getSimilaritySecondPercentage());
        d.setMatchedTokens(jpa.getMatchedTokens());
        d.setMatchMethodsUsed(jpa.getMatchMethodsUsed());
        d.setSeverityLevel(jpa.getSeverityLevel());
        d.setIsReviewed(jpa.getIsReviewed());
        if (jpa.getReviewedBy() != null) d.setReviewedBy(actorMapper.toDomain(jpa.getReviewedBy()));
        d.setReviewNotes(jpa.getReviewNotes());
        d.setComparedAt(jpa.getComparedAt());
        d.setCreatedAt(jpa.getCreatedAt());
        return d;
    }

    public makko.dev.infrastructure.persistence.model.PlagiarismMatch toEntity(makko.dev.domain.entity.PlagiarismMatch d) {
        if (d == null) return null;
        makko.dev.infrastructure.persistence.model.PlagiarismMatch jpa = new makko.dev.infrastructure.persistence.model.PlagiarismMatch();
        jpa.setPlagiarismMatchesId(d.getPlagiarismMatchesId());
        if (d.getFirstSnippet() != null) jpa.setFirstSnippet(codeSnippetMapper.toEntity(d.getFirstSnippet()));
        if (d.getSecondSnippet() != null) jpa.setSecondSnippet(codeSnippetMapper.toEntity(d.getSecondSnippet()));
        jpa.setTotalTokensFirst(d.getTotalTokensFirst());
        jpa.setTotalTokensSecond(d.getTotalTokensSecond());
        jpa.setSimilarityPercentage(d.getSimilarityPercentage());
        jpa.setSimilarityFirstPercentage(d.getSimilarityFirstPercentage());
        jpa.setSimilaritySecondPercentage(d.getSimilaritySecondPercentage());
        jpa.setMatchedTokens(d.getMatchedTokens());
        jpa.setMatchMethodsUsed(d.getMatchMethodsUsed());
        jpa.setSeverityLevel(d.getSeverityLevel());
        jpa.setIsReviewed(d.getIsReviewed());
        if (d.getReviewedBy() != null) jpa.setReviewedBy(actorMapper.toEntity(d.getReviewedBy()));
        jpa.setReviewNotes(d.getReviewNotes());
        jpa.setComparedAt(d.getComparedAt());
        jpa.setCreatedAt(d.getCreatedAt());
        return jpa;
    }

    public List<makko.dev.domain.entity.PlagiarismMatch> toDomainList(List<makko.dev.infrastructure.persistence.model.PlagiarismMatch> l) {
        return l == null ? Collections.emptyList() : l.stream().map(this::toDomain).collect(Collectors.toList());
    }

    public List<makko.dev.infrastructure.persistence.model.PlagiarismMatch> toEntityList(List<makko.dev.domain.entity.PlagiarismMatch> l) {
        return l == null ? Collections.emptyList() : l.stream().map(this::toEntity).collect(Collectors.toList());
    }
}