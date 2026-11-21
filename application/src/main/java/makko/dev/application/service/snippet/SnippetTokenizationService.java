package makko.dev.application.service.snippet;

import makko.dev.domain.entity.CodeSnippet;
import makko.dev.domain.entity.CodeSnippetToken;
import makko.dev.domain.repository.CodeSnippetTokenRepository;
import makko.dev.application.service.lexer.CodeLexerService;
import makko.dev.application.service.snippet.TokenStopWordService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
public class SnippetTokenizationService {

    private static final Logger log = LoggerFactory.getLogger(SnippetTokenizationService.class);

    private final CodeSnippetTokenRepository tokenRepository;
    private final CodeLexerService codeLexerService;
    private final TokenStopWordService tokenStopWordService;

    public SnippetTokenizationService(CodeSnippetTokenRepository tokenRepository, CodeLexerService codeLexerService, TokenStopWordService tokenStopWordService) {
        this.tokenRepository = tokenRepository;
        this.codeLexerService = codeLexerService;
        this.tokenStopWordService = tokenStopWordService;
    }

    public void updateTokensForSnippet(CodeSnippet snippet) {
        if (snippet == null) {
            log.warn("Cannot update tokens: snippet is null");
            return;
        }

        String sourceCode = snippet.getNormalizedContent();
        if (sourceCode == null || sourceCode.isBlank()) {
            log.warn("Cannot update tokens: normalizedContent is null/empty for snippet {}",
                    snippet.getCodeId());
            return;
        }

        Integer codeId = snippet.getCodeId();
        if (codeId == null) {
            log.warn("Cannot update tokens: snippet has no codeId");
            return;
        }

        Integer currentMaxVersion = tokenRepository.findMaxTokenVersionByCodeSnippetId(codeId);
        int newTokenVersion = (currentMaxVersion == null ? 0 : currentMaxVersion) + 1;

        List<CodeSnippetToken> rawTokens = codeLexerService.tokenize(sourceCode);
        if (rawTokens == null || rawTokens.isEmpty()) {
            log.warn("Lexer returned no tokens for snippet {}", codeId);
            tokenRepository.deleteByCodeSnippetId(codeId);
            return;
        }

        int totalTokenCount = rawTokens.size();
        Map<String, Integer> tokenFrequency = calculateTokenFrequency(rawTokens);

        for (int i = 0; i < totalTokenCount; i++) {
            CodeSnippetToken token = rawTokens.get(i);
            token.setTokenPosition(i);
            token.setTotalTokenCount(totalTokenCount);
            token.setTokenVersion(newTokenVersion);

            String key = token.getTokenType() + ":" + token.getTokenData();
            token.setTokenCount(tokenFrequency.getOrDefault(key, 0));
            token.setIsStopWord(tokenStopWordService.isStopWord(token));
        }

        tokenRepository.deleteByCodeSnippetId(codeId);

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
            if (token == null) {
                continue;
            }
            String key = token.getTokenType() + ":" + token.getTokenData();
            frequency.merge(key, 1, Integer::sum);
        }
        return frequency;
    }
}
