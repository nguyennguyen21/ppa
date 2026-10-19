package makko.dev.infrastructure.parser;

import makko.dev.domain.entity.AstNode;
import makko.dev.domain.entity.CodeSnippetToken;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public abstract class AbstractCLikeParser implements LanguageParser {
    protected static final Logger log = LoggerFactory.getLogger(AbstractCLikeParser.class);

    private List<CodeSnippetToken> tokens;
    private int pos;

    @Override
    public AstNode parse(List<CodeSnippetToken> tokens) {
        this.tokens = tokens;
        this.pos = 0;
        AstNode root = createNode("TranslationUnit", "");

        while (!check("EOF")) {
            AstNode decl = parseExternalDeclaration();
            if (decl != null) root.getChildren().add(decl);
        }

        normalizeAst(root); // Grammar-level normalization
        return root;
    }

    protected AstNode parseExternalDeclaration() {
        if (check("IF") || check("WHILE") || check("FOR") || check("RETURN") ||
                check("LBRACE") || check("IDENTIFIER")) {
            return parseStatement();
        }
        advance(); // Skip unrecognized
        return null;
    }

    protected AstNode parseStatement() {
        if (check("LBRACE")) return parseCompoundStatement();
        if (check("IF")) return parseIfStatement();
        if (check("WHILE")) return parseWhileStatement();
        if (check("FOR")) return parseForStatement();
        if (check("RETURN")) return parseReturnStatement();
        return parseExpressionStatement();
    }

    protected AstNode parseCompoundStatement() {
        expect("LBRACE");
        AstNode block = createNode("CompoundStmt", "");
        while (!check("RBRACE") && !check("EOF")) {
            AstNode stmt = parseStatement();
            if (stmt != null) block.getChildren().add(stmt);
        }
        expect("RBRACE");
        return block.getChildren().isEmpty() ? null : block;
    }

    protected AstNode parseIfStatement() {
        expect("IF"); expect("LPAREN");
        AstNode cond = parseExpression(); expect("RPAREN");
        AstNode thenB = parseStatement();

        // Dead code elimination: if(0)
        if (cond != null && "NUMBER".equals(cond.getNodeType()) && "0".equals(cond.getNodeValue())) {
            return null;
        }

        AstNode ifNode = createNode("If", "");
        ifNode.getChildren().add(cond);
        if (thenB != null) ifNode.getChildren().add(thenB);

        if (match("ELSE")) {
            AstNode elseB = parseStatement();
            if (elseB != null) {
                AstNode elseNode = createNode("Else", "");
                elseNode.getChildren().add(elseB);
                ifNode.getChildren().add(elseNode);
            }
        }
        return ifNode;
    }

    protected AstNode parseWhileStatement() {
        expect("WHILE"); expect("LPAREN");
        AstNode cond = parseExpression(); expect("RPAREN");
        AstNode body = parseStatement();
        if (cond != null && "NUMBER".equals(cond.getNodeType()) && "0".equals(cond.getNodeValue())) return null;

        AstNode w = createNode("IterationStmt", "while");
        if (cond != null) w.getChildren().add(cond);
        if (body != null) w.getChildren().add(body);
        return w;
    }

    protected AstNode parseForStatement() {
        expect("FOR"); expect("LPAREN");
        AstNode init = check("SEMICOLON") ? null : parseExpression(); expect("SEMICOLON");
        AstNode cond = check("SEMICOLON") ? null : parseExpression(); expect("SEMICOLON");
        AstNode upd = check("RPAREN") ? null : parseExpression(); expect("RPAREN");
        AstNode body = parseStatement();

        AstNode f = createNode("IterationStmt", "for");
        if (init != null) f.getChildren().add(init);
        if (cond != null) f.getChildren().add(cond);
        if (upd != null) f.getChildren().add(upd);
        if (body != null) f.getChildren().add(body);
        return f;
    }

    protected AstNode parseReturnStatement() {
        expect("RETURN");
        AstNode r = createNode("Return", "");
        if (!check("SEMICOLON")) r.getChildren().add(parseExpression());
        expect("SEMICOLON");
        return r;
    }

    protected AstNode parseExpressionStatement() {
        if (match("SEMICOLON")) return null;
        AstNode e = parseExpression();
        expect("SEMICOLON");
        return e;
    }

    protected AstNode parseExpression() { return parseAssignment(); }

    protected AstNode parseAssignment() {
        AstNode left = parseAdditive();

        if (check("ASSIGN")) {
            advance();
            AstNode right = parseAssignment();
            AstNode a = createNode("Assignment", "=");
            a.getChildren().add(left); a.getChildren().add(right);
            return a;
        }

        // 🌟 NORMALIZATION: x += y ==> x = x + y
        if (check("PLUS_ASSIGN") || check("MINUS_ASSIGN") ||
                check("MUL_ASSIGN") || check("DIV_ASSIGN")) {

            // ✅ FIX: Sử dụng helper getTokenTypeName() thay vì getType()
            String op = getTokenTypeName(current());
            advance();
            AstNode right = parseAssignment();

            String mathOp = switch (op) {
                case "PLUS_ASSIGN" -> "Plus";
                case "MINUS_ASSIGN" -> "Minus";
                case "MUL_ASSIGN" -> "Multiply";
                case "DIV_ASSIGN" -> "Divide";
                default -> "Plus";
            };

            AstNode math = createNode(mathOp, "");
            math.getChildren().add(cloneNode(left));
            math.getChildren().add(right);

            AstNode a = createNode("Assignment", "=");
            a.getChildren().add(left); a.getChildren().add(math);
            return a;
        }

        // 🌟 NORMALIZATION: x++ ==> x = x + 1
        if (check("INCREMENT") || check("DECREMENT")) {
            // ✅ FIX: Sử dụng helper getTokenTypeName()
            String op = getTokenTypeName(current());
            advance();
            AstNode one = createNode("Number", "1");
            String mathOp = op.equals("INCREMENT") ? "Plus" : "Minus";

            AstNode math = createNode(mathOp, "");
            math.getChildren().add(cloneNode(left));
            math.getChildren().add(one);

            AstNode a = createNode("Assignment", "=");
            a.getChildren().add(left); a.getChildren().add(math);
            return a;
        }

        return left;
    }

    protected AstNode parseAdditive() {
        AstNode left = parsePrimary();
        while (check("PLUS") || check("MINUS")) {
            // ✅ FIX: So sánh trực tiếp với Enum hoặc dùng helper
            String opName = getTokenTypeName(current());
            String op = opName.equals("PLUS") ? "Plus" : "Minus";
            advance();
            AstNode right = parsePrimary();
            AstNode n = createNode(op, "");
            n.getChildren().add(left); n.getChildren().add(right);
            left = n;
        }
        return left;
    }

    protected AstNode parsePrimary() {
        if (check("NUMBER")) { CodeSnippetToken t = advance(); return createNode("Number", t.getTokenData()); }
        if (check("STRING_LITERAL") || check("CHAR_LITERAL")) { CodeSnippetToken t = advance(); return createNode("Literal", t.getTokenData()); }
        if (check("IDENTIFIER")) {
            CodeSnippetToken t = advance();
            AstNode id = createNode("Identifier", t.getTokenData());
            if (check("LPAREN")) {
                advance();
                AstNode call = createNode("FunctionCall", t.getTokenData());
                call.getChildren().add(id);
                if (!check("RPAREN")) {
                    call.getChildren().add(parseExpression());
                    while (match("COMMA")) call.getChildren().add(parseExpression());
                }
                expect("RPAREN");
                return call;
            }
            return id;
        }
        if (check("LPAREN")) {
            advance();
            AstNode e = parseExpression();
            expect("RPAREN");
            return e;
        }
        if (!check("EOF") && !check("SEMICOLON") && !check("RBRACE")) advance();
        return createNode("Unknown", "");
    }

    // ==================== Helpers & Normalization ====================
    protected AstNode createNode(String type, String value) {
        AstNode n = new AstNode();
        n.setNodeType(type); n.setNodeValue(value);
        n.setChildren(new ArrayList<>());
        return n;
    }

    protected AstNode cloneNode(AstNode o) {
        if (o == null) return null;
        AstNode c = createNode(o.getNodeType(), o.getNodeValue());
        if (o.getChildren() != null) {
            for (AstNode ch : o.getChildren()) c.getChildren().add(cloneNode(ch));
        }
        return c;
    }

    protected void normalizeAst(AstNode node) {
        if (node == null || node.getChildren() == null) return;
        for (AstNode c : node.getChildren()) normalizeAst(c);
        node.getChildren().removeIf(Objects::isNull);
    }

    // ✅ FIX: Helper methods để xử lý Entity CodeSnippetToken đúng cách
    protected CodeSnippetToken current() {
        return pos < tokens.size() ? tokens.get(pos) : tokens.get(tokens.size() - 1);
    }

    /**
     * Lấy tên của TokenType dưới dạng String để so sánh logic Parser.
     * Ví dụ: TokenType.IDENTIFIER -> "IDENTIFIER"
     */
    protected String getTokenTypeName(CodeSnippetToken token) {
        return token.getTokenType() != null ? token.getTokenType() : "UNKNOWN";
    }

    /**
     * Kiểm tra xem token hiện tại có khớp với tên loại token mong muốn không.
     */
    protected boolean check(String expectedTypeName) {
        CodeSnippetToken current = current();
        // So sánh với tên của Enum (VD: "IDENTIFIER") hoặc với dữ liệu token (VD: "if", "0")
        String currentType = getTokenTypeName(current);
        String currentData = current.getTokenData();

        return expectedTypeName.equalsIgnoreCase(currentType) ||
                expectedTypeName.equalsIgnoreCase(currentData);
    }

    protected boolean match(String t) {
        if (check(t)) { advance(); return true; }
        return false;
    }

    protected CodeSnippetToken advance() {
        CodeSnippetToken t = current();
        if (pos < tokens.size() - 1) pos++;
        return t;
    }

    protected void expect(String t) {
        if (!check(t)) {
            log.warn("Expected {} but got {} (Type: {}) at pos {}",
                    t, current().getTokenData(), getTokenTypeName(current()), pos);
        }
        advance();
    }
}