package makko.dev.infrastructure.persistence.mapper;

import org.springframework.stereotype.Component;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

@Component
public class PlagiarismCaseMapper {
    private final PlagiarismReportMapper reportMapper;
    private final PlagiarismMatchMapper matchMapper;
    private final ActorMapper actorMapper;

    public PlagiarismCaseMapper(PlagiarismReportMapper reportMapper, PlagiarismMatchMapper matchMapper, ActorMapper actorMapper) {
        this.reportMapper = reportMapper;
        this.matchMapper = matchMapper;
        this.actorMapper = actorMapper;
    }

    public makko.dev.domain.entity.PlagiarismCase toDomain(makko.dev.infrastructure.persistence.model.PlagiarismCase jpa) {
        if (jpa == null) return null;
        makko.dev.domain.entity.PlagiarismCase d = new makko.dev.domain.entity.PlagiarismCase();
        d.setCaseId(jpa.getCaseId());
        if (jpa.getReport() != null) d.setReport(reportMapper.toDomain(jpa.getReport()));
        if (jpa.getPlagiarismMatch() != null) d.setPlagiarismMatch(matchMapper.toDomain(jpa.getPlagiarismMatch()));
        d.setCaseType(jpa.getCaseType());
        d.setEvidenceJson(jpa.getEvidenceJson());
        d.setSeverity(jpa.getSeverity());
        d.setStatus(jpa.getStatus());
        if (jpa.getAssignedTo() != null) d.setAssignedTo(actorMapper.toDomain(jpa.getAssignedTo()));
        d.setNotes(jpa.getNotes());
        d.setCreatedAt(jpa.getCreatedAt());
        d.setUpdatedAt(jpa.getUpdatedAt());
        return d;
    }

    public makko.dev.infrastructure.persistence.model.PlagiarismCase toEntity(makko.dev.domain.entity.PlagiarismCase d) {
        if (d == null) return null;
        makko.dev.infrastructure.persistence.model.PlagiarismCase jpa = new makko.dev.infrastructure.persistence.model.PlagiarismCase();
        jpa.setCaseId(d.getCaseId());
        if (d.getReport() != null) jpa.setReport(reportMapper.toEntity(d.getReport()));
        if (d.getPlagiarismMatch() != null) jpa.setPlagiarismMatch(matchMapper.toEntity(d.getPlagiarismMatch()));
        jpa.setCaseType(d.getCaseType());
        jpa.setEvidenceJson(d.getEvidenceJson());
        jpa.setSeverity(d.getSeverity());
        jpa.setStatus(d.getStatus());
        if (d.getAssignedTo() != null) jpa.setAssignedTo(actorMapper.toEntity(d.getAssignedTo()));
        jpa.setNotes(d.getNotes());
        jpa.setCreatedAt(d.getCreatedAt());
        jpa.setUpdatedAt(d.getUpdatedAt());
        return jpa;
    }

    public List<makko.dev.domain.entity.PlagiarismCase> toDomainList(List<makko.dev.infrastructure.persistence.model.PlagiarismCase> l) {
        return l == null ? Collections.emptyList() : l.stream().map(this::toDomain).collect(Collectors.toList());
    }

    public List<makko.dev.infrastructure.persistence.model.PlagiarismCase> toEntityList(List<makko.dev.domain.entity.PlagiarismCase> l) {
        return l == null ? Collections.emptyList() : l.stream().map(this::toEntity).collect(Collectors.toList());
    }
}