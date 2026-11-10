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
public class NamingConsistencyService {

    private final CodeLexerService codeLexerService;

    private static final Pattern CAMEL = Pattern.compile("^[a-z][a-zA-Z0-9]*$");
    private static final Pattern PASCAL = Pattern.compile("^[A-Z][a-zA-Z0-9]*$");
    private static final Pattern UPPER_SNAKE = Pattern.compile("^[A-Z_][A-Z0-9_]*$");

    public NamingConsistencyService(@Qualifier("defaultCodeLexerService") CodeLexerService codeLexerService) {
        this.codeLexerService = codeLexerService;
    }

    public Map<String, Object> analyzeNamingConsistency(CodeSnippet snippet) {
        Map<String, Object> results = new HashMap<>();
        var tokens = codeLexerService.tokenize(snippet.getNormalizedContent());

        int camelCount = 0, pascalCount = 0, upperSnakeCount = 0, totalIdentifiers = 0;

        for (CodeSnippetToken token : tokens) {
            if ("IDENTIFIER".equalsIgnoreCase(token.getTokenType())) {
                String name = token.getTokenData();
                totalIdentifiers++;
                if (CAMEL.matcher(name).matches()) camelCount++;
                else if (PASCAL.matcher(name).matches()) pascalCount++;
                else if (UPPER_SNAKE.matcher(name).matches()) upperSnakeCount++;
            }
        }

        if (totalIdentifiers == 0) {
            results.put("variableNamingConsistency", BigDecimal.ONE);
            results.put("functionNamingConsistency", BigDecimal.ONE);
            results.put("classNamingConsistency", BigDecimal.ONE);
            results.put("constantNamingConsistency", BigDecimal.ONE);
            return results;
        }

        // Heuristic: Giả định camelCase là biến/hàm, PascalCase là class, UPPER_SNAKE là hằng số
        results.put("variableNamingConsistency", calculateRatio(camelCount, totalIdentifiers));
        results.put("functionNamingConsistency", calculateRatio(camelCount + pascalCount, totalIdentifiers));
        results.put("classNamingConsistency", calculateRatio(pascalCount, Math.max(1, totalIdentifiers / 10)));
        results.put("constantNamingConsistency", calculateRatio(upperSnakeCount, Math.max(1, totalIdentifiers / 10)));

        return results;
    }

    private BigDecimal calculateRatio(int num, int den) {
        return den == 0 ? BigDecimal.ONE : BigDecimal.valueOf((double) num / den).setScale(2, RoundingMode.HALF_UP);
    }
}