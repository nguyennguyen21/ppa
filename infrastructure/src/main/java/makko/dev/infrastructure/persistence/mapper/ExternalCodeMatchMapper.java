package makko.dev.infrastructure.persistence.mapper;

import org.springframework.stereotype.Component;

import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Mapper giua {@link makko.dev.domain.entity.ExternalCodeMatch} va JPA entity.
 *
 * <p>Map ca hai quan he {@code searchJob} va {@code source}. Hai mapper lien quan
 * khong map nguoc danh sach {@code matches}, nen khong co vong lap.</p>
 */
@Component
public class ExternalCodeMatchMapper {

    private final InternetSearchJobMapper internetSearchJobMapper;
    private final ExternalCodeSourceMapper externalCodeSourceMapper;

    public ExternalCodeMatchMapper(InternetSearchJobMapper internetSearchJobMapper,
                                   ExternalCodeSourceMapper externalCodeSourceMapper) {
        this.internetSearchJobMapper = internetSearchJobMapper;
        this.externalCodeSourceMapper = externalCodeSourceMapper;
    }

    public makko.dev.domain.entity.ExternalCodeMatch toDomain(
            makko.dev.infrastructure.persistence.model.ExternalCodeMatch jpa) {
        if (jpa == null) return null;
        makko.dev.domain.entity.ExternalCodeMatch d = new makko.dev.domain.entity.ExternalCodeMatch();
        d.setId(jpa.getId());
        if (jpa.getSearchJob() != null) d.setSearchJob(internetSearchJobMapper.toDomain(jpa.getSearchJob()));
        if (jpa.getSource() != null) d.setSource(externalCodeSourceMapper.toDomain(jpa.getSource()));
        d.setLocalStartLine(jpa.getLocalStartLine());
        d.setLocalEndLine(jpa.getLocalEndLine());
        d.setSourceStartLine(jpa.getSourceStartLine());
        d.setSourceEndLine(jpa.getSourceEndLine());
        d.setSimilarityScore(jpa.getSimilarityScore());
        d.setMatchingAlgorithm(jpa.getMatchingAlgorithm());
        d.setMatchedExcerpt(jpa.getMatchedExcerpt());
        d.setCreatedAt(jpa.getCreatedAt());
        return d;
    }

    public makko.dev.infrastructure.persistence.model.ExternalCodeMatch toEntity(
            makko.dev.domain.entity.ExternalCodeMatch d) {
        if (d == null) return null;
        makko.dev.infrastructure.persistence.model.ExternalCodeMatch jpa =
                new makko.dev.infrastructure.persistence.model.ExternalCodeMatch();
        jpa.setId(d.getId());
        if (d.getSearchJob() != null) jpa.setSearchJob(internetSearchJobMapper.toEntity(d.getSearchJob()));
        if (d.getSource() != null) jpa.setSource(externalCodeSourceMapper.toEntity(d.getSource()));
        jpa.setLocalStartLine(d.getLocalStartLine());
        jpa.setLocalEndLine(d.getLocalEndLine());
        jpa.setSourceStartLine(d.getSourceStartLine());
        jpa.setSourceEndLine(d.getSourceEndLine());
        jpa.setSimilarityScore(d.getSimilarityScore());
        jpa.setMatchingAlgorithm(d.getMatchingAlgorithm());
        jpa.setMatchedExcerpt(d.getMatchedExcerpt());
        jpa.setCreatedAt(d.getCreatedAt());
        return jpa;
    }

    public List<makko.dev.domain.entity.ExternalCodeMatch> toDomainList(
            List<makko.dev.infrastructure.persistence.model.ExternalCodeMatch> l) {
        return l == null ? Collections.emptyList()
                : l.stream().map(this::toDomain).collect(Collectors.toList());
    }

    public List<makko.dev.infrastructure.persistence.model.ExternalCodeMatch> toEntityList(
            List<makko.dev.domain.entity.ExternalCodeMatch> l) {
        return l == null ? Collections.emptyList()
                : l.stream().map(this::toEntity).collect(Collectors.toList());
    }
}
