package makko.dev.infrastructure.persistence.mapper;

import org.springframework.stereotype.Component;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

@Component
public class StscIlcsResultMapper {
    private final CodeSnippetMapper codeSnippetMapper;

    public StscIlcsResultMapper(CodeSnippetMapper codeSnippetMapper) {
        this.codeSnippetMapper = codeSnippetMapper;
    }

    public makko.dev.domain.entity.StscIlcsResult toDomain(makko.dev.infrastructure.persistence.model.StscIlcsResult jpa) {
        if (jpa == null) return null;
        makko.dev.domain.entity.StscIlcsResult d = new makko.dev.domain.entity.StscIlcsResult();
        d.setStscIlcsId(jpa.getStscIlcsId());
        if (jpa.getFirstSnippet() != null) d.setFirstSnippet(codeSnippetMapper.toDomain(jpa.getFirstSnippet()));
        if (jpa.getSecondSnippet() != null) d.setSecondSnippet(codeSnippetMapper.toDomain(jpa.getSecondSnippet()));
        d.setAlgorithmUsed(jpa.getAlgorithmUsed());
        d.setLongestCommonSubstring(jpa.getLongestCommonSubstring());
        d.setLcsLength(jpa.getLcsLength());
        d.setSimilarityScore(jpa.getSimilarityScore());
        d.setExecutionTimeMs(jpa.getExecutionTimeMs());
        d.setIterationCount(jpa.getIterationCount());
        d.setCreatedAt(jpa.getCreatedAt());
        return d;
    }

    public makko.dev.infrastructure.persistence.model.StscIlcsResult toEntity(makko.dev.domain.entity.StscIlcsResult d) {
        if (d == null) return null;
        makko.dev.infrastructure.persistence.model.StscIlcsResult jpa = new makko.dev.infrastructure.persistence.model.StscIlcsResult();
        jpa.setStscIlcsId(d.getStscIlcsId());
        // Chỉ set tham chiếu ID để tránh map cả graph detached (actor/...) vào persistence context.
        if (d.getFirstSnippet() != null && d.getFirstSnippet().getCodeId() != null) {
            makko.dev.infrastructure.persistence.model.CodeSnippet ref = new makko.dev.infrastructure.persistence.model.CodeSnippet();
            ref.setCodeId(d.getFirstSnippet().getCodeId());
            jpa.setFirstSnippet(ref);
        }
        if (d.getSecondSnippet() != null && d.getSecondSnippet().getCodeId() != null) {
            makko.dev.infrastructure.persistence.model.CodeSnippet ref = new makko.dev.infrastructure.persistence.model.CodeSnippet();
            ref.setCodeId(d.getSecondSnippet().getCodeId());
            jpa.setSecondSnippet(ref);
        }
        jpa.setAlgorithmUsed(d.getAlgorithmUsed());
        jpa.setLongestCommonSubstring(d.getLongestCommonSubstring());
        jpa.setLcsLength(d.getLcsLength());
        jpa.setSimilarityScore(d.getSimilarityScore());
        jpa.setExecutionTimeMs(d.getExecutionTimeMs());
        jpa.setIterationCount(d.getIterationCount());
        jpa.setCreatedAt(d.getCreatedAt());
        return jpa;
    }

    public List<makko.dev.domain.entity.StscIlcsResult> toDomainList(List<makko.dev.infrastructure.persistence.model.StscIlcsResult> l) {
        return l == null ? Collections.emptyList() : l.stream().map(this::toDomain).collect(Collectors.toList());
    }

    public List<makko.dev.infrastructure.persistence.model.StscIlcsResult> toEntityList(List<makko.dev.domain.entity.StscIlcsResult> l) {
        return l == null ? Collections.emptyList() : l.stream().map(this::toEntity).collect(Collectors.toList());
    }
}