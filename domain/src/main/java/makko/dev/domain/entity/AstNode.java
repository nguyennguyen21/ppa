package makko.dev.domain.entity;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public class AstNode {

    private Integer nodeId;
    private AstAnalysis astAnalysis;
    private String nodeType;
    private String nodeValue;
    private AstNode parentNode;
    private List<AstNode> children = new ArrayList<>();
    private Integer depthLevel;
    private Integer positionStart;
    private Integer positionEnd;
    private Integer lineNumber;
    private Integer childrenCount;
    private String nodeHash;
    private String details;
    private LocalDateTime createdAt;

    public AstNode() {}

    public Integer getNodeId() { return nodeId; }
    public void setNodeId(Integer nodeId) { this.nodeId = nodeId; }

    public AstAnalysis getAstAnalysis() { return astAnalysis; }
    public void setAstAnalysis(AstAnalysis astAnalysis) { this.astAnalysis = astAnalysis; }

    public String getNodeType() { return nodeType; }
    public void setNodeType(String nodeType) { this.nodeType = nodeType; }

    public String getNodeValue() { return nodeValue; }
    public void setNodeValue(String nodeValue) { this.nodeValue = nodeValue; }

    public AstNode getParentNode() { return parentNode; }
    public void setParentNode(AstNode parentNode) { this.parentNode = parentNode; }

    public List<AstNode> getChildren() { return children; }
    public void setChildren(List<AstNode> children) { this.children = children; }

    public Integer getDepthLevel() { return depthLevel; }
    public void setDepthLevel(Integer depthLevel) { this.depthLevel = depthLevel; }

    public Integer getPositionStart() { return positionStart; }
    public void setPositionStart(Integer positionStart) { this.positionStart = positionStart; }

    public Integer getPositionEnd() { return positionEnd; }
    public void setPositionEnd(Integer positionEnd) { this.positionEnd = positionEnd; }
    public Integer getLineNumber() { return lineNumber; }
    public void setLineNumber(Integer lineNumber) { this.lineNumber = lineNumber; }

    public Integer getChildrenCount() { return childrenCount; }
    public void setChildrenCount(Integer childrenCount) { this.childrenCount = childrenCount; }

    // equals/hashCode by id (for Set dedup in AST-CC filterDescendants)
    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        AstNode other = (AstNode) o;
        return nodeId != null && nodeId.equals(other.nodeId);
    }

    @Override
    public int hashCode() {
        return nodeId != null ? nodeId.hashCode() : System.identityHashCode(this);
    }

    public String getNodeHash() { return nodeHash; }
    public void setNodeHash(String nodeHash) { this.nodeHash = nodeHash; }

    public String getDetails() { return details; }
    public void setDetails(String details) { this.details = details; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}