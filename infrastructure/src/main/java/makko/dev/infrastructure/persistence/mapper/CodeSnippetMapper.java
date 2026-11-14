package makko.dev.infrastructure.persistence.mapper;

import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Component;

import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

@Component
public class CodeSnippetMapper {
    @Lazy
    private final ActorMapper actorMapper;
    public CodeSnippetMapper(@Lazy ActorMapper actorMapper) {
        this.actorMapper = actorMapper;
    }



    public makko.dev.domain.entity.CodeSnippet toDomain(makko.dev.infrastructure.persistence.model.CodeSnippet jpa) {
        if (jpa == null) return null;
        makko.dev.domain.entity.CodeSnippet d = new makko.dev.domain.entity.CodeSnippet();
        d.setCodeId(jpa.getCodeId());
        d.setLanguage(jpa.getLanguage());
        d.setLanguageVersion(jpa.getLanguageVersion());
        d.setDetectedLanguage(jpa.getDetectedLanguage());
        d.setLanguageConfidence(jpa.getLanguageConfidence());
        d.setDetectionMethod(jpa.getDetectionMethod());
        // language_family is resolved through the normalized `language` reference.
        // Mapper co the chay ngoai session (scheduler, async backfill) -> thu doc
        // va bo qua neu proxy chua khoi tao duoc. Trong session (vi du export
        // dataset) proxy se duoc khoi tao binh thuong.
        if (jpa.getLanguageRef() != null) {
            try {
                d.setLanguageFamily(jpa.getLanguageRef().getLanguageFamily());
            } catch (org.hibernate.LazyInitializationException ignored) {
                // detached: khong co session de load language family
            }
        }
        d.setStudentName(jpa.getStudentName());
        d.setAlgorithmName(jpa.getAlgorithmName());
        d.setAlgorithmType(jpa.getAlgorithmType());
        d.setProblemName(jpa.getProblemName());
        d.setDigest(jpa.getDigest());
        d.setInsertedAt(jpa.getInsertedAt());
        // Tranh vong lap vo han: chi gan actorId (va actorType), khong map toan bo Actor.
        // Thu doc actorCode/actorType trong session; bo qua neu mapper chay detached.
        if (jpa.getActor() != null) {
            makko.dev.domain.entity.Actor stub = new makko.dev.domain.entity.Actor();
            stub.setActorId(jpa.getActor().getActorId());
            try {
                stub.setActorCode(jpa.getActor().getActorCode());
                stub.setActorType(jpa.getActor().getActorType());
            } catch (org.hibernate.LazyInitializationException ignored) {
                // detached: chi giu actorId
            }
            d.setActor(stub);
        }
        d.setFilePath(jpa.getFilePath());
        d.setFileName(jpa.getFileName());
        d.setFileSizeBytes(jpa.getFileSizeBytes());
        d.setRawContent(jpa.getRawContent());
        d.setNormalizedContent(jpa.getNormalizedContent());
        d.setSubmissionBatch(jpa.getSubmissionBatch());
        d.setAssignmentId(jpa.getAssignmentId());
        d.setStatus(jpa.getStatus());
        d.setProcessingNotes(jpa.getProcessingNotes());
        d.setCreatedAt(jpa.getCreatedAt());
        d.setUpdatedAt(jpa.getUpdatedAt());
        return d;
    }

    public makko.dev.infrastructure.persistence.model.CodeSnippet toEntity(makko.dev.domain.entity.CodeSnippet d) {
        if (d == null) return null;
        makko.dev.infrastructure.persistence.model.CodeSnippet jpa = new makko.dev.infrastructure.persistence.model.CodeSnippet();
        jpa.setCodeId(d.getCodeId());
        jpa.setLanguage(d.getLanguage());
        jpa.setLanguageVersion(d.getLanguageVersion());
        jpa.setDetectedLanguage(d.getDetectedLanguage());
        jpa.setLanguageConfidence(d.getLanguageConfidence());
        jpa.setDetectionMethod(d.getDetectionMethod());
        jpa.setStudentName(d.getStudentName());
        jpa.setAlgorithmName(d.getAlgorithmName());
        jpa.setAlgorithmType(d.getAlgorithmType());
        jpa.setProblemName(d.getProblemName());
        jpa.setDigest(d.getDigest());
        jpa.setInsertedAt(d.getInsertedAt());
        if (d.getActor() != null) jpa.setActor(actorMapper.toEntity(d.getActor()));
        jpa.setFilePath(d.getFilePath());
        jpa.setFileName(d.getFileName());
        jpa.setFileSizeBytes(d.getFileSizeBytes());
        jpa.setRawContent(d.getRawContent());
        jpa.setNormalizedContent(d.getNormalizedContent());
        jpa.setSubmissionBatch(d.getSubmissionBatch());
        jpa.setAssignmentId(d.getAssignmentId());
        jpa.setStatus(d.getStatus());
        jpa.setProcessingNotes(d.getProcessingNotes());
        jpa.setCreatedAt(d.getCreatedAt());
        jpa.setUpdatedAt(d.getUpdatedAt());
        return jpa;
    }

    public List<makko.dev.domain.entity.CodeSnippet> toDomainList(List<makko.dev.infrastructure.persistence.model.CodeSnippet> l) {
        return l == null ? Collections.emptyList() : l.stream().map(this::toDomain).collect(Collectors.toList());
    }

    public List<makko.dev.infrastructure.persistence.model.CodeSnippet> toEntityList(List<makko.dev.domain.entity.CodeSnippet> l) {
        return l == null ? Collections.emptyList() : l.stream().map(this::toEntity).collect(Collectors.toList());
    }
}