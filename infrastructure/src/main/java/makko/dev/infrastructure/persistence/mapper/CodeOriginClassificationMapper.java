package makko.dev.infrastructure.persistence.mapper;

import org.springframework.stereotype.Component;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

@Component
public class CodeOriginClassificationMapper {
    private final CodeSnippetMapper codeSnippetMapper;

    public CodeOriginClassificationMapper(CodeSnippetMapper codeSnippetMapper) {
        this.codeSnippetMapper = codeSnippetMapper;
    }

    public makko.dev.domain.entity.CodeOriginClassification toDomain(makko.dev.infrastructure.persistence.model.CodeOriginClassification jpa) {
        if (jpa == null) return null;
        makko.dev.domain.entity.CodeOriginClassification d = new makko.dev.domain.entity.CodeOriginClassification();
        d.setClassificationId(jpa.getClassificationId());
        if (jpa.getCodeSnippet() != null) d.setCodeSnippet(codeSnippetMapper.toDomain(jpa.getCodeSnippet()));
        d.setAccuracy(jpa.getAccuracy());
        d.setPrecisionMacro(jpa.getPrecisionMacro());
        d.setPrecisionMicro(jpa.getPrecisionMicro());
        d.setRecall(jpa.getRecall());
        d.setF1Score(jpa.getF1Score());
        d.setInferenceTimeMs(jpa.getInferenceTimeMs());
        d.setModelUsed(jpa.getModelUsed());
        d.setModelVersion(jpa.getModelVersion());
        d.setPredictedOrigin(jpa.getPredictedOrigin());
        d.setConfidenceScore(jpa.getConfidenceScore());
        d.setCreatedAt(jpa.getCreatedAt());
        return d;
    }

    public makko.dev.infrastructure.persistence.model.CodeOriginClassification toEntity(makko.dev.domain.entity.CodeOriginClassification d) {
        if (d == null) return null;
        makko.dev.infrastructure.persistence.model.CodeOriginClassification jpa = new makko.dev.infrastructure.persistence.model.CodeOriginClassification();
        jpa.setClassificationId(d.getClassificationId());
        if (d.getCodeSnippet() != null) jpa.setCodeSnippet(codeSnippetMapper.toEntity(d.getCodeSnippet()));
        jpa.setAccuracy(d.getAccuracy());
        jpa.setPrecisionMacro(d.getPrecisionMacro());
        jpa.setPrecisionMicro(d.getPrecisionMicro());
        jpa.setRecall(d.getRecall());
        jpa.setF1Score(d.getF1Score());
        jpa.setInferenceTimeMs(d.getInferenceTimeMs());
        jpa.setModelUsed(d.getModelUsed());
        jpa.setModelVersion(d.getModelVersion());
        jpa.setPredictedOrigin(d.getPredictedOrigin());
        jpa.setConfidenceScore(d.getConfidenceScore());
        jpa.setCreatedAt(d.getCreatedAt());
        return jpa;
    }

    public List<makko.dev.domain.entity.CodeOriginClassification> toDomainList(List<makko.dev.infrastructure.persistence.model.CodeOriginClassification> l) {
        return l == null ? Collections.emptyList() : l.stream().map(this::toDomain).collect(Collectors.toList());
    }

    public List<makko.dev.infrastructure.persistence.model.CodeOriginClassification> toEntityList(List<makko.dev.domain.entity.CodeOriginClassification> l) {
        return l == null ? Collections.emptyList() : l.stream().map(this::toEntity).collect(Collectors.toList());
    }
}