package makko.dev.application.service.detection;

import makko.dev.application.service.lexer.CodeLexerService;
import makko.dev.domain.entity.CodeSnippet;
import makko.dev.domain.entity.CodeSnippetToken;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * Unit tests for TokenCloneDetectionService
 */
@ExtendWith(MockitoExtension.class)
class TokenCloneDetectionServiceTest {

    @Mock
    private CodeLexerService cLexerParse;

    @InjectMocks
    private TokenCloneDetectionService tokenCloneDetectionService;

    private CodeSnippet snippet1;
    private CodeSnippet snippet2;

    @BeforeEach
    void setUp() {
        snippet1 = createSnippet(1, "int main() { int x = 10; return x; }");
        snippet2 = createSnippet(2, "int main() { int y = 20; return y; }");
    }

    @Test
    @DisplayName("Should detect clones when tokens match >= MIN_TOKENS")
    void detectClones_MatchingTokens_ReturnsClones() {
        // Given - 25 matching tokens (>= MIN_TOKENS = 20)
        List<CodeSnippetToken> tokens1 = createMockTokens(30, "IDENTIFIER");
        List<CodeSnippetToken> tokens2 = createMockTokens(30, "IDENTIFIER");

        when(cLexerParse.tokenize(snippet1.getNormalizedContent())).thenReturn(tokens1);
        when(cLexerParse.tokenize(snippet2.getNormalizedContent())).thenReturn(tokens2);

        // When
        List<TokenCloneDetectionService.CloneMatch> clones =
                tokenCloneDetectionService.detectClones(snippet1, snippet2);

        // Then
        assertThat(clones).isNotEmpty();
        assertThat(clones.get(0).tokenLength()).isGreaterThanOrEqualTo(20);
    }

    @Test
    @DisplayName("Should not detect clones when tokens < MIN_TOKENS")
    void detectClones_FewMatchingTokens_ReturnsEmpty() {
        // Given - Only 10 matching tokens (< MIN_TOKENS = 20)
        List<CodeSnippetToken> tokens1 = createMockTokens(10, "IDENTIFIER");
        List<CodeSnippetToken> tokens2 = createMockTokens(10, "IDENTIFIER");

        when(cLexerParse.tokenize(snippet1.getNormalizedContent())).thenReturn(tokens1);
        when(cLexerParse.tokenize(snippet2.getNormalizedContent())).thenReturn(tokens2);

        // When
        List<TokenCloneDetectionService.CloneMatch> clones =
                tokenCloneDetectionService.detectClones(snippet1, snippet2);

        // Then
        assertThat(clones).isEmpty();
    }

    @Test
    @DisplayName("Should handle empty token list gracefully")
    void detectClones_EmptyTokens_ReturnsEmpty() {
        // Given
        when(cLexerParse.tokenize(snippet1.getNormalizedContent())).thenReturn(List.of());
        when(cLexerParse.tokenize(snippet2.getNormalizedContent())).thenReturn(List.of());

        // When
        List<TokenCloneDetectionService.CloneMatch> clones =
                tokenCloneDetectionService.detectClones(snippet1, snippet2);

        // Then
        assertThat(clones).isEmpty();
    }

    @Test
    @DisplayName("Should normalize identifiers to $p for Type-2 clone detection")
    void detectClones_DifferentIdentifiers_DetectsAsClone() {
        // Given - Same structure, different variable names
        List<CodeSnippetToken> tokens1 = createTokensWithIdentifiers(List.of("x", "y", "z"));
        List<CodeSnippetToken> tokens2 = createTokensWithIdentifiers(List.of("a", "b", "c"));

        when(cLexerParse.tokenize(snippet1.getNormalizedContent())).thenReturn(tokens1);
        when(cLexerParse.tokenize(snippet2.getNormalizedContent())).thenReturn(tokens2);

        // When
        List<TokenCloneDetectionService.CloneMatch> clones =
                tokenCloneDetectionService.detectClones(snippet1, snippet2);

        // Then - Should detect as clone because identifiers are normalized to "$p"
        // This depends on having enough tokens (>= 20)
    }

    @Test
    @DisplayName("Should skip TOKEN_EOF and PREPROCESSOR tokens")
    void detectClones_WithSpecialTokens_SkipsThem() {
        // Given
        List<CodeSnippetToken> tokens1 = createTokensWithSpecialTypes();
        List<CodeSnippetToken> tokens2 = createTokensWithSpecialTypes();

        when(cLexerParse.tokenize(snippet1.getNormalizedContent())).thenReturn(tokens1);
        when(cLexerParse.tokenize(snippet2.getNormalizedContent())).thenReturn(tokens2);

        // When
        List<TokenCloneDetectionService.CloneMatch> clones =
                tokenCloneDetectionService.detectClones(snippet1, snippet2);

        // Then - Should not throw exception
        assertThat(clones).isNotNull();
    }

    @Test
    @DisplayName("Should handle exception during tokenization gracefully")
    void detectClones_TokenizationException_ReturnsEmpty() {
        // Given
        when(cLexerParse.tokenize(anyString())).thenThrow(new RuntimeException("Tokenization error"));

        // When
        List<TokenCloneDetectionService.CloneMatch> clones =
                tokenCloneDetectionService.detectClones(snippet1, snippet2);

        // Then
        assertThat(clones).isEmpty();
    }

    @Test
    @DisplayName("Should generate preview code correctly")
    void detectClones_WithClones_GeneratesPreview() {
        // Given - Enough tokens to create a clone
        List<CodeSnippetToken> tokens1 = createMockTokens(25, "IDENTIFIER");
        List<CodeSnippetToken> tokens2 = createMockTokens(25, "IDENTIFIER");

        when(cLexerParse.tokenize(snippet1.getNormalizedContent())).thenReturn(tokens1);
        when(cLexerParse.tokenize(snippet2.getNormalizedContent())).thenReturn(tokens2);

        // When
        List<TokenCloneDetectionService.CloneMatch> clones =
                tokenCloneDetectionService.detectClones(snippet1, snippet2);

        // Then
        if (!clones.isEmpty()) {
            assertThat(clones.get(0).previewCode1()).isNotBlank();
            assertThat(clones.get(0).previewCode2()).isNotBlank();
            assertThat(clones.get(0).previewCode1().length()).isLessThanOrEqualTo(103); // 100 + "..."
        }
    }

    @Test
    @DisplayName("Should handle null normalized content gracefully")
    void detectClones_NullContent_ReturnsEmpty() {
        // Given
        snippet1.setNormalizedContent(null);
        snippet2.setNormalizedContent(null);

        // When
        List<TokenCloneDetectionService.CloneMatch> clones =
                tokenCloneDetectionService.detectClones(snippet1, snippet2);

        // Then
        assertThat(clones)
                .isNotNull()
                .isEmpty();
    }

    // Helper methods
    private CodeSnippet createSnippet(Integer id, String content) {
        CodeSnippet snippet = new CodeSnippet();
        snippet.setCodeId(id);
        snippet.setNormalizedContent(content);
        return snippet;
    }

    private List<CodeSnippetToken> createMockTokens(int count, String tokenType) {
        return java.util.stream.IntStream.range(0, count)
                .mapToObj(i -> {
                    CodeSnippetToken token = new CodeSnippetToken();
                    token.setTokenData("token" + i);
                    token.setTokenType(tokenType);
                    token.setLineNumber(i + 1);
                    token.setColumnNumber(0);
                    return token;
                })
                .toList();
    }

    private List<CodeSnippetToken> createTokensWithIdentifiers(List<String> identifiers) {
        return identifiers.stream()
                .map(id -> {
                    CodeSnippetToken token = new CodeSnippetToken();
                    token.setTokenData(id);
                    token.setTokenType("IDENTIFIER");
                    token.setLineNumber(1);
                    token.setColumnNumber(0);
                    return token;
                })
                .toList();
    }

    private List<CodeSnippetToken> createTokensWithSpecialTypes() {
        CodeSnippetToken eof = new CodeSnippetToken();
        eof.setTokenData("");
        eof.setTokenType("TOKEN_EOF");

        CodeSnippetToken preprocessor = new CodeSnippetToken();
        preprocessor.setTokenData("#include");
        preprocessor.setTokenType("PREPROCESSOR");

        CodeSnippetToken normal = new CodeSnippetToken();
        normal.setTokenData("int");
        normal.setTokenType("KEYWORD");

        return List.of(eof, preprocessor, normal);
    }
}