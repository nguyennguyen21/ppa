package makko.dev.infrastructure.persistence.repository.impl;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import makko.dev.domain.entity.AstNode;
import makko.dev.domain.repository.AstNodeRepository;
import makko.dev.infrastructure.persistence.mapper.AstNodeMapper;
import makko.dev.infrastructure.persistence.repository.AstNodeJpaRepository;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Repository
public class AstNodeRepositoryImpl implements AstNodeRepository {
    private final AstNodeJpaRepository jpa;
    private final AstNodeMapper mapper;

    // 🔥 THÊM MỚI: Inject EntityManager để fix lỗi Transient
    @PersistenceContext
    private EntityManager entityManager;

    public AstNodeRepositoryImpl(AstNodeJpaRepository jpa, AstNodeMapper mapper) {
        this.jpa = jpa;
        this.mapper = mapper;
    }

    @Override public Optional<AstNode> findById(Integer id) { return jpa.findById(id).map(mapper::toDomain); }
    @Override public List<AstNode> findByAstId(Integer id) { return mapper.toDomainList(jpa.findByAstAnalysis_AstId(id)); }
    @Override public List<AstNode> findByAstIdAndNodeType(Integer id, String t) { return mapper.toDomainList(jpa.findByAstAnalysis_AstIdAndNodeType(id, t)); }
    @Override public List<AstNode> findRootNodesByAstId(Integer id) { return mapper.toDomainList(jpa.findRootNodesByAstId(id)); }
    @Override public List<AstNode> findChildrenOfNode(Integer pid) { return mapper.toDomainList(jpa.findByParentNode_NodeId(pid)); }

    @Override
    public AstNode save(AstNode d) {
        // 1. Map từ Domain sang JPA
        makko.dev.infrastructure.persistence.model.AstNode jpaEntity = mapper.toEntity(d);

        // 🔥 FIX LỖI TRANSIENT: Đính kèm AstAnalysis vào Hibernate Session
        if (d.getAstAnalysis() != null && d.getAstAnalysis().getAstId() != null) {
            makko.dev.infrastructure.persistence.model.AstAnalysis analysisRef =
                    entityManager.getReference(makko.dev.infrastructure.persistence.model.AstAnalysis.class, d.getAstAnalysis().getAstId());
            jpaEntity.setAstAnalysis(analysisRef);
        }

        // 🔥 FIX LỖI TRANSIENT: Đính kèm ParentNode vào Hibernate Session
        if (d.getParentNode() != null && d.getParentNode().getNodeId() != null) {
            makko.dev.infrastructure.persistence.model.AstNode parentRef =
                    entityManager.getReference(makko.dev.infrastructure.persistence.model.AstNode.class, d.getParentNode().getNodeId());
            jpaEntity.setParentNode(parentRef);
        } else {
            jpaEntity.setParentNode(null); // Node gốc (Root)
        }

        // 2. Lưu xuống DB
        makko.dev.infrastructure.persistence.model.AstNode savedJpa = jpa.save(jpaEntity);

        // 3. Map ngược về Domain và đồng bộ ID
        AstNode result = mapper.toDomain(savedJpa);
        if (result != null && savedJpa.getNodeId() != null) {
            result.setNodeId(savedJpa.getNodeId());
            d.setNodeId(savedJpa.getNodeId()); // Sync ID ngược về object domain gốc để các hàm sau dùng
        }
        return result;
    }

    @Override
    public List<AstNode> saveAll(List<AstNode> list) {
        // 🔥 FIX LỖI TRANSIENT CHO BATCH SAVE
        List<makko.dev.infrastructure.persistence.model.AstNode> jpaEntities = new ArrayList<>();

        for (AstNode d : list) {
            makko.dev.infrastructure.persistence.model.AstNode jpaEntity = mapper.toEntity(d);

            if (d.getAstAnalysis() != null && d.getAstAnalysis().getAstId() != null) {
                makko.dev.infrastructure.persistence.model.AstAnalysis analysisRef =
                        entityManager.getReference(makko.dev.infrastructure.persistence.model.AstAnalysis.class, d.getAstAnalysis().getAstId());
                jpaEntity.setAstAnalysis(analysisRef);
            }

            if (d.getParentNode() != null && d.getParentNode().getNodeId() != null) {
                makko.dev.infrastructure.persistence.model.AstNode parentRef =
                        entityManager.getReference(makko.dev.infrastructure.persistence.model.AstNode.class, d.getParentNode().getNodeId());
                jpaEntity.setParentNode(parentRef);
            } else {
                jpaEntity.setParentNode(null);
            }
            jpaEntities.add(jpaEntity);
        }

        // Lưu hàng loạt xuống DB
        List<makko.dev.infrastructure.persistence.model.AstNode> savedJpaList = jpa.saveAll(jpaEntities);

        // Map ngược về Domain và đồng bộ ID
        List<AstNode> result = new ArrayList<>();
        for (int i = 0; i < list.size(); i++) {
            AstNode domainNode = list.get(i);
            makko.dev.infrastructure.persistence.model.AstNode savedJpa = savedJpaList.get(i);

            AstNode mappedDomain = mapper.toDomain(savedJpa);
            if (mappedDomain != null && savedJpa.getNodeId() != null) {
                mappedDomain.setNodeId(savedJpa.getNodeId());
                domainNode.setNodeId(savedJpa.getNodeId()); // Sync ID ngược về object domain gốc
            }
            result.add(mappedDomain);
        }
        return result;
    }

    @Override public void deleteById(Integer id) { jpa.deleteById(id); }
    @Override @Transactional public void deleteByAstId(Integer id) { jpa.deleteByAstAnalysis_AstId(id); }
    @Override public long countByAstId(Integer id) { return jpa.countByAstAnalysis_AstId(id); }
    @Override public long countByAstIdAndNodeType(Integer id, String t) { return jpa.countByAstAnalysis_AstIdAndNodeType(id, t); }

    @Override
    @Transactional
    public void updateParentNodeId(Integer nodeId, Integer parentNodeId) {
        if (nodeId == null || parentNodeId == null) {
            return;
        }
        // Sử dụng JPQL update trực tiếp, tránh việc mapper tạo ra transient entity cho parent
        entityManager.createQuery(
                        "UPDATE AstNode n SET n.parentNode = :parent WHERE n.nodeId = :id"
                )
                .setParameter("parent", entityManager.getReference(makko.dev.infrastructure.persistence.model.AstNode.class, parentNodeId))
                .setParameter("id", nodeId)
                .executeUpdate();
    }
}