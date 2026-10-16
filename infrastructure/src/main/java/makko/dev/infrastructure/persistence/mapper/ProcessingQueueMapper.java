package makko.dev.infrastructure.persistence.mapper;

import org.springframework.stereotype.Component;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

@Component
public class ProcessingQueueMapper {
    private final CodeSnippetMapper codeSnippetMapper;

    public ProcessingQueueMapper(CodeSnippetMapper codeSnippetMapper) {
        this.codeSnippetMapper = codeSnippetMapper;
    }

    public makko.dev.domain.entity.ProcessingQueue toDomain(makko.dev.infrastructure.persistence.model.ProcessingQueue jpa) {
        if (jpa == null) return null;
        makko.dev.domain.entity.ProcessingQueue d = new makko.dev.domain.entity.ProcessingQueue();
        d.setQueueId(jpa.getQueueId());
        if (jpa.getCodeSnippet() != null) d.setCodeSnippet(codeSnippetMapper.toDomain(jpa.getCodeSnippet()));
        d.setPriority(jpa.getPriority());
        d.setStatus(jpa.getStatus());
        d.setRetryCount(jpa.getRetryCount());
        d.setMaxRetries(jpa.getMaxRetries());
        d.setAssignedTo(jpa.getAssignedTo());
        d.setStartedAt(jpa.getStartedAt());
        d.setFinishedAt(jpa.getFinishedAt());
        d.setErrorMessage(jpa.getErrorMessage());
        d.setCreatedAt(jpa.getCreatedAt());
        d.setUpdatedAt(jpa.getUpdatedAt());
        return d;
    }

    public makko.dev.infrastructure.persistence.model.ProcessingQueue toEntity(makko.dev.domain.entity.ProcessingQueue d) {
        if (d == null) return null;
        makko.dev.infrastructure.persistence.model.ProcessingQueue jpa = new makko.dev.infrastructure.persistence.model.ProcessingQueue();
        jpa.setQueueId(d.getQueueId());
        if (d.getCodeSnippet() != null) jpa.setCodeSnippet(codeSnippetMapper.toEntity(d.getCodeSnippet()));
        jpa.setPriority(d.getPriority());
        jpa.setStatus(d.getStatus());
        jpa.setRetryCount(d.getRetryCount());
        jpa.setMaxRetries(d.getMaxRetries());
        jpa.setAssignedTo(d.getAssignedTo());
        jpa.setStartedAt(d.getStartedAt());
        jpa.setFinishedAt(d.getFinishedAt());
        jpa.setErrorMessage(d.getErrorMessage());
        jpa.setCreatedAt(d.getCreatedAt());
        jpa.setUpdatedAt(d.getUpdatedAt());
        return jpa;
    }

    public List<makko.dev.domain.entity.ProcessingQueue> toDomainList(List<makko.dev.infrastructure.persistence.model.ProcessingQueue> l) {
        return l == null ? Collections.emptyList() : l.stream().map(this::toDomain).collect(Collectors.toList());
    }

    public List<makko.dev.infrastructure.persistence.model.ProcessingQueue> toEntityList(List<makko.dev.domain.entity.ProcessingQueue> l) {
        return l == null ? Collections.emptyList() : l.stream().map(this::toEntity).collect(Collectors.toList());
    }
}