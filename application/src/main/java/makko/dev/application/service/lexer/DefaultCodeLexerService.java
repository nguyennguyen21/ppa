package makko.dev.application.service.lexer;

import makko.dev.domain.entity.CodeSnippetToken;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Implementation mặc định của CodeLexerService sử dụng Regex.
 * Phù hợp cho phân tích stylometry đa ngôn ngữ (Java, C#, C++, Python cơ bản).
 */
@Service
@Primary
public class DefaultCodeLexerService implements CodeLexerService {

    // Regex pattern để tokenize mã nguồn thành các nhóm có ý nghĩa
    private static final Pattern TOKEN_PATTERN = Pattern.compile(
            "(?s)//.*?$|/\\*.*?\\*/|" +               // 1. Comments (Single & Multi-line)
                    "\"(?:\\\\.|[^\\\\\"])*\"|" +             // 2. String literals
                    "'(?:\\\\.|[^\\\\'])*'|" +                // 3. Char literals
                    "\\b(?:public|private|protected|static|final|abstract|class|interface|enum|void|int|double|float|char|boolean|long|short|byte|if|else|for|while|do|switch|case|default|break|continue|return|try|catch|finally|throw|throws|new|this|super|import|package|namespace|using|def|lambda|true|false|null)\\b|" + // 4. Keywords
                    "\\b[a-zA-Z_]\\w*\\b|" +                  // 5. Identifiers
                    "\\b\\d+(?:\\.\\d+)?[fFdDlL]?\\b|" +      // 6. Numbers
                    "[+\\-*/%=<>!&|^~?:]+|" +                 // 7. Operators
                    "[{}()\\[\\];,.]" +                       // 8. Separators
                    "\\s+"                                    // 9. Whitespace
    );

    private static final List<String> KEYWORDS = List.of(
            "public", "private", "protected", "static", "final", "abstract",
            "class", "interface", "enum", "void", "int", "double", "float",
            "char", "boolean", "long", "short", "byte", "if", "else", "for",
            "while", "do", "switch", "case", "default", "break", "continue",
            "return", "try", "catch", "finally", "throw", "throws", "new",
            "this", "super", "import", "package", "namespace", "using", "def",
            "true", "false", "null", "lambda",
            // C/C++ keywords & standard library
            "std", "cout", "cin", "cerr", "clog", "endl", "vector", "string",
            "map", "set", "list", "queue", "stack", "deque", "array", "pair",
            "tuple", "include", "template", "typename", "nullptr", "new",
            "delete", "operator", "friend", "virtual", "override", "const",
            "constexpr", "auto", "decltype", "sizeof", "typeid", "try", "catch",
            "throw", "NULL", "iostream", "fstream", "algorithm", "utility",
            "memory", "cstdio", "cstdlib", "cmath", "class",
            "struct", "public", "private", "protected", "virtual", "override"
    );

    @Override
    public List<CodeSnippetToken> tokenize(String content) {
        List<CodeSnippetToken> tokens = new ArrayList<>();
        if (content == null || content.trim().isEmpty()) {
            return tokens;
        }

        Matcher matcher = TOKEN_PATTERN.matcher(content);
        int position = 0;
        int line = 1;
        int col = 1;

        while (matcher.find()) {
            // Advance line/col for any characters skipped between previous token and this match
            int gapStart = position;
            int gapEnd = matcher.start();
            for (int i = gapStart; i < gapEnd; i++) {
                char ch = content.charAt(i);
                if (ch == '\n') { line++; col = 1; }
                else if (ch == '\r') { /* handled with \n */ }
                else { col++; }
            }
            position = gapEnd;

            String tokenData = matcher.group();

            // Bỏ qua whitespace để tập trung vào token có ý nghĩa (giúp giảm noise cho AST và Token analysis)
            if (tokenData.trim().isEmpty()) {
                // advance line/col for the whitespace token itself
                for (int i = 0; i < tokenData.length(); i++) {
                    char ch = tokenData.charAt(i);
                    if (ch == '\n') { line++; col = 1; }
                    else if (ch == '\r') { }
                    else { col++; }
                }
                position += tokenData.length();
                continue;
            }

            String tokenType = determineTokenType(tokenData);

            CodeSnippetToken token = new CodeSnippetToken();
            token.setTokenData(tokenData);
            token.setTokenType(tokenType);
            token.setTokenPosition(position);
            token.setLineNumber(line);
            token.setColumnNumber(col);

            tokens.add(token);

            // advance line/col for the token
            for (int i = 0; i < tokenData.length(); i++) {
                char ch = tokenData.charAt(i);
                if (ch == '\n') { line++; col = 1; }
                else if (ch == '\r') { }
                else { col++; }
            }
            position += tokenData.length();
        }

        return tokens;
    }

    /**
     * Phân loại token dựa trên định dạng của nó.
     */
    private String determineTokenType(String data) {
        if (data.startsWith("//") || data.startsWith("/*")) {
            return "COMMENT";
        }
        if (data.startsWith("\"") || data.startsWith("'")) {
            return "LITERAL";
        }
        if (KEYWORDS.contains(data.toLowerCase())) {
            return "KEYWORD";
        }
        if (data.matches("\\b\\d+(?:\\.\\d+)?[fFdDlL]?\\b")) {
            return "NUMBER";
        }
        if (data.matches("[+\\-*/%=<>!&|^~?:]+")) {
            return "OPERATOR";
        }
        if (data.matches("[{}()\\[\\];,.]")) {
            return "SEPARATOR";
        }
        // Mặc định là IDENTIFIER
        return "IDENTIFIER";
    }
}