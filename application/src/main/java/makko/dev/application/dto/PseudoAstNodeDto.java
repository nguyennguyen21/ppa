package makko.dev.application.dto;

import java.util.ArrayList;
import java.util.List;

/**
 * DTO đại diện một node trong cây Pseudo-AST (Scope-aware).
 * Không phải Entity JPA - chỉ dùng trung gian trước khi persist.
 */
public class PseudoAstNodeDto {

    private String nodeType;
    private String nodeValue;
    private int depthLevel;
    private int startLine;
    private int endLine;
    private String details;
    private final List<PseudoAstNodeDto> children = new ArrayList<>();

    public PseudoAstNodeDto() {}

    public PseudoAstNodeDto(String nodeType, String nodeValue, int depthLevel, int startLine) {
        this.nodeType = nodeType;
        this.nodeValue = nodeValue;
        this.depthLevel = depthLevel;
        this.startLine = startLine;
        this.endLine = startLine;
    }

    public void addChild(PseudoAstNodeDto child) {
        children.add(child);
    }

    // ========== Thống kê metrics đệ quy trên cây ==========
    public int totalNodes() {
        int count = 1;
        for (PseudoAstNodeDto c : children) count += c.totalNodes();
        return count;
    }

    public int maxDepth() {
        int max = depthLevel;
        for (PseudoAstNodeDto c : children) max = Math.max(max, c.maxDepth());
        return max;
    }

    public int leafCount() {
        if (children.isEmpty()) return 1;
        int count = 0;
        for (PseudoAstNodeDto c : children) count += c.leafCount();
        return count;
    }

    public int branchCount() {
        if (children.isEmpty()) return 0;
        int count = 1;
        for (PseudoAstNodeDto c : children) count += c.branchCount();
        return count;
    }

    // ========== Getters / Setters ==========
    public String getNodeType() { return nodeType; }
    public void setNodeType(String nodeType) { this.nodeType = nodeType; }
    public String getNodeValue() { return nodeValue; }
    public void setNodeValue(String nodeValue) { this.nodeValue = nodeValue; }
    public int getDepthLevel() { return depthLevel; }
    public void setDepthLevel(int depthLevel) { this.depthLevel = depthLevel; }
    public int getStartLine() { return startLine; }
    public void setStartLine(int startLine) { this.startLine = startLine; }
    public int getEndLine() { return endLine; }
    public void setEndLine(int endLine) { this.endLine = endLine; }
    public String getDetails() { return details; }
    public void setDetails(String details) { this.details = details; }
    public List<PseudoAstNodeDto> getChildren() { return children; }
}