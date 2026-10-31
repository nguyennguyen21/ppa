package makko.dev.domain.repository;

import makko.dev.domain.entity.AstNode;
import java.util.List;
import java.util.Optional;

public interface AstNodeRepository {
    Optional<AstNode> findById(Integer nodeId);
    List<AstNode> findByAstId(Integer astId);
    List<AstNode> findByAstIdAndNodeType(Integer astId, String nodeType);
    List<AstNode> findRootNodesByAstId(Integer astId);
    List<AstNode> findChildrenOfNode(Integer parentNodeId);
    AstNode save(AstNode node);
    List<AstNode> saveAll(List<AstNode> nodes);
    void deleteById(Integer nodeId);
    void deleteByAstId(Integer astId);
    long countByAstId(Integer astId);
    long countByAstIdAndNodeType(Integer astId, String nodeType);
    void updateParentNodeId(Integer nodeId, Integer parentNodeId);
}