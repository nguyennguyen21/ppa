package makko.dev.application.service;

import makko.dev.domain.entity.CodeSnippet;
import makko.dev.domain.entity.CodeSnippetToken;
import makko.dev.domain.enums.TokenType;
import makko.dev.domain.repository.CodeSnippetTokenRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class TokenizationService {

    private final CodeSnippetTokenRepository tokenRepository;

    // Regex cơ bản để tách token (có thể mở rộng thêm rules cho từng ngôn ngữ cụ thể)
    private static final Pattern TOKEN_PATTERN = Pattern.compile(
            "//.*|/\\*[\\s\\S]*?\\*/|" +          // Comments
                    "\"(?:\\\\.|[^\"\\\\])*\"|" +         // String literals
                    "'(?:\\\\.|[^'\\\\])*'|" +            // Char literals
                    "\\b\\w+\\b|" +                       // Identifiers & Keywords
                    "\\d+(?:\\.\\d+)?[fFdDlL]?|" +        // Numbers
                    "[+\\-*/%=<>!&|^~?:;,.\\[\\]{}()]+|" +// Operators & Delimiters
                    "\\s+"                                // Whitespaces (để skip)
    );

    public TokenizationService(CodeSnippetTokenRepository tokenRepository) {
        this.tokenRepository = tokenRepository;
    }

    @Transactional
    public void tokenizeAndSave(CodeSnippet snippet) {
        String code = snippet.getRawContent();
        if (code == null || code.isBlank()) return;

        List<CodeSnippetToken> tokens = new ArrayList<>();
        Matcher matcher = TOKEN_PATTERN.matcher(code);

        int position = 0;
        Map<String, Integer> frequencyMap = new HashMap<>();

        while (matcher.find()) {
            String tokenStr = matcher.group().trim();
            if (tokenStr.isEmpty() || tokenStr.matches("\\s+")) continue;

            String tokenType = classifyTokenType(tokenStr);

            CodeSnippetToken token = new CodeSnippetToken();
            token.setCodeSnippet(snippet);
            token.setTokenData(tokenStr);
            token.setTokenType(String.valueOf(TokenType.valueOf(tokenType)));
            token.setTokenPosition(position++);
            token.setTokenLength(tokenStr.length());
            token.setCreatedAt(LocalDateTime.now());

            tokens.add(token);
            frequencyMap.put(tokenStr, frequencyMap.getOrDefault(tokenStr, 0) + 1);
        }

        // Gán total_token_count và token_count
        int totalTokens = tokens.size();
        for (CodeSnippetToken t : tokens) {
            t.setTotalTokenCount(totalTokens);
            t.setTokenCount(frequencyMap.get(t.getTokenData()));
            // Có thể tính toán thêm isStopWord dựa trên danh sách từ khóa của ngôn ngữ đó
            t.setIsStopWord(isStopWord(t.getTokenData(), snippet.getDetectedLanguage()));
        }

        if (!tokens.isEmpty()) {
            tokenRepository.saveAll(tokens);
        }
    }

    private String classifyTokenType(String token) {
        if (token.matches("\\b(if|else|for|while|return|class|def|func|import|public|private)\\b")) {
            return "KEYWORD";
        }
        if (token.matches("[+\\-*/%=<>!&|^~?:;,.\\[\\]{}()]+")) {
            return "OPERATOR"; // Hoặc tách nhỏ hơn thành DELIMITER, ASSIGNMENT...
        }
        if (token.matches("\\d+(?:\\.\\d+)?[fFdDlL]?")) {
            return "NUMBER";
        }
        if (token.startsWith("\"") || token.startsWith("'")) {
            return "LITERAL";
        }
        if (token.startsWith("//") || token.startsWith("/*")) {
            return "COMMENT";
        }
        return "IDENTIFIER";
    }

    private boolean isStopWord(String token, String language) {
        // Danh sách stop words cơ bản (có thể load từ DB language_profiles sau này)
        List<String> stops = List.of("the", "is", "at", "which", "on", "a", "an", "and", "or", "in", "to", "of", "for", "int", "void", "return", "if", "else");
        return stops.contains(token.toLowerCase());
    }
}