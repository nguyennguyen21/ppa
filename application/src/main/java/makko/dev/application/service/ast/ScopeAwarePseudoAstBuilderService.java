package makko.dev.application.service.ast;

import makko.dev.application.dto.PseudoAstNodeDto;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.Set;

/**
 * ✅ SCOPE-AWARE PSEUDO-AST BUILDER
 *
 * Khác với bản Regex phẳng cũ, builder này:
 * 1. Tokenize code (bỏ qua comment, string literal, preprocessor).
 * 2. Dùng SCOPE STACK khớp dấu ngoặc nhọn {} để biết chính xác
 *    câu lệnh nào nằm trong hàm nào, khối nào lồng khối nào.
 * 3. Đánh dấu RecursiveCall ngay khi hàm gọi chính nó (đệ quy trực tiếp).
 */
@Component
public class ScopeAwarePseudoAstBuilderService {

    // ========== Các loại node ==========
    public static final String T_ROOT       = "TranslationUnit";
    public static final String T_FUNCTION   = "FunctionDefinition";
    public static final String T_CLASS      = "ClassDefinition";
    public static final String T_COMPOUND   = "CompoundStatement";
    public static final String T_IF         = "IfStatement";
    public static final String T_FOR        = "ForStatement";
    public static final String T_WHILE      = "WhileStatement";
    public static final String T_DO         = "DoStatement";
    public static final String T_SWITCH     = "SwitchStatement";
    public static final String T_BREAK      = "BreakStatement";
    public static final String T_CONTINUE   = "ContinueStatement";
    public static final String T_RETURN     = "ReturnStatement";
    public static final String T_DECL       = "VariableDeclaration";
    public static final String T_CALL       = "CallExpression";
    public static final String T_REC_CALL   = "RecursiveCall";

    private static final Set<String> CONTROL_KEYWORDS = Set.of(
            "if", "else", "for", "while", "do", "switch", "case", "default",
            "return", "break", "continue", "goto");
    private static final Set<String> TYPE_KEYWORDS = Set.of(
            "int", "float", "double", "char", "long", "short", "void",
            "unsigned", "signed", "bool", "auto", "string");
    private static final Set<String> OTHER_KEYWORDS = Set.of(
            "struct", "class", "union", "enum", "namespace", "using", "template",
            "sizeof", "const", "static", "volatile", "register", "inline", "virtual",
            "override", "public", "private", "protected", "typedef", "extern",
            "new", "delete", "true", "false", "nullptr", "NULL", "operator");

    private static final Set<String> ALL_KEYWORDS = union(CONTROL_KEYWORDS, TYPE_KEYWORDS, OTHER_KEYWORDS);

    private static Set<String> union(Set<String>... sets) {
        Set<String> result = new java.util.HashSet<>();
        for (Set<String> s : sets) result.addAll(s);
        return result;
    }

    // ========== Token nội bộ ==========
    private static class Token {
        String type;  // IDENT, KEYWORD, PUNCT, NUMBER, STRING
        String value;
        int line;
        Token(String type, String value, int line) {
            this.type = type; this.value = value; this.line = line;
        }
        boolean isPunct(String p) { return "PUNCT".equals(type) && p.equals(value); }
        boolean isKeyword(String k) { return "KEYWORD".equals(type) && k.equals(value); }
    }

    // ========== Scope Frame nội bộ ==========
    private static class Frame {
        PseudoAstNodeDto node;
        String kind;          // ROOT, FUNCTION, CLASS, CONTROL, BLOCK
        String functionName;  // tên hàm bao gần nhất (chỉ set với kind FUNCTION)
        Frame(PseudoAstNodeDto node, String kind, String functionName) {
            this.node = node; this.kind = kind; this.functionName = functionName;
        }
    }

    /**
     * Build cây Pseudo-AST từ mã nguồn C/C++.
     */
    public PseudoAstNodeDto build(String code) {
        PseudoAstNodeDto root = new PseudoAstNodeDto(T_ROOT, "Root", 0, 1);
        if (code == null || code.isBlank()) {
            return root;
        }

        List<Token> tokens = tokenize(code);
        Deque<Frame> stack = new ArrayDeque<>();
        stack.push(new Frame(root, "ROOT", null));

        int i = 0;
        int n = tokens.size();

        while (i < n) {
            Token tok = tokens.get(i);

            // ================= KEYWORD xử lý cấu trúc =================
            if ("KEYWORD".equals(tok.type)) {
                switch (tok.value) {
                    case "if", "for", "while", "switch" -> {
                        int cp = matchParen(tokens, i + 1);
                        if (cp < 0) { i++; continue; }
                        String type = switch (tok.value) {
                            case "if" -> T_IF;
                            case "for" -> T_FOR;
                            case "while" -> T_WHILE;
                            default -> T_SWITCH;
                        };
                        PseudoAstNodeDto node = attach(new PseudoAstNodeDto(type, tok.value, stack.size(), tok.line), stack);
                        int j = cp + 1;
                        if (j < n && tokens.get(j).isPunct("{")) {
                            stack.push(new Frame(node, "CONTROL", currentFunction(stack)));
                            i = j + 1;
                        } else {
                            node.setEndLine(j < n ? tokens.get(j).line : tok.line);
                            i = cp + 1;
                        }
                        continue;
                    }
                    case "do" -> {
                        PseudoAstNodeDto node = attach(new PseudoAstNodeDto(T_DO, "do", stack.size(), tok.line), stack);
                        int j = i + 1;
                        if (j < n && tokens.get(j).isPunct("{")) {
                            stack.push(new Frame(node, "DO_BODY", currentFunction(stack)));
                            i = j + 1;
                        } else {
                            i = j;
                        }
                        continue;
                    }
                    case "else" -> {
                        int j = i + 1;
                        if (j < n && tokens.get(j).isPunct("{")) {
                            PseudoAstNodeDto node = attach(new PseudoAstNodeDto(T_COMPOUND, "else", stack.size(), tok.line), stack);
                            stack.push(new Frame(node, "BLOCK", currentFunction(stack)));
                            i = j + 1;
                        } else {
                            i++; // else-if hoặc else một câu lệnh: để 'if' phía sau tự tạo node
                        }
                        continue;
                    }
                    case "return" -> {
                        PseudoAstNodeDto node = attach(new PseudoAstNodeDto(T_RETURN, "return", stack.size(), tok.line), stack);
                        int semi = findSemicolon(tokens, i);
                        node.setEndLine(semi < n ? tokens.get(semi).line : tok.line);
                        i++;
                        continue;
                    }
                    case "break" -> {
                        attach(new PseudoAstNodeDto(T_BREAK, "break", stack.size(), tok.line), stack);
                        i++;
                        continue;
                    }
                    case "continue" -> {
                        attach(new PseudoAstNodeDto(T_CONTINUE, "continue", stack.size(), tok.line), stack);
                        i++;
                        continue;
                    }
                    case "struct", "class", "union", "enum" -> {
                        int j = i + 1;
                        String name = (j < n && "IDENT".equals(tokens.get(j).type)) ? tokens.get(j).value : tok.value;
                        while (j < n && !tokens.get(j).isPunct("{") && !tokens.get(j).isPunct(";")) j++;
                        if (j < n && tokens.get(j).isPunct(";")) { i = j + 1; continue; }
                        if (j < n && tokens.get(j).isPunct("{")) {
                            PseudoAstNodeDto node = attach(new PseudoAstNodeDto(T_CLASS, name, stack.size(), tok.line), stack);
                            stack.push(new Frame(node, "CLASS", currentFunction(stack)));
                            i = j + 1;
                        } else { i++; }
                        continue;
                    }
                    default -> { i++; continue; } // const, static, using... bỏ qua
                }
            }

            // ================= TYPE keyword -> VariableDeclaration =================
            if ("KEYWORD".equals(tok.type) && TYPE_KEYWORDS.contains(tok.value)) {
                if (i + 1 < n && "IDENT".equals(tokens.get(i + 1).type)) {
                    Token name = tokens.get(i + 1);
                    if (i + 2 < n && (tokens.get(i + 2).isPunct("=") || tokens.get(i + 2).isPunct(";")
                            || tokens.get(i + 2).isPunct(",") || tokens.get(i + 2).isPunct("[")
                            || tokens.get(i + 2).isPunct(")"))) {
                        PseudoAstNodeDto decl = attach(new PseudoAstNodeDto(T_DECL, name.value, stack.size(), tok.line), stack);
                        decl.setDetails("type=" + tok.value);
                        i = i + 2;
                        continue;
                    }
                }
                i++;
                continue;
            }

            // ================= IDENT: Function Definition / Call =================
            if ("IDENT".equals(tok.type) && i + 1 < n && tokens.get(i + 1).isPunct("(")) {
                int cp = matchParen(tokens, i + 1);
                if (cp < 0) { i++; continue; }
                int j = cp + 1;
                Token nt = (j < n) ? tokens.get(j) : null;

                if (nt != null && nt.isPunct("{")) {
                    // --> FUNCTION DEFINITION: đẩy scope mới
                    PseudoAstNodeDto fn = attach(new PseudoAstNodeDto(T_FUNCTION, tok.value, stack.size(), tok.line), stack);
                    fn.setDetails("params=" + countParams(tokens, i + 1, cp));
                    stack.push(new Frame(fn, "FUNCTION", tok.value));
                    i = j + 1;
                    continue;
                }

                // Prototype: "int foo(int);" -> bỏ qua
                boolean prevIsType = (i - 1 >= 0 && "KEYWORD".equals(tokens.get(i - 1).type)
                        && TYPE_KEYWORDS.contains(tokens.get(i - 1).value));
                if (nt != null && nt.isPunct(";") && prevIsType) { i = cp + 1; continue; }

                // --> FUNCTION CALL (hoặc RecursiveCall nếu gọi chính hàm đang đứng)
                String callee = tok.value;
                String enclosing = currentFunction(stack);
                String callType = callee.equals(enclosing) ? T_REC_CALL : T_CALL;
                PseudoAstNodeDto call = attach(new PseudoAstNodeDto(callType, callee, stack.size(), tok.line), stack);
                call.setDetails("callee=" + callee + (T_REC_CALL.equals(callType) ? ";direct-recursion=true" : ""));
                i++; // quét tiếp bên trong ngoặc để bắt nested calls
                continue;
            }

            // ================= Đóng ngoặc nhọn: pop scope =================
            if (tok.isPunct("}")) {
                if (stack.size() > 1) {
                    Frame popped = stack.pop();
                    popped.node.setEndLine(tok.line);

                    // Xử lý đuôi "while (...);" của do-while
                    if ("DO_BODY".equals(popped.kind) && i + 1 < n && tokens.get(i + 1).isKeyword("while")) {
                        int cp = matchParen(tokens, i + 2);
                        i = (cp < 0 ? i + 2 : cp + 1);
                        if (i < n && tokens.get(i).isPunct(";")) i++;
                        continue;
                    }
                }
                i++;
                continue;
            }

            i++;
        }

        // Đóng các frame còn sót (code thiếu ngoặc)
        int lastLine = tokens.isEmpty() ? 1 : tokens.get(tokens.size() - 1).line;
        while (stack.size() > 1) {
            stack.pop().node.setEndLine(lastLine);
        }
        root.setEndLine(lastLine);
        return root;
    }

    // ==================== Tiện ích ====================

    private PseudoAstNodeDto attach(PseudoAstNodeDto node, Deque<Frame> stack) {
        stack.peek().node.addChild(node);
        return node;
    }

    private String currentFunction(Deque<Frame> stack) {
        for (Frame f : stack) {
            if ("FUNCTION".equals(f.kind)) return f.functionName;
        }
        return null;
    }

    private int matchParen(List<Token> tokens, int openIdx) {
        if (openIdx >= tokens.size() || !tokens.get(openIdx).isPunct("(")) return -1;
        int depth = 0;
        for (int k = openIdx; k < tokens.size(); k++) {
            if (tokens.get(k).isPunct("(")) depth++;
            else if (tokens.get(k).isPunct(")")) {
                depth--;
                if (depth == 0) return k;
            }
        }
        return -1;
    }

    private int findSemicolon(List<Token> tokens, int from) {
        for (int k = from; k < tokens.size(); k++) {
            if (tokens.get(k).isPunct(";") || tokens.get(k).isPunct("}")) return k;
        }
        return tokens.size();
    }

    private int countParams(List<Token> tokens, int openIdx, int closeIdx) {
        if (closeIdx < 0 || closeIdx <= openIdx + 1) return 0;
        int count = 1;
        for (int k = openIdx + 1; k < closeIdx; k++) {
            if (tokens.get(k).isPunct(",")) count++;
        }
        // "(void)" hoặc "()" -> 0
        if (count == 1 && openIdx + 2 == closeIdx && "KEYWORD".equals(tokens.get(openIdx + 1).type)
                && "void".equals(tokens.get(openIdx + 1).value)) return 0;
        return count;
    }

    // ==================== TOKENIZER ====================
    private List<Token> tokenize(String code) {
        List<Token> tokens = new ArrayList<>();
        int line = 1;
        int i = 0;
        int n = code.length();
        boolean lineStart = true;

        while (i < n) {
            char c = code.charAt(i);

            if (c == '\n') { line++; lineStart = true; i++; continue; }
            if (Character.isWhitespace(c)) { i++; continue; }

            // Comment // ...
            if (c == '/' && i + 1 < n && code.charAt(i + 1) == '/') {
                while (i < n && code.charAt(i) != '\n') i++;
                continue;
            }
            // Comment /* ... */
            if (c == '/' && i + 1 < n && code.charAt(i + 1) == '*') {
                i += 2;
                while (i + 1 < n && !(code.charAt(i) == '*' && code.charAt(i + 1) == '/')) {
                    if (code.charAt(i) == '\n') line++;
                    i++;
                }
                i += 2;
                continue;
            }
            // Preprocessor #...
            if (c == '#' && lineStart) {
                while (i < n && code.charAt(i) != '\n') {
                    if (code.charAt(i) == '\\' && i + 1 < n && code.charAt(i + 1) == '\n') { line++; i += 2; continue; }
                    i++;
                }
                continue;
            }
            lineStart = false;

            // String literal
            if (c == '"') {
                i++;
                while (i < n && code.charAt(i) != '"') {
                    if (code.charAt(i) == '\\') i++;
                    if (i < n && code.charAt(i) == '\n') line++;
                    i++;
                }
                i++;
                tokens.add(new Token("STRING", "\"\"", line));
                continue;
            }
            // Char literal
            if (c == '\'') {
                i++;
                while (i < n && code.charAt(i) != '\'') {
                    if (code.charAt(i) == '\\') i++;
                    i++;
                }
                i++;
                tokens.add(new Token("STRING", "''", line));
                continue;
            }
            // Identifier / keyword
            if (Character.isLetter(c) || c == '_') {
                int start = i;
                while (i < n && (Character.isLetterOrDigit(code.charAt(i)) || code.charAt(i) == '_')) i++;
                String word = code.substring(start, i);
                tokens.add(new Token(ALL_KEYWORDS.contains(word) ? "KEYWORD" : "IDENT", word, line));
                continue;
            }
            // Number
            if (Character.isDigit(c)) {
                while (i < n && (Character.isLetterOrDigit(code.charAt(i)) || code.charAt(i) == '.')) i++;
                tokens.add(new Token("NUMBER", "", line));
                continue;
            }
            // Punct
            tokens.add(new Token("PUNCT", String.valueOf(c), line));
            i++;
        }
        return tokens;
    }
}