package makko.dev.application.service.snippet.analysis;

import makko.dev.domain.entity.CodeSnippet;
import org.springframework.stereotype.Service;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.HashMap;
import java.util.Map;
import java.util.regex.Pattern;

@Service
public class CodeStructureAnalysisService {

    private static final Pattern NAMESPACE_PATTERN = Pattern.compile("(?i)\\b(package|namespace)\\b");
    private static final Pattern INDENT_PATTERN = Pattern.compile("^(\\s+)");

    public Map<String, Object> analyzeStructure(CodeSnippet snippet) {
        Map<String, Object> results = new HashMap<>();
        String code = snippet.getNormalizedContent();
        if (code == null || code.trim().isEmpty()) return results;

        String[] lines = code.split("\\r?\\n");

        // 1. Namespace Count
        int namespaceCount = countMatches(NAMESPACE_PATTERN.matcher(code));
        results.put("namespaceCount", namespaceCount);

        // 2. Nesting Depth (Max & Avg)
        int maxDepth = 0, currentDepth = 0, totalDepth = 0, depthCount = 0;
        for (char c : code.toCharArray()) {
            if (c == '{') {
                currentDepth++;
                maxDepth = Math.max(maxDepth, currentDepth);
                totalDepth += currentDepth;
                depthCount++;
            } else if (c == '}') {
                currentDepth = Math.max(0, currentDepth - 1);
            }
        }
        results.put("maxNestingDepth", maxDepth);
        results.put("averageNestingDepth", depthCount == 0 ? 0.0 : (double) totalDepth / depthCount);

        // 3. Function Length (Heuristic: total lines / function count)
        int funcCount = countMatches(java.util.regex.Pattern.compile("(?i)\\b(public|private|protected|void|int|def|func)\\s+\\w+\\s*\\(").matcher(code));
        results.put("averageFunctionLength", funcCount > 0 ? (double) lines.length / funcCount : 0.0);
        results.put("maxFunctionLength", lines.length); // Fallback heuristic

        // 4. Indentation Consistency
        results.put("indentationConsistency", calculateIndentationConsistency(lines));

        // 5. Expression Statement Count (Heuristic: lines with semicolons)
        int exprCount = 0;
        for (String line : lines) {
            if (line.contains(";") && !line.trim().startsWith("//")) exprCount++;
        }
        results.put("expressionStatementCount", exprCount);

        return results;
    }

    private int countMatches(java.util.regex.Matcher matcher) {
        int count = 0;
        while (matcher.find()) count++;
        return count;
    }

    private BigDecimal calculateIndentationConsistency(String[] lines) {
        java.util.Map<Integer, Integer> indentFreq = new java.util.HashMap<>();
        int indentedLines = 0;
        for (String line : lines) {
            if (line.trim().isEmpty()) continue;
            java.util.regex.Matcher m = INDENT_PATTERN.matcher(line);
            if (m.find()) {
                int spaces = m.group(1).length();
                int level = spaces / 4; // Chuẩn hóa theo 4 spaces
                indentFreq.merge(level, 1, Integer::sum);
                indentedLines++;
            }
        }
        if (indentedLines == 0) return BigDecimal.ONE;
        int maxFreq = indentFreq.values().stream().max(Integer::compareTo).orElse(1);
        return BigDecimal.valueOf((double) maxFreq / indentedLines).setScale(2, RoundingMode.HALF_UP);
    }
}