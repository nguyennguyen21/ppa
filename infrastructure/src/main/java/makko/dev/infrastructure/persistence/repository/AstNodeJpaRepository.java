package makko.dev.infrastructure.persistence.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import java.util.List;

@Repository
public interface AstNodeJpaRepository extends JpaRepository<makko.dev.infrastructure.persistence.model.AstNode, Integer> {
    List<makko.dev.infrastructure.persistence.model.AstNode> findByAstAnalysis_AstId(Integer astId);
    List<makko.dev.infrastructure.persistence.model.AstNode> findByAstAnalysis_AstIdAndNodeType(Integer astId, String nodeType);

    @Query("SELECT n FROM makko.dev.infrastructure.persistence.model.AstNode n WHERE n.astAnalysis.astId = :id AND n.parentNode IS NULL")
    List<makko.dev.infrastructure.persistence.model.AstNode> findRootNodesByAstId(@Param("id") Integer astId);

    List<makko.dev.infrastructure.persistence.model.AstNode> findByParentNode_NodeId(Integer parentNodeId);
    void deleteByAstAnalysis_AstId(Integer astId);
    long countByAstAnalysis_AstId(Integer astId);
    long countByAstAnalysis_AstIdAndNodeType(Integer astId, String nodeType);
}