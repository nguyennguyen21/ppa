package makko.dev.application.service.ast;

import makko.dev.domain.entity.AstNode;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Trích xuất 15 đặc trưng AST từ cây AST đã parse.
 *
 * Kết nối parser với ML pipeline (M2.2 – Bổ sung đặc trưng AST).
 * Chỉ sử dụng AST được parse thành công và có chất lượng đạt yêu cầu.
 * Parser fallback dạng Regex (Pseudo-AST) không được đánh đồng với AST đầy đủ.
 *
 * Không truy cập database; chỉ làm việc với AstNode trong bộ nhớ.
 */
public class AstFeatureExtractor {

    public static class AstFeatures {
        public int astNodeCount = 0;
        public int astDepth = 0;
        public int astBranchCount = 0;
        public int astLeafCount = 0;
        public double functionNodeRatio = 0.0;
        public double declarationRatio = 0.0;
        public double controlNodeRatio = 0.0;
        public double expressionRatio = 0.0;
        public double conditionalRatio = 0.0;
        public double loopRatio = 0.0;
        public double returnRatio = 0.0;
        public int maxControlDepth = 0;
        public double averageFunctionDepth = 0.0;
        public double operatorNodeRatio = 0.0;
        public double astNodeEntropy = 0.0;

        @Override
        public String toString() {
            return "AstFeatures{" +
                    "nodeCount=" + astNodeCount +
                    ", depth=" + astDepth +
                    ", branch=" + astBranchCount +
                    ", leaf=" + astLeafCount +
                    ", funcRatio=" + String.format("%.4f", functionNodeRatio) +
                    ", declRatio=" + String.format("%.4f", declarationRatio) +
                    ", ctrlRatio=" + String.format("%.4f", controlNodeRatio) +
                    ", exprRatio=" + String.format("%.4f", expressionRatio) +
                    ", condRatio=" + String.format("%.4f", conditionalRatio) +
                    ", loopRatio=" + String.format("%.4f", loopRatio) +
                    ", returnRatio=" + String.format("%.4f", returnRatio) +
                    ", maxCtrlDepth=" + maxControlDepth +
                    ", avgFuncDepth=" + String.format("%.4f", averageFunctionDepth) +
                    ", opRatio=" + String.format("%.4f", operatorNodeRatio) +
                    ", entropy=" + String.format("%.4f", astNodeEntropy) +
                    "}";
        }

        /**
         * Chuyển thành mảng double theo thứ tự cố định (15 phần tử).
         */
        public double[] toArray() {
            return new double[]{
                    astNodeCount, astDepth, astBranchCount, astLeafCount,
                    functionNodeRatio, declarationRatio, controlNodeRatio,
                    expressionRatio, conditionalRatio, loopRatio, returnRatio,
                    maxControlDepth, averageFunctionDepth, operatorNodeRatio,
                    astNodeEntropy
            };
        }

        /**
         * Tên các đặc trưng theo thứ tự toArray().
         */
        public static String[] featureNames() {
            return new String[]{
                    "astNodeCount", "astDepth", "astBranchCount", "astLeafCount",
                    "functionNodeRatio", "declarationRatio", "controlNodeRatio",
                    "expressionRatio", "conditionalRatio", "loopRatio", "returnRatio",
                    "maxControlDepth", "averageFunctionDepth", "operatorNodeRatio",
                    "astNodeEntropy"
            };
        }
    }

    // Phân loại node types
    private static final String[] FUNCTION_TYPES = {"FunctionDefinition", "FunctionDeclaration"};
    private static final String[] DECLARATION_TYPES = {"VariableDeclaration", "ParameterDeclaration",
            "TypeDeclaration", "DeclarationList"};
    private static final String[] CONTROL_TYPES = {"IfStatement", "WhileStatement", "ForStatement",
            "DoStatement", "SwitchStatement", "CaseStatement", "DefaultStatement"};
    private static final String[] EXPRESSION_TYPES = {"BinaryExpression", "UnaryExpression",
            "AssignmentExpression", "TernaryExpression", "FunctionCall", "RecursiveCall",
            "CastExpression", "SizeofExpression", "ArraySubscript", "MemberExpression"};
    private static final String[] CONDITIONAL_TYPES = {"IfStatement", "SwitchStatement", "TernaryExpression",
            "CaseStatement", "DefaultStatement"};
    private static final String[] LOOP_TYPES = {"WhileStatement", "ForStatement", "DoStatement"};
    private static final String[] OPERATOR_TYPES = {"BinaryExpression", "UnaryExpression"};

    /**
     * Trích xuất 15 đặc trưng AST từ cây AST.
     *
     * @param root gốc AST (phải là TranslationUnit hoặc node gốc)
     * @param isValidAst true nếu AST được parse thành công (không phải Pseudo-AST)
     * @return AstFeatures, hoặc null nếu AST không hợp lệ
     */
    public static AstFeatures extract(AstNode root, boolean isValidAst) {
        if (!isValidAst || root == null) {
            return null;
        }

        AstFeatures features = new AstFeatures();

        // Đếm tổng node, depth, branch, leaf
        int[] counts = new int[]{0, 0, 0, 0}; // nodeCount, maxDepth, branchCount, leafCount
        Map<String, Integer> typeCounts = new HashMap<>();
        int maxControlDepth = 0;
        List<Integer> functionDepths = new ArrayList<>();

        collectStats(root, 0, counts, typeCounts, functionDepths, 0, maxControlDepth);

        features.astNodeCount = counts[0];
        features.astDepth = counts[1];
        features.astBranchCount = counts[2];
        features.astLeafCount = counts[3];

        if (features.astNodeCount == 0) {
            return features;
        }

        // Tính các tỷ lệ
        features.functionNodeRatio = ratio(typeCounts, FUNCTION_TYPES, features.astNodeCount);
        features.declarationRatio = ratio(typeCounts, DECLARATION_TYPES, features.astNodeCount);
        features.controlNodeRatio = ratio(typeCounts, CONTROL_TYPES, features.astNodeCount);
        features.expressionRatio = ratio(typeCounts, EXPRESSION_TYPES, features.astNodeCount);
        features.conditionalRatio = ratio(typeCounts, CONDITIONAL_TYPES, features.astNodeCount);
        features.loopRatio = ratio(typeCounts, LOOP_TYPES, features.astNodeCount);
        features.returnRatio = (double) typeCounts.getOrDefault("ReturnStatement", 0) / features.astNodeCount;
        features.operatorNodeRatio = ratio(typeCounts, OPERATOR_TYPES, features.astNodeCount);

        // Max control depth
        features.maxControlDepth = computeMaxControlDepth(root, 0);

        // Average function depth
        if (!functionDepths.isEmpty()) {
            int sum = 0;
            for (int d : functionDepths) sum += d;
            features.averageFunctionDepth = (double) sum / functionDepths.size();
        }

        // AST node entropy (Shannon entropy của phân bố node types)
        features.astNodeEntropy = computeEntropy(typeCounts, features.astNodeCount);

        return features;
    }

    private static void collectStats(AstNode node, int depth, int[] counts,
                                     Map<String, Integer> typeCounts,
                                     List<Integer> functionDepths,
                                     int controlDepth, int maxControlDepthRef) {
        if (node == null) return;

        counts[0]++; // nodeCount
        if (depth > counts[1]) counts[1] = depth; // maxDepth

        String type = node.getNodeType();
        if (type != null && !type.isEmpty()) {
            typeCounts.merge(type, 1, Integer::sum);
        }

        boolean isBranch = node.getChildren() != null && !node.getChildren().isEmpty();
        if (isBranch) counts[2]++; // branchCount
        else counts[3]++; // leafCount

        // Track function depths
        if ("FunctionDefinition".equals(type)) {
            functionDepths.add(depth);
        }

        // Track control depth
        int newControlDepth = controlDepth;
        if (isControlType(type)) {
            newControlDepth = controlDepth + 1;
        }

        if (node.getChildren() != null) {
            for (AstNode child : node.getChildren()) {
                collectStats(child, depth + 1, counts, typeCounts, functionDepths, newControlDepth, maxControlDepthRef);
            }
        }
    }

    private static boolean isControlType(String type) {
        if (type == null) return false;
        for (String t : CONTROL_TYPES) {
            if (t.equals(type)) return true;
        }
        return false;
    }

    private static double ratio(Map<String, Integer> typeCounts, String[] types, int total) {
        if (total == 0) return 0.0;
        int sum = 0;
        for (String t : types) {
            sum += typeCounts.getOrDefault(t, 0);
        }
        return (double) sum / total;
    }

    private static int computeMaxControlDepth(AstNode node, int currentDepth) {
        if (node == null) return currentDepth;
        String type = node.getNodeType();
        int newDepth = currentDepth;
        if (isControlType(type)) {
            newDepth = currentDepth + 1;
        }
        int max = newDepth;
        if (node.getChildren() != null) {
            for (AstNode child : node.getChildren()) {
                int childMax = computeMaxControlDepth(child, newDepth);
                if (childMax > max) max = childMax;
            }
        }
        return max;
    }

    private static double computeEntropy(Map<String, Integer> typeCounts, int total) {
        if (total == 0) return 0.0;
        double entropy = 0.0;
        for (int count : typeCounts.values()) {
            if (count > 0) {
                double p = (double) count / total;
                entropy -= p * (Math.log(p) / Math.log(2));
            }
        }
        return entropy;
    }
}
