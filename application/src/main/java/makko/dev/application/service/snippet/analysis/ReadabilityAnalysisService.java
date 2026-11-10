package makko.dev.application.service.snippet.analysis;

import makko.dev.application.service.lexer.CodeLexerService;
import makko.dev.domain.entity.CodeSnippet;
import makko.dev.domain.entity.CodeSnippetToken;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.HashMap;
import java.util.Map;
import java.util.regex.Pattern;

@Service
public class ReadabilityAnalysisService {

    private final CodeLexerService codeLexerService;
    private static final Pattern COMMENT_PATTERN = Pattern.compile("(?s)//.*?$|/\\*.*?\\*/");

    public ReadabilityAnalysisService(@Qualifier("defaultCodeLexerService") CodeLexerService codeLexerService) {
        this.codeLexerService = codeLexerService;
    }

    public Map<String, Object> analyzeReadability(CodeSnippet snippet) {
        Map<String, Object> results = new HashMap<>();
        String code = snippet.getNormalizedContent();
        if (code == null || code.isEmpty()) return results;

        // 1. Comment Count & Ratio
        int commentCount = countMatches(COMMENT_PATTERN.matcher(code));
        String[] lines = code.split("\\r?\\n");
        results.put("commentCount", commentCount);
        results.put("commentRatio", lines.length == 0 ? BigDecimal.ZERO :
                BigDecimal.valueOf((double) commentCount / lines.length).setScale(4, RoundingMode.HALF_UP));

        // 2. Average Name Length (sử dụng Lexer)
        var tokens = codeLexerService.tokenize(code);
        int totalIdLength = 0, idCount = 0;
        for (CodeSnippetToken token : tokens) {
            if ("IDENTIFIER".equalsIgnoreCase(token.getTokenType())) {
                totalIdLength += token.getTokenData().length();
                idCount++;
            }
        }

        double avgLength = idCount == 0 ? 0.0 : (double) totalIdLength / idCount;
        results.put("averageVariableNameLength", BigDecimal.valueOf(avgLength).setScale(2, RoundingMode.HALF_UP));
        results.put("averageFunctionNameLength", BigDecimal.valueOf(avgLength).setScale(2, RoundingMode.HALF_UP)); // Heuristic chung

        return results;
    }

    private int countMatches(java.util.regex.Matcher matcher) {
        int count = 0;
        while (matcher.find()) count++;
        return count;
    }
}