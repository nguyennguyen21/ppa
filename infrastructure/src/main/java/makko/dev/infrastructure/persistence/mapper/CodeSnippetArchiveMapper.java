package makko.dev.infrastructure.persistence.mapper;

import org.springframework.stereotype.Component;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

@Component
public class CodeSnippetArchiveMapper {
    public makko.dev.domain.entity.CodeSnippetArchive toDomain(makko.dev.infrastructure.persistence.model.CodeSnippetArchive jpa) {
        if (jpa == null) return null;
        makko.dev.domain.entity.CodeSnippetArchive d = new makko.dev.domain.entity.CodeSnippetArchive();
        d.setCodeId(jpa.getCodeId());
        d.setLanguage(jpa.getLanguage());
        d.setStudentName(jpa.getStudentName());
        d.setFileName(jpa.getFileName());
        d.setAssignmentId(jpa.getAssignmentId());
        d.setStatus(jpa.getStatus());
        d.setArchivedAt(jpa.getArchivedAt());
        d.setOriginalCreatedAt(jpa.getOriginalCreatedAt());
        return d;
    }

    public makko.dev.infrastructure.persistence.model.CodeSnippetArchive toEntity(makko.dev.domain.entity.CodeSnippetArchive d) {
        if (d == null) return null;
        makko.dev.infrastructure.persistence.model.CodeSnippetArchive jpa = new makko.dev.infrastructure.persistence.model.CodeSnippetArchive();
        jpa.setCodeId(d.getCodeId());
        jpa.setLanguage(d.getLanguage());
        jpa.setStudentName(d.getStudentName());
        jpa.setFileName(d.getFileName());
        jpa.setAssignmentId(d.getAssignmentId());
        jpa.setStatus(d.getStatus());
        jpa.setArchivedAt(d.getArchivedAt());
        jpa.setOriginalCreatedAt(d.getOriginalCreatedAt());
        return jpa;
    }

    public List<makko.dev.domain.entity.CodeSnippetArchive> toDomainList(List<makko.dev.infrastructure.persistence.model.CodeSnippetArchive> l) {
        return l == null ? Collections.emptyList() : l.stream().map(this::toDomain).collect(Collectors.toList());
    }

    public List<makko.dev.infrastructure.persistence.model.CodeSnippetArchive> toEntityList(List<makko.dev.domain.entity.CodeSnippetArchive> l) {
        return l == null ? Collections.emptyList() : l.stream().map(this::toEntity).collect(Collectors.toList());
    }
}