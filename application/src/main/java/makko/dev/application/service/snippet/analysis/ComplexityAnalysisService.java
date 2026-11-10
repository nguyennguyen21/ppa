package makko.dev.application.service.snippet.analysis;

import makko.dev.domain.entity.CodeSnippet;
import org.springframework.stereotype.Service;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.HashMap;
import java.util.Map;
import java.util.regex.Pattern;

@Service
public class ComplexityAnalysisService {

    private static final Pattern DECISION_PATTERN = Pattern.compile(
            "(?i)\\b(if|else\\s+if|for|while|do|case|catch)\\b|[&]{2}|[|]{2}|\\?"
    );
    private static final Pattern FUNCTION_PATTERN = Pattern.compile("(?i)\\b(public|private|protected|void|int|def|func)\\s+\\w+\\s*\\(");

    public Map<String, Object> analyzeComplexity(CodeSnippet snippet) {
        Map<String, Object> results = new HashMap<>();
        String code = snippet.getNormalizedContent();
        if (code == null || code.trim().isEmpty()) return results;

        // Cyclomatic Complexity = 1 + số lượng điểm quyết định
        int decisionPoints = countMatches(DECISION_PATTERN.matcher(code));
        int totalCyclomatic = 1 + decisionPoints;

        int funcCount = Math.max(1, countMatches(FUNCTION_PATTERN.matcher(code)));
        double avgCyclomatic = (double) totalCyclomatic / funcCount;

        results.put("totalCyclomaticComplexity", totalCyclomatic);
        results.put("averageCyclomaticComplexity", BigDecimal.valueOf(avgCyclomatic).setScale(2, RoundingMode.HALF_UP));

        return results;
    }

    private int countMatches(java.util.regex.Matcher matcher) {
        int count = 0;
        while (matcher.find()) count++;
        return count;
    }
}