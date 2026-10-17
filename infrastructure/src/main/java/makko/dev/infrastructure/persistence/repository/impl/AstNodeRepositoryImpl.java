package makko.dev.infrastructure.persistence.repository.impl;

import makko.dev.domain.entity.AstNode;
import makko.dev.domain.repository.AstNodeRepository;
import makko.dev.infrastructure.persistence.mapper.AstNodeMapper;
import makko.dev.infrastructure.persistence.repository.AstNodeJpaRepository;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Repository
public class AstNodeRepositoryImpl implements AstNodeRepository {
    private final AstNodeJpaRepository jpa;
    private final AstNodeMapper mapper;

    public AstNodeRepositoryImpl(AstNodeJpaRepository jpa, AstNodeMapper mapper) {
        this.jpa = jpa;
        this.mapper = mapper;
    }

    @Override public Optional<AstNode> findById(Integer id) { return jpa.findById(id).map(mapper::toDomain); }
    @Override public List<AstNode> findByAstId(Integer id) { return mapper.toDomainList(jpa.findByAstAnalysis_AstId(id)); }
    @Override public List<AstNode> findByAstIdAndNodeType(Integer id, String t) { return mapper.toDomainList(jpa.findByAstAnalysis_AstIdAndNodeType(id, t)); }
    @Override public List<AstNode> findRootNodesByAstId(Integer id) { return mapper.toDomainList(jpa.findRootNodesByAstId(id)); }
    @Override public List<AstNode> findChildrenOfNode(Integer pid) { return mapper.toDomainList(jpa.findByParentNode_NodeId(pid)); }
    @Override public AstNode save(AstNode d) { return mapper.toDomain(jpa.save(mapper.toEntity(d))); }
    @Override public List<AstNode> saveAll(List<AstNode> list) { return mapper.toDomainList(jpa.saveAll(mapper.toEntityList(list))); }
    @Override public void deleteById(Integer id) { jpa.deleteById(id); }
    @Override @Transactional public void deleteByAstId(Integer id) { jpa.deleteByAstAnalysis_AstId(id); }
    @Override public long countByAstId(Integer id) { return jpa.countByAstAnalysis_AstId(id); }
    @Override public long countByAstIdAndNodeType(Integer id, String t) { return jpa.countByAstAnalysis_AstIdAndNodeType(id, t); }
}