package makko.dev.infrastructure.persistence.mapper;

import org.springframework.stereotype.Component;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

@Component
public class ClusterMemberMapper {
    private final ClusterMapper clusterMapper;
    private final CodeSnippetMapper codeSnippetMapper;

    public ClusterMemberMapper(ClusterMapper clusterMapper, CodeSnippetMapper codeSnippetMapper) {
        this.clusterMapper = clusterMapper;
        this.codeSnippetMapper = codeSnippetMapper;
    }

    public makko.dev.domain.entity.ClusterMember toDomain(makko.dev.infrastructure.persistence.model.ClusterMember jpa) {
        if (jpa == null) return null;
        makko.dev.domain.entity.ClusterMember d = new makko.dev.domain.entity.ClusterMember();
        d.setClusterMemberId(jpa.getClusterMemberId());
        if (jpa.getCluster() != null) d.setCluster(clusterMapper.toDomain(jpa.getCluster()));
        if (jpa.getSnippet() != null) d.setSnippet(codeSnippetMapper.toDomain(jpa.getSnippet()));
        d.setRoleInCluster(jpa.getRoleInCluster());
        d.setSimilarityToCenter(jpa.getSimilarityToCenter());
        d.setJoinedAt(jpa.getJoinedAt());
        return d;
    }

    public makko.dev.infrastructure.persistence.model.ClusterMember toEntity(makko.dev.domain.entity.ClusterMember d) {
        if (d == null) return null;
        makko.dev.infrastructure.persistence.model.ClusterMember jpa = new makko.dev.infrastructure.persistence.model.ClusterMember();
        jpa.setClusterMemberId(d.getClusterMemberId());
        if (d.getCluster() != null) jpa.setCluster(clusterMapper.toEntity(d.getCluster()));
        if (d.getSnippet() != null) jpa.setSnippet(codeSnippetMapper.toEntity(d.getSnippet()));
        jpa.setRoleInCluster(d.getRoleInCluster());
        jpa.setSimilarityToCenter(d.getSimilarityToCenter());
        jpa.setJoinedAt(d.getJoinedAt());
        return jpa;
    }

    public List<makko.dev.domain.entity.ClusterMember> toDomainList(List<makko.dev.infrastructure.persistence.model.ClusterMember> l) {
        return l == null ? Collections.emptyList() : l.stream().map(this::toDomain).collect(Collectors.toList());
    }

    public List<makko.dev.infrastructure.persistence.model.ClusterMember> toEntityList(List<makko.dev.domain.entity.ClusterMember> l) {
        return l == null ? Collections.emptyList() : l.stream().map(this::toEntity).collect(Collectors.toList());
    }
}
