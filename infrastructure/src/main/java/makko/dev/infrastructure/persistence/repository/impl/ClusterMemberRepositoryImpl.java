package makko.dev.infrastructure.persistence.repository.impl;

import makko.dev.domain.entity.ClusterMember;
import makko.dev.domain.enums.ClusterRole;
import makko.dev.domain.repository.ClusterMemberRepository;
import makko.dev.infrastructure.persistence.mapper.ClusterMemberMapper;
import makko.dev.infrastructure.persistence.repository.ClusterMemberJpaRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

@Repository
public class ClusterMemberRepositoryImpl implements ClusterMemberRepository {

    private final ClusterMemberJpaRepository jpa;
    private final ClusterMemberMapper mapper;

    public ClusterMemberRepositoryImpl(ClusterMemberJpaRepository jpa, ClusterMemberMapper mapper) {
        this.jpa = jpa;
        this.mapper = mapper;
    }

    @Override
    public Optional<ClusterMember> findById(Integer id) {
        return jpa.findById(id).map(mapper::toDomain);
    }

    @Override
    public List<ClusterMember> findAll() {
        return mapper.toDomainList(jpa.findAll());
    }

    @Override
    public List<ClusterMember> findAll(int limit, int offset) {
        int p = limit > 0 ? offset / limit : 0;
        return mapper.toDomainList(jpa.findAll(PageRequest.of(p, Math.max(limit, 1))).getContent());
    }

    @Override
    public ClusterMember save(ClusterMember d) {
        return mapper.toDomain(jpa.save(mapper.toEntity(d)));
    }

    @Override
    @Transactional
    public List<ClusterMember> saveAll(List<ClusterMember> members) {
        if (members == null || members.isEmpty()) {
            return List.of();
        }
        List<makko.dev.infrastructure.persistence.model.ClusterMember> jpaList =
                members.stream()
                        .map(mapper::toEntity)
                        .collect(Collectors.toList());
        return mapper.toDomainList(jpa.saveAll(jpaList));
    }

    @Override
    public ClusterMember update(ClusterMember d) {
        return mapper.toDomain(jpa.save(mapper.toEntity(d)));
    }

    @Override
    public void deleteById(Integer id) {
        jpa.deleteById(id);
    }

    @Override
    public List<ClusterMember> findByClusterId(Integer id) {
        return mapper.toDomainList(jpa.findByCluster_ClusterId(id));
    }

    @Override
    public List<ClusterMember> findBySnippetId(Integer id) {
        return mapper.toDomainList(jpa.findBySnippet_CodeId(id));
    }

    @Override
    public List<ClusterMember> findByClusterIdAndRole(Integer id, ClusterRole r) {
        return mapper.toDomainList(jpa.findByCluster_ClusterIdAndRoleInCluster(id, r));
    }

    @Override
    public Optional<ClusterMember> findOriginalOfCluster(Integer id) {
        return jpa.findOriginalOfCluster(id, makko.dev.domain.enums.ClusterRole.original).map(mapper::toDomain);
    }

    @Override
    public List<ClusterMember> findSuspectsOfCluster(Integer id) {
        return mapper.toDomainList(jpa.findSuspectsOfCluster(id, makko.dev.domain.enums.ClusterRole.suspect));
    }

    @Override
    @Transactional
    public void deleteByClusterId(Integer id) {
        jpa.deleteByCluster_ClusterId(id);
    }

    @Override
    public long countByClusterId(Integer id) {
        return jpa.countByCluster_ClusterId(id);
    }

    @Override
    public long count() {
        return jpa.count();
    }
}