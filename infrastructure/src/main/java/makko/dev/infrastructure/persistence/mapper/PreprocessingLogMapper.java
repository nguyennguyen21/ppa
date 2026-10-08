package makko.dev.infrastructure.persistence.mapper;

import org.springframework.stereotype.Component;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

@Component
public class PreprocessingLogMapper {
    private final CodeSnippetMapper codeSnippetMapper;

    public PreprocessingLogMapper(CodeSnippetMapper codeSnippetMapper) {
        this.codeSnippetMapper = codeSnippetMapper;
    }

    public makko.dev.domain.entity.PreprocessingLog toDomain(makko.dev.infrastructure.persistence.model.PreprocessingLog jpa) {
        if (jpa == null) return null;
        makko.dev.domain.entity.PreprocessingLog d = new makko.dev.domain.entity.PreprocessingLog();
        d.setLogId(jpa.getLogId());
        if (jpa.getCodeSnippet() != null) d.setCodeSnippet(codeSnippetMapper.toDomain(jpa.getCodeSnippet()));
        d.setOriginalLines(jpa.getOriginalLines());
        d.setProcessedLines(jpa.getProcessedLines());
        d.setOriginalChars(jpa.getOriginalChars());
        d.setProcessedChars(jpa.getProcessedChars());
        d.setTokenCount(jpa.getTokenCount());
        d.setUniqueTokenCount(jpa.getUniqueTokenCount());
        d.setCommentLinesRemoved(jpa.getCommentLinesRemoved());
        d.setWhitespaceNormalized(jpa.getWhitespaceNormalized());
        d.setIdentifiersNormalized(jpa.getIdentifiersNormalized());
        d.setProgramStyle(jpa.getProgramStyle());
        d.setProcessingTimeMs(jpa.getProcessingTimeMs());
        d.setPreprocessingVersion(jpa.getPreprocessingVersion());
        d.setNotes(jpa.getNotes());
        d.setCreatedAt(jpa.getCreatedAt());
        return d;
    }

    public makko.dev.infrastructure.persistence.model.PreprocessingLog toEntity(makko.dev.domain.entity.PreprocessingLog d) {
        if (d == null) return null;
        makko.dev.infrastructure.persistence.model.PreprocessingLog jpa = new makko.dev.infrastructure.persistence.model.PreprocessingLog();
        jpa.setLogId(d.getLogId());
        if (d.getCodeSnippet() != null) jpa.setCodeSnippet(codeSnippetMapper.toEntity(d.getCodeSnippet()));
        jpa.setOriginalLines(d.getOriginalLines());
        jpa.setProcessedLines(d.getProcessedLines());
        jpa.setOriginalChars(d.getOriginalChars());
        jpa.setProcessedChars(d.getProcessedChars());
        jpa.setTokenCount(d.getTokenCount());
        jpa.setUniqueTokenCount(d.getUniqueTokenCount());
        jpa.setCommentLinesRemoved(d.getCommentLinesRemoved());
        jpa.setWhitespaceNormalized(d.getWhitespaceNormalized());
        jpa.setIdentifiersNormalized(d.getIdentifiersNormalized());
        jpa.setProgramStyle(d.getProgramStyle());
        jpa.setProcessingTimeMs(d.getProcessingTimeMs());
        jpa.setPreprocessingVersion(d.getPreprocessingVersion());
        jpa.setNotes(d.getNotes());
        jpa.setCreatedAt(d.getCreatedAt());
        return jpa;
    }

    public List<makko.dev.domain.entity.PreprocessingLog> toDomainList(List<makko.dev.infrastructure.persistence.model.PreprocessingLog> l) {
        return l == null ? Collections.emptyList() : l.stream().map(this::toDomain).collect(Collectors.toList());
    }

    public List<makko.dev.infrastructure.persistence.model.PreprocessingLog> toEntityList(List<makko.dev.domain.entity.PreprocessingLog> l) {
        return l == null ? Collections.emptyList() : l.stream().map(this::toEntity).collect(Collectors.toList());
    }
}