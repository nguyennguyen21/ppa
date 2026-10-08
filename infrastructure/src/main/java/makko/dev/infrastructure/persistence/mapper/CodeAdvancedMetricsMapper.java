package makko.dev.infrastructure.persistence.mapper;

import org.springframework.stereotype.Component;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

@Component
public class CodeAdvancedMetricsMapper {
    private final CodeSnippetMapper codeSnippetMapper;

    public CodeAdvancedMetricsMapper(CodeSnippetMapper codeSnippetMapper) {
        this.codeSnippetMapper = codeSnippetMapper;
    }

    public makko.dev.domain.entity.CodeAdvancedMetrics toDomain(makko.dev.infrastructure.persistence.model.CodeAdvancedMetrics jpa) {
        if (jpa == null) return null;
        makko.dev.domain.entity.CodeAdvancedMetrics d = new makko.dev.domain.entity.CodeAdvancedMetrics();
        d.setMetricId(jpa.getMetricId());
        if (jpa.getCodeSnippet() != null) d.setCodeSnippet(codeSnippetMapper.toDomain(jpa.getCodeSnippet()));
        d.setLinesOfCode(jpa.getLinesOfCode());
        d.setLinesOfComment(jpa.getLinesOfComment());
        d.setLinesOfBlank(jpa.getLinesOfBlank());
        d.setCyclomaticComplexity(jpa.getCyclomaticComplexity());
        d.setHalsteadVolume(jpa.getHalsteadVolume());
        d.setHalsteadDifficulty(jpa.getHalsteadDifficulty());
        d.setHalsteadEffort(jpa.getHalsteadEffort());
        d.setMaintainabilityIndex(jpa.getMaintainabilityIndex());
        d.setCognitiveComplexity(jpa.getCognitiveComplexity());
        d.setCodeSmellCount(jpa.getCodeSmellCount());
        d.setDuplicationRatio(jpa.getDuplicationRatio());
        d.setCreatedAt(jpa.getCreatedAt());
        return d;
    }

    public makko.dev.infrastructure.persistence.model.CodeAdvancedMetrics toEntity(makko.dev.domain.entity.CodeAdvancedMetrics d) {
        if (d == null) return null;
        makko.dev.infrastructure.persistence.model.CodeAdvancedMetrics jpa = new makko.dev.infrastructure.persistence.model.CodeAdvancedMetrics();
        jpa.setMetricId(d.getMetricId());
        if (d.getCodeSnippet() != null) jpa.setCodeSnippet(codeSnippetMapper.toEntity(d.getCodeSnippet()));
        jpa.setLinesOfCode(d.getLinesOfCode());
        jpa.setLinesOfComment(d.getLinesOfComment());
        jpa.setLinesOfBlank(d.getLinesOfBlank());
        jpa.setCyclomaticComplexity(d.getCyclomaticComplexity());
        jpa.setHalsteadVolume(d.getHalsteadVolume());
        jpa.setHalsteadDifficulty(d.getHalsteadDifficulty());
        jpa.setHalsteadEffort(d.getHalsteadEffort());
        jpa.setMaintainabilityIndex(d.getMaintainabilityIndex());
        jpa.setCognitiveComplexity(d.getCognitiveComplexity());
        jpa.setCodeSmellCount(d.getCodeSmellCount());
        jpa.setDuplicationRatio(d.getDuplicationRatio());
        jpa.setCreatedAt(d.getCreatedAt());
        return jpa;
    }

    public List<makko.dev.domain.entity.CodeAdvancedMetrics> toDomainList(List<makko.dev.infrastructure.persistence.model.CodeAdvancedMetrics> l) {
        return l == null ? Collections.emptyList() : l.stream().map(this::toDomain).collect(Collectors.toList());
    }

    public List<makko.dev.infrastructure.persistence.model.CodeAdvancedMetrics> toEntityList(List<makko.dev.domain.entity.CodeAdvancedMetrics> l) {
        return l == null ? Collections.emptyList() : l.stream().map(this::toEntity).collect(Collectors.toList());
    }
}