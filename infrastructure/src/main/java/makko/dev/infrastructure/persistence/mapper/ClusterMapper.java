package makko.dev.infrastructure.persistence.mapper;

import org.springframework.stereotype.Component;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

@Component
public class ClusterMapper {
    private final PlagiarismReportMapper reportMapper;

    public ClusterMapper(PlagiarismReportMapper reportMapper) {
        this.reportMapper = reportMapper;
    }

    public makko.dev.domain.entity.Cluster toDomain(makko.dev.infrastructure.persistence.model.Cluster jpa) {
        if (jpa == null) return null;
        makko.dev.domain.entity.Cluster d = new makko.dev.domain.entity.Cluster();
        d.setClusterId(jpa.getClusterId());
        if (jpa.getReport() != null) d.setReport(reportMapper.toDomain(jpa.getReport()));
        d.setClusterName(jpa.getClusterName());
        d.setClusterAlgorithm(jpa.getClusterAlgorithm());
        d.setAverageSimilarity(jpa.getAverageSimilarity());
        d.setMemberCount(jpa.getMemberCount());
        d.setDensity(jpa.getDensity());
        d.setIsSuspicious(jpa.getIsSuspicious());
        d.setCreatedAt(jpa.getCreatedAt());
        d.setUpdatedAt(jpa.getUpdatedAt());
        return d;
    }

    public makko.dev.infrastructure.persistence.model.Cluster toEntity(makko.dev.domain.entity.Cluster d) {
        if (d == null) return null;
        makko.dev.infrastructure.persistence.model.Cluster jpa = new makko.dev.infrastructure.persistence.model.Cluster();
        jpa.setClusterId(d.getClusterId());
        if (d.getReport() != null) jpa.setReport(reportMapper.toEntity(d.getReport()));
        jpa.setClusterName(d.getClusterName());
        jpa.setClusterAlgorithm(d.getClusterAlgorithm());
        jpa.setAverageSimilarity(d.getAverageSimilarity());
        jpa.setMemberCount(d.getMemberCount());
        jpa.setDensity(d.getDensity());
        jpa.setIsSuspicious(d.getIsSuspicious());
        jpa.setCreatedAt(d.getCreatedAt());
        jpa.setUpdatedAt(d.getUpdatedAt());
        return jpa;
    }

    public List<makko.dev.domain.entity.Cluster> toDomainList(List<makko.dev.infrastructure.persistence.model.Cluster> l) {
        return l == null ? Collections.emptyList() : l.stream().map(this::toDomain).collect(Collectors.toList());
    }

    public List<makko.dev.infrastructure.persistence.model.Cluster> toEntityList(List<makko.dev.domain.entity.Cluster> l) {
        return l == null ? Collections.emptyList() : l.stream().map(this::toEntity).collect(Collectors.toList());
    }
}