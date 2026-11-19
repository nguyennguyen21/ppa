package makko.dev.application.service.ast;

import makko.dev.application.dto.result.ParseResult;
import makko.dev.domain.entity.AstNode;

import java.util.ArrayList;
import java.util.List;

/**
 * Đánh giá chất lượng parse: Parse Success Rate, AST node count, thời gian parse,
 * tỷ lệ lỗi. Dùng cho nghiên cứu PPA (Sprint 4).
 *
 * Không truy cập database; chỉ làm việc với ParseResult và AstNode trong bộ nhớ.
 */
public class AstQualityEvaluator {

    public static class ParseMetrics {
        public int totalSamples = 0;
        public int successCount = 0;
        public int recoveredCount = 0;
        public int failedCount = 0;
        public int pseudoCount = 0;
        public long totalParseTimeMs = 0;
        public long totalNodeCount = 0;
        public int totalErrorCount = 0;
        public List<String> errors = new ArrayList<>();

        public double getParseSuccessRate() {
            return totalSamples == 0 ? 0.0 : (double) successCount / totalSamples;
        }

        public double getAverageParseTimeMs() {
            return totalSamples == 0 ? 0.0 : (double) totalParseTimeMs / totalSamples;
        }

        public double getAverageNodeCount() {
            return totalSamples == 0 ? 0.0 : (double) totalNodeCount / totalSamples;
        }

        public double getAverageErrorCount() {
            return totalSamples == 0 ? 0.0 : (double) totalErrorCount / totalSamples;
        }

        @Override
        public String toString() {
            return "ParseMetrics{" +
                    "total=" + totalSamples +
                    ", success=" + successCount +
                    ", recovered=" + recoveredCount +
                    ", failed=" + failedCount +
                    ", successRate=" + String.format("%.2f", getParseSuccessRate() * 100) + "%" +
                    ", avgTime=" + String.format("%.2f", getAverageParseTimeMs()) + "ms" +
                    ", avgNodes=" + String.format("%.2f", getAverageNodeCount()) +
                    ", avgErrors=" + String.format("%.2f", getAverageErrorCount()) +
                    "}";
        }
    }

    /**
     * Đánh giá một mẫu mã nguồn đã parse.
     *
     * @param result ParseResult từ AstParserService.parse()
     * @param isPseudoAst true nếu kết quả đến từ Pseudo-AST (Regex fallback)
     * @return trạng thái phân loại: VALID_AST, RECOVERED_AST, FAILED_PARSE, PSEUDO_AST
     */
    public static String classifyParseState(ParseResult result, boolean isPseudoAst) {
        if (isPseudoAst) return "PSEUDO_AST";
        if (result == null || result.getAst() == null) return "FAILED_PARSE";
        if (result.getErrors() == null || result.getErrors().isEmpty()) return "VALID_AST";
        return "RECOVERED_AST";
    }

    /**
     * Tính số node trong AST (đệ quy).
     */
    public static int countNodes(AstNode node) {
        if (node == null) return 0;
        int count = 1;
        if (node.getChildren() != null) {
            for (AstNode child : node.getChildren()) {
                count += countNodes(child);
            }
        }
        return count;
    }

    /**
     * Đánh giá một mẫu và cập nhật metrics.
     */
    public static void evaluateSample(ParseMetrics metrics, ParseResult result, boolean isPseudoAst) {
        metrics.totalSamples++;
        String state = classifyParseState(result, isPseudoAst);
        switch (state) {
            case "VALID_AST":
                metrics.successCount++;
                break;
            case "RECOVERED_AST":
                metrics.recoveredCount++;
                break;
            case "FAILED_PARSE":
                metrics.failedCount++;
                break;
            case "PSEUDO_AST":
                metrics.pseudoCount++;
                break;
        }
        if (result != null) {
            metrics.totalParseTimeMs += result.getParseTimeMs();
            metrics.totalNodeCount += countNodes(result.getAst());
            if (result.getErrors() != null) {
                metrics.totalErrorCount += result.getErrors().size();
                metrics.errors.addAll(result.getErrors());
            }
        }
    }

    /**
     * Đánh giá AST Node Precision/Recall so với AST tham chiếu.
     *
     * So sánh tập hợp node type giữa AST thực tế và AST tham chiếu.
     * Trả về [precision, recall, f1].
     */
    public static double[] computeNodePrecisionRecall(AstNode actual, AstNode reference) {
        List<String> actualTypes = new ArrayList<>();
        List<String> refTypes = new ArrayList<>();
        collectNodeTypes(actual, actualTypes);
        collectNodeTypes(reference, refTypes);

        if (actualTypes.isEmpty() && refTypes.isEmpty()) {
            return new double[]{1.0, 1.0, 1.0};
        }
        if (actualTypes.isEmpty() || refTypes.isEmpty()) {
            return new double[]{0.0, 0.0, 0.0};
        }

        // Count matches (multiset intersection)
        List<String> refCopy = new ArrayList<>(refTypes);
        int matches = 0;
        for (String type : actualTypes) {
            if (refCopy.remove(type)) {
                matches++;
            }
        }

        double precision = (double) matches / actualTypes.size();
        double recall = (double) matches / refTypes.size();
        double f1 = (precision + recall == 0) ? 0.0 : 2 * precision * recall / (precision + recall);
        return new double[]{precision, recall, f1};
    }

    private static void collectNodeTypes(AstNode node, List<String> types) {
        if (node == null) return;
        if (node.getNodeType() != null && !node.getNodeType().isEmpty()) {
            types.add(node.getNodeType());
        }
        if (node.getChildren() != null) {
            for (AstNode child : node.getChildren()) {
                collectNodeTypes(child, types);
            }
        }
    }
}
