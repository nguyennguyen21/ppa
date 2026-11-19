package makko.dev.infrastructure.parser;

import makko.dev.domain.entity.CodeSnippetToken;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CLexerParseTest {

    private CLexerParse lexer;

    @BeforeEach
    void setUp() {
        lexer = new CLexerParse();
    }

    private List<CodeSnippetToken> tokenize(String code) {
        return lexer.tokenize(code);
    }

    private List<String> tokenTypes(List<CodeSnippetToken> tokens) {
        List<String> types = new ArrayList<>();
        for (CodeSnippetToken t : tokens) {
            types.add(t.getTokenType());
        }
        return types;
    }

    @Test
    void tokenizeRecognizesKeywordsAndOperators() {
        List<CodeSnippetToken> tokens = tokenize("int add(int a, int b) { return a + b; }");

        List<String> types = tokenTypes(tokens);
        assertTrue(types.contains("TOKEN_EOF"));
        assertTrue(types.contains("INT"));
        assertTrue(types.contains("IDENTIFIER"));
        assertTrue(types.contains("LPAREN"));
        assertTrue(types.contains("COMMA"));
        assertTrue(types.contains("RPAREN"));
        assertTrue(types.contains("LBRACE"));
        assertTrue(types.contains("RETURN"));
        assertTrue(types.contains("PLUS"));
        assertTrue(types.contains("SEMICOLON"));
        assertTrue(types.contains("RBRACE"));

        // int add(int a, int b) { return a + b; } có đúng 17 token (16 ký tự + EOF).
        assertEquals(17, tokens.size());
    }

    @Test
    void tokenizeSkipsCommentsAndPreprocessorDirectives() {
        List<CodeSnippetToken> tokens = tokenize("// if (x) { for(;;) }\nint f() { return 1; } // }\n");

        List<String> types = tokenTypes(tokens);
        assertTrue(types.contains("INT"));
        assertTrue(types.contains("IDENTIFIER"));
        assertTrue(types.contains("LBRACE"));
        assertTrue(types.contains("RBRACE"));
        assertTrue(!types.contains("IF"));
        assertTrue(!types.contains("FOR"));
    }

    @Test
    void unterminatedStringLiteralIsReportedWithError() {
        List<CodeSnippetToken> tokens = tokenize("const char* s = \"abc;");

        List<String> errors = lexer.getLastLexErrors();
        assertTrue(errors.stream().anyMatch(e -> e != null && e.contains("Unterminated string literal")));
        assertNotNull(tokens.stream().filter(t -> "STRING_LITERAL".equals(t.getTokenType())).findFirst().orElse(null));
    }

    @Test
    void unterminatedCharAndRawStringLiteralsAreReported() {
        List<CodeSnippetToken> charTokens = tokenize("char c = 'a;");
        assertTrue(charTokens.size() > 0);
        assertTrue(lexer.getLastLexErrors().stream().anyMatch(e -> e != null && e.contains("Unterminated character literal")));

        List<CodeSnippetToken> rawTokens = tokenize("const char* r = R\"xyz(hello;");
        assertNotNull(rawTokens);
        List<String> rawErrors = lexer.getLastLexErrors();
        assertTrue(rawErrors.stream().anyMatch(e -> e != null && e.contains("Unterminated raw string literal")));
    }

    @Test
    void unterminatedBlockCommentIsReported() {
        List<CodeSnippetToken> tokens = tokenize("int f() { /* comment not closed");

        List<String> errors = lexer.getLastLexErrors();
        assertTrue(errors.stream().anyMatch(e -> e != null && e.contains("Unterminated block comment")));
        assertEquals(6, tokens.size()); // int f ( ) { EOF -> comment bị skip
    }

    @Test
    void unsupportedCharacterIsReportedAsLexError() {
        List<CodeSnippetToken> tokens = tokenize("int f() { int x = 10; } @");

        List<String> errors = lexer.getLastLexErrors();
        assertTrue(errors.stream().anyMatch(e -> e != null && e.contains("Unsupported character")));
        assertTrue(tokens.stream().anyMatch(t -> "UNKNOWN".equals(t.getTokenType())));
    }
}
