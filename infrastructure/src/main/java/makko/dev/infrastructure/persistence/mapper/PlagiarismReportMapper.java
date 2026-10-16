package makko.dev.infrastructure.persistence.mapper;

import org.springframework.stereotype.Component;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

@Component
public class PlagiarismReportMapper {
    private final ActorMapper actorMapper;

    public PlagiarismReportMapper(ActorMapper actorMapper) {
        this.actorMapper = actorMapper;
    }

    public makko.dev.domain.entity.PlagiarismReport toDomain(makko.dev.infrastructure.persistence.model.PlagiarismReport jpa) {
        if (jpa == null) return null;
        makko.dev.domain.entity.PlagiarismReport d = new makko.dev.domain.entity.PlagiarismReport();
        d.setPlagiarismReportsId(jpa.getPlagiarismReportsId());
        d.setReportName(jpa.getReportName());
        d.setAssignmentId(jpa.getAssignmentId());
        d.setTotalCodesnippetsSubmissions(jpa.getTotalCodesnippetsSubmissions());
        d.setTotalCodesnippetsComparisons(jpa.getTotalCodesnippetsComparisons());
        d.setTotalUniqueComparisons(jpa.getTotalUniqueComparisons());
        d.setPlagiarism(jpa.getPlagiarism());
        d.setAvgPlagiarism(jpa.getAvgPlagiarism());
        d.setInnocent(jpa.getInnocent());
        d.setSuspiciousCount(jpa.getSuspiciousCount());
        d.setConfirmedCount(jpa.getConfirmedCount());
        d.setExecutionTimeMs(jpa.getExecutionTimeMs());
        if (jpa.getGeneratedBy() != null) d.setGeneratedBy(actorMapper.toDomain(jpa.getGeneratedBy()));
        d.setReportJson(jpa.getReportJson());
        d.setCreatedAt(jpa.getCreatedAt());
        d.setUpdatedAt(jpa.getUpdatedAt());
        return d;
    }

    public makko.dev.infrastructure.persistence.model.PlagiarismReport toEntity(makko.dev.domain.entity.PlagiarismReport d) {
        if (d == null) return null;
        makko.dev.infrastructure.persistence.model.PlagiarismReport jpa = new makko.dev.infrastructure.persistence.model.PlagiarismReport();
        jpa.setPlagiarismReportsId(d.getPlagiarismReportsId());
        jpa.setReportName(d.getReportName());
        jpa.setAssignmentId(d.getAssignmentId());
        jpa.setTotalCodesnippetsSubmissions(d.getTotalCodesnippetsSubmissions());
        jpa.setTotalCodesnippetsComparisons(d.getTotalCodesnippetsComparisons());
        jpa.setTotalUniqueComparisons(d.getTotalUniqueComparisons());
        jpa.setPlagiarism(d.getPlagiarism());
        jpa.setAvgPlagiarism(d.getAvgPlagiarism());
        jpa.setInnocent(d.getInnocent());
        jpa.setSuspiciousCount(d.getSuspiciousCount());
        jpa.setConfirmedCount(d.getConfirmedCount());
        jpa.setExecutionTimeMs(d.getExecutionTimeMs());
        if (d.getGeneratedBy() != null) jpa.setGeneratedBy(actorMapper.toEntity(d.getGeneratedBy()));
        jpa.setReportJson(d.getReportJson());
        jpa.setCreatedAt(d.getCreatedAt());
        jpa.setUpdatedAt(d.getUpdatedAt());
        return jpa;
    }

    public List<makko.dev.domain.entity.PlagiarismReport> toDomainList(List<makko.dev.infrastructure.persistence.model.PlagiarismReport> l) {
        return l == null ? Collections.emptyList() : l.stream().map(this::toDomain).collect(Collectors.toList());
    }

    public List<makko.dev.infrastructure.persistence.model.PlagiarismReport> toEntityList(List<makko.dev.domain.entity.PlagiarismReport> l) {
        return l == null ? Collections.emptyList() : l.stream().map(this::toEntity).collect(Collectors.toList());
    }
}