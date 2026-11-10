package makko.dev.application.service.snippet.analysis;

import makko.dev.domain.entity.CodeSnippet;
import org.springframework.stereotype.Service;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.HashMap;
import java.util.Map;

@Service
public class FormattingAnalysisService {

    public Map<String, Object> analyzeFormatting(CodeSnippet snippet) {
        Map<String, Object> results = new HashMap<>();
        String code = snippet.getNormalizedContent();

        if (code == null || code.isEmpty()) {
            results.put("whitespaceRatio", BigDecimal.ZERO);
            return results;
        }

        int totalChars = code.length();
        int whitespaceChars = 0;
        for (char c : code.toCharArray()) {
            if (Character.isWhitespace(c)) whitespaceChars++;
        }

        double ratio = (double) whitespaceChars / totalChars;
        results.put("whitespaceRatio", BigDecimal.valueOf(ratio).setScale(4, RoundingMode.HALF_UP));

        return results;
    }
}