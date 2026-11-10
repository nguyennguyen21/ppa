package makko.dev.application.service.snippet.analysis;

import makko.dev.application.service.lexer.CodeLexerService;
import makko.dev.domain.entity.CodeSnippet;
import makko.dev.domain.entity.CodeSnippetToken;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

@Service
public class IdentifierAnalysisService {

    private static final Logger log = LoggerFactory.getLogger(IdentifierAnalysisService.class);

    private final CodeLexerService codeLexerService;

    // ✅ FIX LỖI AUTOWIRE: Dùng @Qualifier để chỉ định rõ bean "defaultCodeLexerService"
    public IdentifierAnalysisService(@Qualifier("defaultCodeLexerService") CodeLexerService codeLexerService) {
        this.codeLexerService = codeLexerService;
    }

    public Map<String, Object> analyzeIdentifiers(CodeSnippet snippet) {
        Map<String, Object> results = new HashMap<>();

        try {
            int uniqueIdentifierCount = countUniqueIdentifiers(snippet.getNormalizedContent());
            results.put("uniqueIdentifierCount", uniqueIdentifierCount);

        } catch (Exception e) {
            log.error("Error analyzing identifiers for snippet {}: {}", snippet.getCodeId(), e.getMessage());
            results.put("uniqueIdentifierCount", 0);
        }

        return results;
    }

    private int countUniqueIdentifiers(String codeContent) {
        Set<String> uniqueIdentifiers = new HashSet<>();

        // Gọi Lexer để tách code
        var tokens = codeLexerService.tokenize(codeContent);

        // Chỉ đếm các token có type là IDENTIFIER
        for (CodeSnippetToken token : tokens) {
            if ("IDENTIFIER".equalsIgnoreCase(token.getTokenType())) {
                uniqueIdentifiers.add(token.getTokenData());
            }
        }

        return uniqueIdentifiers.size();
    }
}