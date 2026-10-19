package makko.dev.infrastructure.parser;

import makko.dev.domain.entity.CodeSnippetToken;
import makko.dev.domain.enums.TokenType;
import org.springframework.stereotype.Service;
import makko.dev.application.service.CodeLexerService;

import java.util.*;

@Service
public class CLexerParse implements CodeLexerService {

    // === Keyword Map (Từ C_TOKENS.hpp) ===
    private static final Map<String, TokenType> KEYWORDS = new HashMap<>();
    private static final Set<String> STANDARD_TYPEDEFS = Set.of(
            "size_t", "wchar_t", "ptrdiff_t", "max_align_t", "nullptr_t",
            "FILE", "fpos_t", "time_t", "clock_t", "va_list"
    );

    // === Operator Map (Longest match first) ===
    private static final List<Map.Entry<String, TokenType>> OPERATORS = new ArrayList<>();

    static {
        // Initialize Keywords
        addKeyword("auto", TokenType.AUTO); addKeyword("break", TokenType.BREAK);
        addKeyword("case", TokenType.CASE); addKeyword("char", TokenType.CHAR);
        addKeyword("const", TokenType.CONST); addKeyword("continue", TokenType.CONTINUE);
        addKeyword("default", TokenType.DEFAULT); addKeyword("do", TokenType.DO);
        addKeyword("double", TokenType.DOUBLE); addKeyword("else", TokenType.ELSE);
        addKeyword("enum", TokenType.ENUM); addKeyword("extern", TokenType.EXTERN);
        addKeyword("float", TokenType.FLOAT); addKeyword("for", TokenType.FOR);
        addKeyword("goto", TokenType.GOTO); addKeyword("if", TokenType.IF);
        addKeyword("inline", TokenType.INLINE); addKeyword("int", TokenType.INT);
        addKeyword("long", TokenType.LONG); addKeyword("register", TokenType.REGISTER);
        addKeyword("restrict", TokenType.RESTRICT); addKeyword("return", TokenType.RETURN);
        addKeyword("short", TokenType.SHORT); addKeyword("signed", TokenType.SIGNED);
        addKeyword("sizeof", TokenType.SIZEOF); addKeyword("static", TokenType.STATIC);
        addKeyword("struct", TokenType.STRUCT); addKeyword("switch", TokenType.SWITCH);
        addKeyword("typedef", TokenType.TYPEDEF); addKeyword("union", TokenType.UNION);
        addKeyword("unsigned", TokenType.UNSIGNED); addKeyword("void", TokenType.VOID);
        addKeyword("volatile", TokenType.VOLATILE); addKeyword("while", TokenType.WHILE);
        addKeyword("_Alignas", TokenType.ALIGNAS); addKeyword("_Bool", TokenType.BOOL);
        addKeyword("_Noreturn", TokenType.NORETURN);

        // Initialize Operators (Sorted by length descending for longest match)
        addOp("<<=", TokenType.SHIFT_LEFT_ASSIGN); addOp(">>=", TokenType.SHIFT_RIGHT_ASSIGN);
        addOp("+=", TokenType.PLUS_ASSIGN); addOp("-=", TokenType.MINUS_ASSIGN);
        addOp("*=", TokenType.MUL_ASSIGN); addOp("/=", TokenType.DIV_ASSIGN);
        addOp("%=", TokenType.MOD_ASSIGN); addOp("&=", TokenType.BIT_AND_ASSIGN);
        addOp("|=", TokenType.BIT_OR_ASSIGN); addOp("^=", TokenType.BIT_XOR_ASSIGN);
        addOp("==", TokenType.EQUAL); addOp("!=", TokenType.NOT_EQUAL);
        addOp("<=", TokenType.LESS_EQUAL); addOp(">=", TokenType.GREATER_EQUAL);
        addOp("&&", TokenType.AND); addOp("||", TokenType.OR);
        addOp("<<", TokenType.SHIFT_LEFT); addOp(">>", TokenType.SHIFT_RIGHT);
        addOp("++", TokenType.INCREMENT); addOp("--", TokenType.DECREMENT);
        addOp("->", TokenType.ARROW);

        addOp("=", TokenType.ASSIGN); addOp("+", TokenType.PLUS); addOp("-", TokenType.MINUS);
        addOp("*", TokenType.MULTIPLY); addOp("/", TokenType.DIVIDE); addOp("%", TokenType.MODULO);
        addOp("&", TokenType.BIT_AND); addOp("|", TokenType.BIT_OR); addOp("^", TokenType.BIT_XOR);
        addOp("~", TokenType.BIT_NOT); addOp("!", TokenType.NOT);
        addOp("<", TokenType.LESS); addOp(">", TokenType.GREATER);
        addOp("?", TokenType.QUESTION); addOp(":", TokenType.COLON);
        addOp("{", TokenType.LBRACE); addOp("}", TokenType.RBRACE);
        addOp("(", TokenType.LPAREN); addOp(")", TokenType.RPAREN);
        addOp("[", TokenType.LSQBRACKET); addOp("]", TokenType.RSQBRACKET);
        addOp(";", TokenType.SEMICOLON); addOp(",", TokenType.COMMA);
        addOp(".", TokenType.DOT); addOp("#", TokenType.PREPROCESSOR);
    }

    private static void addKeyword(String word, TokenType type) { KEYWORDS.put(word, type); }
    private static void addOp(String op, TokenType type) { OPERATORS.add(Map.entry(op, type)); }

    /**
     * Main tokenize method matching Moore machine behavior
     */
    public List<CodeSnippetToken> tokenize(String code) {
        List<CodeSnippetToken> tokens = new ArrayList<>();
        Set<String> userDefinedTypes = new HashSet<>(STANDARD_TYPEDEFS);

        int i = 0, n = code.length(), line = 1, col = 1;
        boolean isDeadCode = false;
        boolean afterReturnBreak = false;
        String conditionalKeyword = "";

        while (i < n) {
            char c = code.charAt(i);

            // 1. Whitespace handling
            if (Character.isWhitespace(c)) {
                if (c == '\n') { line++; col = 1; } else { col++; }
                i++; continue;
            }

            // 2. Comments (Skip completely like Moore machine)
            if (c == '/' && i + 1 < n) {
                if (code.charAt(i + 1) == '/') {
                    while (i < n && code.charAt(i) != '\n') { i++; col++; }
                    continue;
                } else if (code.charAt(i + 1) == '*') {
                    i += 2; col += 2;
                    while (i + 1 < n && !(code.charAt(i) == '*' && code.charAt(i + 1) == '/')) {
                        if (code.charAt(i) == '\n') { line++; col = 1; } else { col++; }
                        i++;
                    }
                    i += 2; col += 2; continue;
                }
            }

            // 3. Preprocessor directives (Handled but not emitted to AST usually)
            if (c == '#') {
                StringBuilder sb = new StringBuilder("#"); i++; col++;
                while (i < n && code.charAt(i) != '\n') { sb.append(code.charAt(i)); i++; col++; }
                // In C++, preprocessor tokens are often filtered out before parsing
                // Uncomment next line if you want them in the token stream
                // tokens.add(createToken(sb.toString(), TokenType.PREPROCESSOR, line, col - sb.length()));
                continue;
            }

            // 4. String Literals
            if (c == '"') {
                StringBuilder sb = new StringBuilder("\""); i++; col++;
                while (i < n && code.charAt(i) != '"') {
                    if (code.charAt(i) == '\\' && i + 1 < n) {
                        sb.append(code.charAt(i)).append(code.charAt(i+1)); i += 2; col += 2;
                    } else {
                        sb.append(code.charAt(i)); i++; col++;
                    }
                }
                if (i < n) { sb.append('"'); i++; col++; }
                tokens.add(createToken(sb.toString(), TokenType.STRING_LITERAL, line, col - sb.length()));
                continue;
            }

            // 5. Char Literals
            if (c == '\'') {
                StringBuilder sb = new StringBuilder("'"); i++; col++;
                while (i < n && code.charAt(i) != '\'') {
                    if (code.charAt(i) == '\\' && i + 1 < n) {
                        sb.append(code.charAt(i)).append(code.charAt(i+1)); i += 2; col += 2;
                    } else {
                        sb.append(code.charAt(i)); i++; col++;
                    }
                }
                if (i < n) { sb.append('\''); i++; col++; }
                tokens.add(createToken(sb.toString(), TokenType.CHAR_LITERAL, line, col - sb.length()));
                continue;
            }

            // 6. Numbers (With full normalization from Moore machine)
            if (Character.isDigit(c) || (c == '.' && i + 1 < n && Character.isDigit(code.charAt(i + 1)))) {
                int startCol = col;
                String numStr = parseNumber(code, i, n);
                String normalized = normalizeNumber(numStr);
                tokens.add(createToken(normalized, TokenType.NUMBER, line, startCol));
                i += numStr.length(); col += numStr.length();
                continue;
            }

            // 7. Identifiers & Keywords
            if (Character.isLetter(c) || c == '_') {
                int startCol = col;
                StringBuilder sb = new StringBuilder();
                while (i < n && (Character.isLetterOrDigit(code.charAt(i)) || code.charAt(i) == '_')) {
                    sb.append(code.charAt(i)); i++; col++;
                }
                String word = sb.toString();

                // Handle Typedef tracking logic
                if (word.equals("typedef")) {
                    // Simplified typedef tracking for lexer context
                    // In real implementation, you'd need lookahead or parser integration
                }

                TokenType type = KEYWORDS.getOrDefault(word,
                        userDefinedTypes.contains(word) ? TokenType.TYPEDEF_NAME : TokenType.IDENTIFIER);

                // Dead code / Return tracking flags (for parser use)
                if (type == TokenType.RETURN || type == TokenType.BREAK) afterReturnBreak = true;
                if (type == TokenType.IF || type == TokenType.WHILE || type == TokenType.FOR ||
                        type == TokenType.ELSE || type == TokenType.DO || type == TokenType.CASE) {
                    conditionalKeyword = word;
                } else if (!word.equals("case")) {
                    conditionalKeyword = "";
                }

                tokens.add(createToken(word, type, line, startCol));
                continue;
            }

            // 8. Operators & Delimiters (Longest match)
            boolean matched = false;
            for (Map.Entry<String, TokenType> entry : OPERATORS) {
                String op = entry.getKey();
                if (i + op.length() <= n && code.substring(i, i + op.length()).equals(op)) {
                    tokens.add(createToken(op, entry.getValue(), line, col));
                    i += op.length(); col += op.length();

                    // Update state flags
                    if (op.equals("{")) afterReturnBreak = false;
                    if (op.equals(";") && afterReturnBreak && !conditionalKeyword.equals("case")) {
                        // Skip dead code logic would go here (requires complex lookahead)
                        afterReturnBreak = false;
                    }
                    matched = true; break;
                }
            }
            if (matched) continue;

            // Unknown character skip
            i++; col++;
        }

        tokens.add(createToken("", TokenType.TOKEN_EOF, line, col));
        return tokens;
    }

    // === Helper Methods ===

    private CodeSnippetToken createToken(String data, TokenType type, int line, int col) {
        CodeSnippetToken t = new CodeSnippetToken();
        t.setTokenData(data);
        t.setTokenType(String.valueOf(type));
        t.setLineNumber(line);
        t.setColumnNumber(col);
        t.setTokenLength(data.length());
        t.setCreatedAt(java.time.LocalDateTime.now());
        return t;
    }

    private String parseNumber(String code, int start, int n) {
        StringBuilder sb = new StringBuilder();
        int i = start;
        char c = code.charAt(i);

        // Check base prefix
        if (c == '0' && i + 1 < n) {
            char next = code.charAt(i + 1);
            if (next == 'x' || next == 'X') { sb.append("0x"); i += 2; }
            else if (next == 'b' || next == 'B') { sb.append("0b"); i += 2; }
        }

        // Read digits
        while (i < n) {
            char ch = code.charAt(i);
            if (Character.isLetterOrDigit(ch) || ch == '.' || ch == '_' ||
                    ch == 'x' || ch == 'X' || ch == 'b' || ch == 'B' ||
                    ch == 'e' || ch == 'E') {
                sb.append(ch); i++;
            } else break;
        }

        // Read suffixes (u, l, f, etc.)
        while (i < n) {
            char ch = code.charAt(i);
            if (ch == 'U' || ch == 'u' || ch == 'L' || ch == 'l' || ch == 'F' || ch == 'f') {
                sb.append(ch); i++;
            } else break;
        }
        return sb.toString();
    }

    private String normalizeNumber(String raw) {
        try {
            if (raw.startsWith("0x") || raw.startsWith("0X")) {
                return String.valueOf(Long.parseLong(raw.substring(2).replaceAll("[^0-9a-fA-F]", ""), 16));
            } else if (raw.startsWith("0b") || raw.startsWith("0B")) {
                return String.valueOf(Long.parseLong(raw.substring(2).replaceAll("[^01]", ""), 2));
            } else if (raw.startsWith("0") && raw.length() > 1 && Character.isDigit(raw.charAt(1))) {
                // Octal
                return String.valueOf(Long.parseLong(raw.replaceAll("[^0-7]", ""), 8));
            }
            // Remove underscores and suffixes for decimal
            String cleaned = raw.replaceAll("[_uUlLfFdD]", "");
            return cleaned;
        } catch (Exception e) {
            return raw; // Fallback to original if parsing fails
        }
    }
}