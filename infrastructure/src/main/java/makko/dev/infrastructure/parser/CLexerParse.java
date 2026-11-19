package makko.dev.infrastructure.parser;

import makko.dev.application.service.lexer.CodeLexerService;
import makko.dev.domain.entity.CodeSnippetToken;
import makko.dev.domain.enums.TokenType;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.*;

@Service
public class CLexerParse implements CodeLexerService {

    private final ThreadLocal<List<String>> lastLexErrors = ThreadLocal.withInitial(ArrayList::new);

    public List<String> getLastLexErrors() {
        return new ArrayList<>(lastLexErrors.get());
    }

    // =========================================================
    // 1. KEYWORDS
    // =========================================================

    private static final Map<String, TokenType> KEYWORDS = new HashMap<>();

    private static final Set<String> STANDARD_TYPEDEFS = Set.of(
            "size_t", "wchar_t", "ptrdiff_t", "max_align_t",
            "nullptr_t", "FILE", "fpos_t", "time_t",
            "clock_t", "va_list"
    );

    // =========================================================
    // 2. OPERATORS
    // =========================================================

    private static final List<Map.Entry<String, TokenType>> OPERATORS = new ArrayList<>();

    static {
        // --- C Keywords ---
        addKeyword("auto", TokenType.AUTO);
        addKeyword("break", TokenType.BREAK);
        addKeyword("case", TokenType.CASE);
        addKeyword("char", TokenType.CHAR);
        addKeyword("const", TokenType.CONST);
        addKeyword("continue", TokenType.CONTINUE);
        addKeyword("default", TokenType.DEFAULT);
        addKeyword("do", TokenType.DO);
        addKeyword("double", TokenType.DOUBLE);
        addKeyword("else", TokenType.ELSE);
        addKeyword("enum", TokenType.ENUM);
        addKeyword("extern", TokenType.EXTERN);
        addKeyword("float", TokenType.FLOAT);
        addKeyword("for", TokenType.FOR);
        addKeyword("goto", TokenType.GOTO);
        addKeyword("if", TokenType.IF);
        addKeyword("inline", TokenType.INLINE);
        addKeyword("int", TokenType.INT);
        addKeyword("long", TokenType.LONG);
        addKeyword("register", TokenType.REGISTER);
        addKeyword("restrict", TokenType.RESTRICT);
        addKeyword("return", TokenType.RETURN);
        addKeyword("short", TokenType.SHORT);
        addKeyword("signed", TokenType.SIGNED);
        addKeyword("sizeof", TokenType.SIZEOF);
        addKeyword("static", TokenType.STATIC);
        addKeyword("struct", TokenType.STRUCT);
        addKeyword("switch", TokenType.SWITCH);
        addKeyword("typedef", TokenType.TYPEDEF);
        addKeyword("union", TokenType.UNION);
        addKeyword("unsigned", TokenType.UNSIGNED);
        addKeyword("void", TokenType.VOID);
        addKeyword("volatile", TokenType.VOLATILE);
        addKeyword("while", TokenType.WHILE);
        addKeyword("_Alignas", TokenType.ALIGNAS);
        addKeyword("_Bool", TokenType.BOOL);
        addKeyword("_Noreturn", TokenType.NORETURN);

        // --- BỔ SUNG: Từ khóa C++ quan trọng ---
        // Được đưa vào KEYWORDS để tầng Clone Detection không chuẩn hóa nhầm thành $p như IDENTIFIER.
        // Lưu ý: Nếu enum TokenType của bạn chưa có KEYWORD, hãy thêm nó hoặc thay bằng TokenType.IDENTIFIER 
        // nhưng phải cấu hình tầng dịch vụ bỏ qua việc chuẩn hóa các từ này.
        addKeyword("class", TokenType.KEYWORD);
        addKeyword("namespace", TokenType.KEYWORD);
        addKeyword("template", TokenType.KEYWORD);
        addKeyword("true", TokenType.KEYWORD);
        addKeyword("false", TokenType.KEYWORD);
        addKeyword("nullptr", TokenType.KEYWORD);
        addKeyword("public", TokenType.KEYWORD);
        addKeyword("private", TokenType.KEYWORD);
        addKeyword("protected", TokenType.KEYWORD);
        addKeyword("virtual", TokenType.KEYWORD);
        addKeyword("constexpr", TokenType.KEYWORD);
        addKeyword("decltype", TokenType.KEYWORD);
        addKeyword("override", TokenType.KEYWORD);
        addKeyword("final", TokenType.KEYWORD);
        addKeyword("noexcept", TokenType.KEYWORD);
        addKeyword("friend", TokenType.KEYWORD);
        addKeyword("explicit", TokenType.KEYWORD);
        addKeyword("_Alignof", TokenType.KEYWORD);
        addKeyword("_Atomic", TokenType.KEYWORD);
        addKeyword("_Generic", TokenType.KEYWORD);
        addKeyword("_Static_assert", TokenType.KEYWORD);
        addKeyword("_Thread_local", TokenType.KEYWORD);

        // --- BỔ SUNG: Từ khóa C++ còn thiếu (common) ---
        addKeyword("using", TokenType.KEYWORD);
        addKeyword("new", TokenType.KEYWORD);
        addKeyword("delete", TokenType.KEYWORD);
        addKeyword("this", TokenType.KEYWORD);
        addKeyword("operator", TokenType.KEYWORD);
        addKeyword("typename", TokenType.KEYWORD);
        addKeyword("try", TokenType.KEYWORD);
        addKeyword("catch", TokenType.KEYWORD);
        addKeyword("throw", TokenType.KEYWORD);
        addKeyword("const_cast", TokenType.KEYWORD);
        addKeyword("dynamic_cast", TokenType.KEYWORD);
        addKeyword("reinterpret_cast", TokenType.KEYWORD);
        addKeyword("static_cast", TokenType.KEYWORD);
        addKeyword("typeid", TokenType.KEYWORD);
        addKeyword("alignas", TokenType.KEYWORD);
        addKeyword("alignof", TokenType.KEYWORD);
        addKeyword("asm", TokenType.KEYWORD);
        addKeyword("concept", TokenType.KEYWORD);
        addKeyword("requires", TokenType.KEYWORD);
        addKeyword("co_await", TokenType.KEYWORD);
        addKeyword("co_return", TokenType.KEYWORD);
        addKeyword("co_yield", TokenType.KEYWORD);
        addKeyword("consteval", TokenType.KEYWORD);
        addKeyword("constinit", TokenType.KEYWORD);
        addKeyword("export", TokenType.KEYWORD);
        addKeyword("import", TokenType.KEYWORD);
        addKeyword("module", TokenType.KEYWORD);
        addKeyword("thread_local", TokenType.KEYWORD);

        // --- Toán tử nhiều ký tự được ưu tiên trước (đã sắp xếp giảm dần độ dài) ---
        addOp("<<=", TokenType.SHIFT_LEFT_ASSIGN);
        addOp(">>=", TokenType.SHIFT_RIGHT_ASSIGN);
        addOp("+=", TokenType.PLUS_ASSIGN);
        addOp("-=", TokenType.MINUS_ASSIGN);
        addOp("*=", TokenType.MUL_ASSIGN);
        addOp("/=", TokenType.DIV_ASSIGN);
        addOp("%=", TokenType.MOD_ASSIGN);
        addOp("&=", TokenType.BIT_AND_ASSIGN);
        addOp("|=", TokenType.BIT_OR_ASSIGN);
        addOp("^=", TokenType.BIT_XOR_ASSIGN);
        addOp("==", TokenType.EQUAL);
        addOp("!=", TokenType.NOT_EQUAL);
        addOp("<=", TokenType.LESS_EQUAL);
        addOp(">=", TokenType.GREATER_EQUAL);
        addOp("&&", TokenType.AND);
        addOp("||", TokenType.OR);
        addOp("<<", TokenType.SHIFT_LEFT);
        addOp(">>", TokenType.SHIFT_RIGHT);
        addOp("++", TokenType.INCREMENT);
        addOp("--", TokenType.DECREMENT);
        addOp("->", TokenType.ARROW);

        // --- BỔ SUNG: Toán tử C++ còn thiếu ---
        // Sử dụng TokenType.OPERATOR làm fallback an toàn. Bạn có thể thay bằng enum cụ thể nếu đã có.
        addOp("<=>", TokenType.OPERATOR);       // Three-way comparison (C++20)
        addOp("->*", TokenType.OPERATOR);       // Pointer-to-member dereference
        addOp(".*", TokenType.OPERATOR);        // Pointer-to-member
        addOp("::", TokenType.OPERATOR);        // Scope resolution
        addOp("##", TokenType.OPERATOR);        // Token paste (macro)
        addOp("...", TokenType.OPERATOR);       // Variadic / pack expansion

        // --- Toán tử một ký tự ---
        addOp("=", TokenType.ASSIGN);
        addOp("+", TokenType.PLUS);
        addOp("-", TokenType.MINUS);
        addOp("*", TokenType.MULTIPLY);
        addOp("/", TokenType.DIVIDE);
        addOp("%", TokenType.MODULO);
        addOp("&", TokenType.BIT_AND);
        addOp("|", TokenType.BIT_OR);
        addOp("^", TokenType.BIT_XOR);
        addOp("~", TokenType.BIT_NOT);
        addOp("!", TokenType.NOT);
        addOp("<", TokenType.LESS);
        addOp(">", TokenType.GREATER);
        addOp("?", TokenType.QUESTION);
        addOp(":", TokenType.COLON);
        addOp("{", TokenType.LBRACE);
        addOp("}", TokenType.RBRACE);
        addOp("(", TokenType.LPAREN);
        addOp(")", TokenType.RPAREN);
        addOp("[", TokenType.LSQBRACKET);
        addOp("]", TokenType.RSQBRACKET);
        addOp(";", TokenType.SEMICOLON);
        addOp(",", TokenType.COMMA);
        addOp(".", TokenType.DOT);
        addOp("#", TokenType.PREPROCESSOR);

        // Sắp xếp toán tử theo độ dài giảm dần để ưu tiên khớp toán tử dài hơn trước
        OPERATORS.sort(
                Comparator.comparingInt(
                        (Map.Entry<String, TokenType> entry) -> entry.getKey().length()
                ).reversed()
        );
    }

    private static void addKeyword(String word, TokenType type) {
        KEYWORDS.put(word, type);
    }

    private static void addOp(String operator, TokenType type) {
        OPERATORS.add(new AbstractMap.SimpleImmutableEntry<>(operator, type));
    }

    // =========================================================
    // 3. MAIN TOKENIZER
    // =========================================================

    @Override
    public List<CodeSnippetToken> tokenize(String code) {
        List<CodeSnippetToken> tokens = new ArrayList<>();
        List<String> lexErrors = new ArrayList<>();
        lastLexErrors.set(lexErrors);

        if (code == null || code.isEmpty()) {
            tokens.add(createToken("", TokenType.TOKEN_EOF, 1, 1));
            return tokens;
        }

        Set<String> userDefinedTypes = new HashSet<>(STANDARD_TYPEDEFS);

        int i = 0;
        int n = code.length();
        int line = 1;
        int col = 1;

        while (i < n) {
            char c = code.charAt(i);

            // -------------------------------------------------
            // 1. Whitespace
            // -------------------------------------------------
            if (Character.isWhitespace(c)) {
                if (c == '\n') {
                    line++;
                    col = 1;
                } else if (c == '\r') {
                    if (i + 1 >= n || code.charAt(i + 1) != '\n') {
                        line++;
                    }
                    col = 1;
                } else {
                    col++;
                }
                i++;
                continue;
            }

            // -------------------------------------------------
            // 2. Comments
            // -------------------------------------------------
            if (c == '/' && i + 1 < n) {
                char next = code.charAt(i + 1);

                // Line comment: // ...
                if (next == '/') {
                    i += 2;
                    col += 2;
                    while (i < n && code.charAt(i) != '\n' && code.charAt(i) != '\r') {
                        i++;
                        col++;
                    }
                    continue;
                }

                // Block comment: /* ... */
                if (next == '*') {
                    int commentStartLine = line;
                    int commentStartCol = col;
                    i += 2;
                    col += 2;
                    boolean blockCommentClosed = false;
                    while (i < n) {
                        if (i + 1 < n && code.charAt(i) == '*' && code.charAt(i + 1) == '/') {
                            i += 2;
                            col += 2;
                            blockCommentClosed = true;
                            break;
                        }
                        char ch = code.charAt(i);
                        if (ch == '\r') {
                            if (i + 1 < n && code.charAt(i + 1) == '\n') {
                                i += 2;
                            } else {
                                i++;
                            }
                            line++;
                            col = 1;
                        } else if (ch == '\n') {
                            i++;
                            line++;
                            col = 1;
                        } else {
                            i++;
                            col++;
                        }
                    }
                    if (!blockCommentClosed) {
                        lexErrors.add("Unterminated block comment at line " + commentStartLine + ", col " + commentStartCol);
                    }
                    continue;
                }
            }

            // -------------------------------------------------
            // 3. Preprocessor directive
            // -------------------------------------------------
            if (c == '#' && isPreprocessorStart(code, i)) {
                int preprocessorStartLine = line;
                int preprocessorStartCol = col;
                int preprocessorStartIndex = i;
                int[] position = skipPreprocessorDirective(code, i, line, col);
                i = position[0];
                line = position[1];
                col = position[2];
                tokens.add(createToken(code.substring(preprocessorStartIndex, i), TokenType.PREPROCESSOR, preprocessorStartLine, preprocessorStartCol));
                continue;
            }

            // -------------------------------------------------
            // 4. String literal
            // -------------------------------------------------
            int literalStart = i;
            int literalStartLine = line;
            int literalStartCol = col;
            String stringPrefix = getStringPrefix(code, i);

            if (stringPrefix != null) {
                int quoteIndex = i + stringPrefix.length();

                // Raw string: R"...", u8R"...", uR"...", UR"...", LR"..."
                if (stringPrefix.endsWith("R")) {
                    int end = scanRawString(code, quoteIndex);
                    boolean rawStringClosed = end >= 0;
                    if (!rawStringClosed) {
                        end = n;
                        lexErrors.add("Unterminated raw string literal at line " + literalStartLine + ", col " + literalStartCol);
                    }
                    if (end > quoteIndex) {
                        while (i < end) {
                            char ch = code.charAt(i);
                            if (ch == '\r') {
                                if (i + 1 < end && code.charAt(i + 1) == '\n') {
                                    i += 2;
                                } else {
                                    i++;
                                }
                                line++;
                                col = 1;
                            } else if (ch == '\n') {
                                i++;
                                line++;
                                col = 1;
                            } else {
                                i++;
                                col++;
                            }
                        }
                        tokens.add(createToken(code.substring(literalStart, i), TokenType.STRING_LITERAL, literalStartLine, literalStartCol));
                        continue;
                    }
                }

                // String thường: "..." hoặc u8"...", L"...", ...
                i = quoteIndex;
                col += stringPrefix.length();

                if (i < n && code.charAt(i) == '"') {
                    i++;
                    col++;
                    boolean stringClosed = false;
                    while (i < n) {
                        char ch = code.charAt(i);
                        if (ch == '\\' && i + 1 < n) {
                            char escaped = code.charAt(i + 1);
                            if (escaped == '\n') {
                                i += 2;
                                line++;
                                col = 1;
                            } else if (escaped == '\r') {
                                i += 2;
                                if (i < n && code.charAt(i) == '\n') {
                                    i++;
                                }
                                line++;
                                col = 1;
                            } else {
                                i += 2;
                                col += 2;
                            }
                            continue;
                        }
                        if (ch == '"') {
                            i++;
                            col++;
                            stringClosed = true;
                            break;
                        }
                        if (ch == '\r') {
                            if (i + 1 < n && code.charAt(i + 1) == '\n') {
                                i += 2;
                            } else {
                                i++;
                            }
                            line++;
                            col = 1;
                        } else if (ch == '\n') {
                            i++;
                            line++;
                            col = 1;
                        } else {
                            i++;
                            col++;
                        }
                    }
                    // Hướng A: Nếu vòng lặp kết thúc mà chưa gặp '"', vẫn tạo token để không làm sập parser
                    if (!stringClosed) {
                        lexErrors.add("Unterminated string literal at line " + literalStartLine + ", col " + literalStartCol);
                    }
                    tokens.add(createToken(code.substring(literalStart, i), TokenType.STRING_LITERAL, literalStartLine, literalStartCol));
                    continue;
                }

                // Phòng trường hợp tiền tố không tạo thành literal.
                i = literalStart;
                col = literalStartCol;
            }

            // -------------------------------------------------
            // 5. Character literal
            // -------------------------------------------------
            int charPrefixLength = getCharPrefixLength(code, i);
            if (charPrefixLength >= 0) {
                int start = i;
                int startLine = line;
                int startCol = col;
                i += charPrefixLength;
                col += charPrefixLength;

                if (i < n && code.charAt(i) == '\'') {
                    i++;
                    col++;
                    boolean charClosed = false;
                    while (i < n) {
                        char ch = code.charAt(i);
                        if (ch == '\\' && i + 1 < n) {
                            char escaped = code.charAt(i + 1);
                            if (escaped == '\n') {
                                i += 2;
                                line++;
                                col = 1;
                            } else if (escaped == '\r') {
                                i += 2;
                                if (i < n && code.charAt(i) == '\n') {
                                    i++;
                                }
                                line++;
                                col = 1;
                            } else {
                                i += 2;
                                col += 2;
                            }
                            continue;
                        }
                        if (ch == '\'') {
                            i++;
                            col++;
                            charClosed = true;
                            break;
                        }
                        if (ch == '\r') {
                            if (i + 1 < n && code.charAt(i + 1) == '\n') {
                                i += 2;
                            } else {
                                i++;
                            }
                            line++;
                            col = 1;
                        } else if (ch == '\n') {
                            i++;
                            line++;
                            col = 1;
                        } else {
                            i++;
                            col++;
                        }
                    }
                    // Hướng A: Tương tự string literal, chấp nhận literal chưa đóng
                    if (!charClosed) {
                        lexErrors.add("Unterminated character literal at line " + startLine + ", col " + startCol);
                    }
                    tokens.add(createToken(code.substring(start, i), TokenType.CHAR_LITERAL, startLine, startCol));
                    continue;
                }
                i = start;
                col = startCol;
            }

            // -------------------------------------------------
            // 6. Numeric literal
            // -------------------------------------------------
            if (Character.isDigit(c) || (c == '.' && i + 1 < n && Character.isDigit(code.charAt(i + 1)))) {
                int start = i;
                int startLine = line;
                int startCol = col;

                i = scanNumber(code, i);

                String raw = code.substring(start, i);
                String normalized = normalizeNumber(raw);
                col += i - start;

                tokens.add(createToken(normalized, TokenType.NUMBER, startLine, startCol));
                continue;
            }

            // -------------------------------------------------
            // 7. Identifier và keyword
            // -------------------------------------------------
            if (Character.isLetter(c) || c == '_') {
                int start = i;
                int startLine = line;
                int startCol = col;

                while (i < n) {
                    char ch = code.charAt(i);
                    if (Character.isLetterOrDigit(ch) || ch == '_') {
                        i++;
                        col++;
                    } else {
                        break;
                    }
                }

                String word = code.substring(start, i);
                TokenType type;

                if (KEYWORDS.containsKey(word)) {
                    type = KEYWORDS.get(word);
                } else if (userDefinedTypes.contains(word)) {
                    type = TokenType.TYPEDEF_NAME;
                } else {
                    type = TokenType.IDENTIFIER;
                }

                /*
                 * ĐÃ TỐI ƯU: Loại bỏ logic gán IDENTIFIER cho CPP_KEYWORDS.
                 * Vì các từ khóa C++ quan trọng đã được đưa trực tiếp vào KEYWORDS ở trên,
                 * chúng sẽ được giữ nguyên loại token, giúp tầng Clone Detection không chuẩn hóa thành $p.
                 */

                tokens.add(createToken(word, type, startLine, startCol));
                continue;
            }

            // -------------------------------------------------
            // 8. Operators và delimiters
            // -------------------------------------------------
            boolean matched = false;
            for (Map.Entry<String, TokenType> entry : OPERATORS) {
                String operator = entry.getKey();
                if (i + operator.length() <= n && code.startsWith(operator, i)) {
                    tokens.add(createToken(operator, entry.getValue(), line, col));
                    i += operator.length();
                    col += operator.length();
                    matched = true;
                    break;
                }
            }
            if (matched) {
                continue;
            }

            // -------------------------------------------------
            // 9. Ký tự chưa được hỗ trợ / Không nhận diện được
            // -------------------------------------------------
            // ĐÃ TỐI ƯU: Thay vì bỏ qua âm thầm (i++; col++;), giờ đây tạo token UNKNOWN 
            // để tầng trên có thể ghi nhận cảnh báo và không làm sai lệch kết quả so sánh.
            // (Nếu enum TokenType chưa có UNKNOWN, hãy thêm vào hoặc tạm dùng TokenType.OPERATOR)
            tokens.add(createToken(String.valueOf(c), TokenType.UNKNOWN, line, col));
            lexErrors.add("Unsupported character '" + c + "' at line " + line + ", col " + col);
            i++;
            col++;
        }

        tokens.add(createToken("", TokenType.TOKEN_EOF, line, col));
        return tokens;
    }

    // =========================================================
    // 4. PREPROCESSOR HELPERS
    // =========================================================

    private boolean isPreprocessorStart(String code, int index) {
        if (index < 0 || index >= code.length() || code.charAt(index) != '#') {
            return false;
        }
        for (int i = index - 1; i >= 0; i--) {
            char ch = code.charAt(i);
            if (ch == '\n' || ch == '\r') {
                return true;
            }
            if (ch != ' ' && ch != '\t' && ch != '\f') {
                return false;
            }
        }
        return true;
    }

    private int[] skipPreprocessorDirective(String code, int start, int currentLine, int currentCol) {
        int i = start;
        int line = currentLine;
        int col = currentCol;
        int n = code.length();

        while (i < n) {
            while (i < n && code.charAt(i) != '\n' && code.charAt(i) != '\r') {
                i++;
                col++;
            }
            if (i >= n) {
                return new int[]{i, line, col};
            }
            int last = i - 1;
            while (last >= start && (code.charAt(last) == ' ' || code.charAt(last) == '\t' || code.charAt(last) == '\f')) {
                last--;
            }
            boolean continued = last >= start && code.charAt(last) == '\\';

            if (code.charAt(i) == '\r') {
                i++;
                if (i < n && code.charAt(i) == '\n') {
                    i++;
                }
            } else {
                i++;
            }
            line++;
            col = 1;

            if (!continued) {
                return new int[]{i, line, col};
            }
        }
        return new int[]{i, line, col};
    }

    // =========================================================
    // 5. STRING LITERAL HELPERS
    // =========================================================

    private String getStringPrefix(String code, int index) {
        String[] prefixes = {"u8R", "uR", "UR", "LR", "R", "u8", "u", "U", "L", ""};
        for (String prefix : prefixes) {
            int quoteIndex = index + prefix.length();
            if (!code.startsWith(prefix, index) || quoteIndex >= code.length() || code.charAt(quoteIndex) != '"') {
                continue;
            }
            return prefix;
        }
        return null;
    }

    private int scanRawString(String code, int quoteIndex) {
        int n = code.length();
        if (quoteIndex >= n || code.charAt(quoteIndex) != '"') {
            return quoteIndex;
        }
        int delimiterStart = quoteIndex + 1;
        int openParen = code.indexOf('(', delimiterStart);
        if (openParen < 0) {
            return quoteIndex;
        }
        if (openParen - delimiterStart > 16) {
            return quoteIndex;
        }
        for (int i = delimiterStart; i < openParen; i++) {
            char ch = code.charAt(i);
            if (Character.isWhitespace(ch) || ch == '\\' || ch == ')') {
                return quoteIndex;
            }
        }
        String delimiter = code.substring(delimiterStart, openParen);
        String terminator = ")" + delimiter + "\"";
        int closeIndex = code.indexOf(terminator, openParen + 1);
        if (closeIndex < 0) {
            // Raw string chưa đóng: báo lỗi nhưng vẫn tạo token để không làm sập luồng xử lý.
            return -1;
        }
        return closeIndex + terminator.length();
    }

    private int getCharPrefixLength(String code, int index) {
        String[] prefixes = {"u8", "u", "U", "L", ""};
        for (String prefix : prefixes) {
            int quoteIndex = index + prefix.length();
            if (code.startsWith(prefix, index) && quoteIndex < code.length() && code.charAt(quoteIndex) == '\'') {
                return prefix.length();
            }
        }
        return -1;
    }

    // =========================================================
    // 6. NUMBER HELPERS
    // =========================================================

    private int scanNumber(String code, int start) {
        int i = start;
        int n = code.length();

        // 1. Số hexadecimal và Hexadecimal floating-point: 0xFF, 0x1.8p+2
        if (i + 1 < n && code.charAt(i) == '0' && (code.charAt(i + 1) == 'x' || code.charAt(i + 1) == 'X')) {
            i += 2;
            i = scanDigitsWithSeparators(code, i, 16);

            // BỔ SUNG: Hỗ trợ phần thập phân trong hex float
            if (i < n && code.charAt(i) == '.') {
                i++;
                i = scanDigitsWithSeparators(code, i, 16);
            }
            // BỔ SUNG: Hỗ trợ phần số mũ hex: p hoặc P
            if (i < n && (code.charAt(i) == 'p' || code.charAt(i) == 'P')) {
                i++;
                if (i < n && (code.charAt(i) == '+' || code.charAt(i) == '-')) {
                    i++;
                }
                // Số mũ trong hex float luôn là hệ thập phân
                i = scanDigitsWithSeparators(code, i, 10);
            }
            return scanIntegerSuffix(code, i);
        }

        // 2. Số binary: 0b1010, 0b1010'0101
        if (i + 1 < n && code.charAt(i) == '0' && (code.charAt(i + 1) == 'b' || code.charAt(i + 1) == 'B')) {
            i += 2;
            i = scanDigitsWithSeparators(code, i, 2);
            return scanIntegerSuffix(code, i);
        }

        // 3. Số thập phân và số thực.
        boolean hasDot = false;
        if (code.charAt(i) == '.') {
            hasDot = true;
            i++;
        }
        i = scanDigitsWithSeparators(code, i, 10);

        if (!hasDot && i < n && code.charAt(i) == '.') {
            hasDot = true;
            i++;
            i = scanDigitsWithSeparators(code, i, 10);
        }

        // 4. Quét số mũ thập phân: 1e10, 1.5e-3, 1e+6.
        if (i < n && (code.charAt(i) == 'e' || code.charAt(i) == 'E')) {
            int exponentStart = i;
            int j = i + 1;
            if (j < n && (code.charAt(j) == '+' || code.charAt(j) == '-')) {
                j++;
            }
            int digitStart = j;
            j = scanDigitsWithSeparators(code, j, 10);
            if (j > digitStart) {
                i = j;
            } else {
                i = exponentStart;
            }
        }

        // 5. Quét hậu tố số thực hoặc số nguyên.
        return scanNumericSuffix(code, i);
    }

    private boolean isHexDigit(char c) {
        return (c >= '0' && c <= '9') || (c >= 'a' && c <= 'f') || (c >= 'A' && c <= 'F');
    }

    private int scanIntegerSuffix(String code, int index) {
        int i = index;
        int n = code.length();
        boolean hasUnsigned = false;
        boolean hasLong = false;

        if (i < n && (code.charAt(i) == 'u' || code.charAt(i) == 'U')) {
            hasUnsigned = true;
            i++;
        }
        if (i < n && (code.charAt(i) == 'l' || code.charAt(i) == 'L')) {
            char longChar = code.charAt(i);
            hasLong = true;
            i++;
            if (i < n && code.charAt(i) == longChar) {
                i++;
            }
        }
        if (!hasUnsigned && i < n && (code.charAt(i) == 'u' || code.charAt(i) == 'U')) {
            i++;
        } else if (!hasLong && i < n && (code.charAt(i) == 'l' || code.charAt(i) == 'L')) {
            char longChar = code.charAt(i);
            i++;
            if (i < n && code.charAt(i) == longChar) {
                i++;
            }
        }
        return i;
    }

    private int scanNumericSuffix(String code, int index) {
        int i = index;
        if (i < code.length() && (code.charAt(i) == 'f' || code.charAt(i) == 'F' || code.charAt(i) == 'l' || code.charAt(i) == 'L')) {
            return i + 1;
        }
        return scanIntegerSuffix(code, i);
    }

    private String normalizeNumber(String raw) {
        if (raw == null || raw.isEmpty()) {
            return raw;
        }
        return raw;
    }

    private boolean isDigitForBase(char c, int base) {
        int digit = Character.digit(c, base);
        return digit >= 0;
    }

    // ĐÃ SỬA: Loại bỏ hoàn toàn đoạn mã repository bị dính nhầm vào đây ở phiên bản trước
    private int scanDigitsWithSeparators(String code, int start, int base) {
        int i = start;
        while (i < code.length()) {
            char c = code.charAt(i);
            if (isDigitForBase(c, base)) {
                i++;
                continue;
            }
            if (c == '\'' && i > start && i + 1 < code.length()
                    && isDigitForBase(code.charAt(i - 1), base)
                    && isDigitForBase(code.charAt(i + 1), base)) {
                i++;
                continue;
            }
            break;
        }
        return i;
    }

    // =========================================================
    // 7. TOKEN FACTORY
    // =========================================================

    private CodeSnippetToken createToken(String data, TokenType type, int line, int col) {
        CodeSnippetToken token = new CodeSnippetToken();
        token.setTokenData(data);
        token.setTokenType(String.valueOf(type));
        token.setLineNumber(line);
        token.setColumnNumber(col);
        token.setTokenLength(data.length());
        token.setCreatedAt(LocalDateTime.now());
        return token;
    }
}