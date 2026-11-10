package makko.dev.application.service.lexer;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import makko.dev.domain.entity.CodeSnippet;
import makko.dev.domain.entity.CodeSnippetToken;
import makko.dev.domain.repository.CodeSnippetRepository;
import makko.dev.domain.repository.CodeSnippetTokenRepository;    
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Slf4j
@Service
@RequiredArgsConstructor
@SuppressWarnings({"unused", "SpellCheckingInspection"})
public class CodeSnippetTokenUpdateService {

    private final CodeLexerService codeLexerService;
    private final CodeSnippetTokenRepository tokenRepository;   // <-- Dùng Interface
    private final CodeSnippetRepository snippetRepository;      // <-- Dùng Interface

    private static final Set<String> STOP_WORDS = Set.of(
            "int", "void", "char", "float", "double", "long", "short", "unsigned", "signed",
            "const", "static", "auto", "register", "extern", "volatile", "return", "if", "else",
            "{", "}", "(", ")", "[", "]", ";", ",", ":", "::"
    );

    @Transactional
    public void updateTokensForSnippet(Integer codeId, String sourceCode) {
        if (codeId == null || sourceCode == null || sourceCode.trim().isEmpty()) {
            log.warn("Cannot update tokens: codeId or sourceCode is null/empty");
            return;
        }

        // 1. Lấy version hiện tại cao nhất
        Integer currentMaxVersion = tokenRepository.findMaxTokenVersionByCodeSnippetId(codeId);
        int newTokenVersion = (currentMaxVersion == null ? 0 : currentMaxVersion) + 1;

        // 2. Gọi Lexer
        List<CodeSnippetToken> rawTokens = codeLexerService.tokenize(sourceCode);
        int totalTokenCount = rawTokens.size();

        // 3. Tính toán tần suất
        Map<String, Integer> tokenFrequency = calculateTokenFrequency(rawTokens);

        // 4. Làm giàu thông tin (Enrichment)
        for (int i = 0; i < totalTokenCount; i++) {
            CodeSnippetToken token = rawTokens.get(i);
            token.setTokenPosition(i);
            token.setTotalTokenCount(totalTokenCount);
            token.setTokenVersion(newTokenVersion);

            String key = token.getTokenType() + ":" + token.getTokenData();
            token.setTokenCount(tokenFrequency.get(key));
            token.setIsStopWord(isStopWord(token));
        }

        // 5. Xóa dữ liệu cũ và lưu dữ liệu mới
        tokenRepository.deleteByCodeSnippetId(codeId); // <-- Đã sửa tên method cho khớp

        CodeSnippet snippet = snippetRepository.findById(codeId)
                .orElseThrow(() -> new RuntimeException("CodeSnippet not found with id: " + codeId));

        for (CodeSnippetToken token : rawTokens) {
            token.setCodeSnippet(snippet);
        }

        tokenRepository.saveAll(rawTokens);

        log.info("Updated tokens for codeId: {}. New version: {}, Total tokens: {}",
                codeId, newTokenVersion, totalTokenCount);
    }

    private Map<String, Integer> calculateTokenFrequency(List<CodeSnippetToken> tokens) {
        Map<String, Integer> frequency = new HashMap<>();
        for (CodeSnippetToken token : tokens) {
            String key = token.getTokenType() + ":" + token.getTokenData();
            frequency.put(key, frequency.getOrDefault(key, 0) + 1);
        }
        return frequency;
    }

    private boolean isStopWord(CodeSnippetToken token) {
        return STOP_WORDS.contains(token.getTokenData()) ||
                token.getTokenType().equals("SEMICOLON") ||
                token.getTokenType().equals("LBRACE") ||
                token.getTokenType().equals("RBRACE") ||
                token.getTokenType().equals("LPAREN") ||
                token.getTokenType().equals("RPAREN");
    }
}