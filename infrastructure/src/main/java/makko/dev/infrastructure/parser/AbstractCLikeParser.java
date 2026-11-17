package makko.dev.infrastructure.parser;

import makko.dev.domain.entity.AstNode;
import makko.dev.domain.entity.CodeSnippetToken;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

public abstract class AbstractCLikeParser implements LanguageParser {
    protected static final Logger log = LoggerFactory.getLogger(AbstractCLikeParser.class);

    private static final Set<String> TYPE_KEYWORDS = Set.of(
            "void", "char", "short", "int", "long", "float", "double",
            "signed", "unsigned", "bool", "auto", "size_t", "string",
            "const", "volatile", "static", "extern", "register", "inline",
            "struct", "union", "enum", "class", "typename", "template"
    );

    private static final Set<String> QUALIFIER_KEYWORDS = Set.of(
            "const", "volatile", "static", "extern", "register", "inline",
            "unsigned", "signed", "long", "short", "virtual", "explicit",
            "constexpr", "mutable", "friend", "public", "private", "protected"
    );

    private static final Set<String> ASSIGNMENT_OPS = Set.of(
            "ASSIGN", "PLUS_ASSIGN", "MINUS_ASSIGN", "MUL_ASSIGN", "DIV_ASSIGN",
            "MOD_ASSIGN", "SHIFT_LEFT_ASSIGN", "SHIFT_RIGHT_ASSIGN",
            "BIT_AND_ASSIGN", "BIT_OR_ASSIGN", "BIT_XOR_ASSIGN"
    );

    protected List<CodeSnippetToken> tokens = new ArrayList<>();
    protected int pos = 0;
    protected String currentFunctionName = null;
    protected final List<String> parseErrors = new ArrayList<>();
    private int savedPos = 0;

    @Override
    public synchronized AstNode parse(List<CodeSnippetToken> tokens) {
        this.tokens = tokens != null ? tokens : new ArrayList<>();
        this.pos = 0;
        this.currentFunctionName = null;
        this.parseErrors.clear();
        AstNode root = createNode("TranslationUnit", "");

        int guard = 0;
        int lastPos = -1;
        while (!isEof()) {
            int before = pos;
            AstNode decl = parseExternalDeclaration();
            if (decl != null) {
                root.getChildren().add(decl);
            }
            if (pos == before && !isEof()) {
                // Prevent infinite loops on unrecognized input.
                recordError("Unexpected token: " + tokenText(current()));
                advance();
            }
            if (pos == lastPos) {
                advance();
            }
            lastPos = pos;
            if (++guard > 100000) {
                recordError("Parser guard triggered");
                break;
            }
        }
        normalizeAst(root);
        return root;
    }

    public List<String> getParseErrors() {
        return new ArrayList<>(parseErrors);
    }

    // ================= External declarations =================

    protected AstNode parseExternalDeclaration() {
        if (isEof()) return null;
        if (check("LBRACE")) return parseCompoundStatement();

        if (checkKeyword("template")) return parseTemplateDeclaration();
        if (checkKeyword("namespace")) return parseNamespaceDefinition();
        if (checkKeyword("class") || checkKeyword("struct") ||
                checkKeyword("union") || checkKeyword("enum")) {
            return parseTypeDefinition();
        }
        if (isDeclarationStart()) {
            return parseDeclaration();
        }
        return parseStatement();
    }

    protected boolean isDeclarationStart() {
        if (isTypeStart()) return true;
        if (check("KEYWORD")) {
            String d = lowerData(current());
            return d.equals("typedef") || d.equals("extern") || d.equals("static") ||
                    d.equals("const") || d.equals("inline") || d.equals("virtual") ||
                    d.equals("constexpr") || d.equals("using");
        }
        return false;
    }

    protected boolean isTypeStart() {
        if (check("KEYWORD")) {
            String d = lowerData(current());
            if (TYPE_KEYWORDS.contains(d)) return true;
            if (QUALIFIER_KEYWORDS.contains(d)) return true;
        }
        if (current() != null) {
            String d = lowerData(current());
            if (TYPE_KEYWORDS.contains(d) || QUALIFIER_KEYWORDS.contains(d)) return true;
        }
        if (check("INT") || check("CHAR") || check("DOUBLE") || check("FLOAT") ||
                check("VOID") || check("LONG") || check("SHORT") || check("BOOL") ||
                check("UNSIGNED") || check("SIGNED") || check("STRUCT") ||
                check("UNION") || check("ENUM") || check("TYPEDEF_NAME") ||
                check("CONST") || check("VOLATILE") || check("STATIC") ||
                check("EXTERN") || check("INLINE") || check("REGISTER")) {
            return true;
        }
        if (check("IDENTIFIER")) {
            CodeSnippetToken next = peek(1);
            if (next != null) {
                String nd = next.getTokenData();
                String nt = getTokenTypeName(next);
                if (nd != null && (nd.equals("::") || nd.equals("<"))) return true;
                if (nt != null && (nt.equalsIgnoreCase("IDENTIFIER") || nt.equalsIgnoreCase("TYPEDEF_NAME"))) {
                    return true;
                }
            }
        }
        return false;
    }

    protected AstNode parseType() {
        StringBuilder sb = new StringBuilder();
        // qualifiers
        while (isQualifierToken(current())) {
            if (sb.length() > 0) sb.append(' ');
            sb.append(current().getTokenData());
            advance();
        }
        // base type
        if (check("IDENTIFIER") || check("TYPEDEF_NAME") || check("KEYWORD")) {
            // qualified name
            String qname = parseQualifiedTypeName();
            if (sb.length() > 0) sb.append(' ');
            sb.append(qname);
        } else if (check("INT") || check("CHAR") || check("DOUBLE") || check("FLOAT") ||
                check("VOID") || check("LONG") || check("SHORT") || check("BOOL") ||
                check("UNSIGNED") || check("SIGNED") || check("STRUCT") ||
                check("UNION") || check("ENUM")) {
            if (sb.length() > 0) sb.append(' ');
            sb.append(current().getTokenData());
            advance();
        } else {
            recordError("Expected type");
            return createNode("Type", "unknown");
        }
        // pointers / references
        while (check("MULTIPLY") || check("BIT_AND") || check("AND") || check("*") || check("&")) {
            String op = current().getTokenData();
            if (op == null || op.isBlank()) op = getTokenTypeName(current());
            sb.append(op.trim());
            advance();
        }
        return createNode("Type", sb.toString().trim());
    }

    protected String parseQualifiedTypeName() {
        StringBuilder sb = new StringBuilder();
        if (check("IDENTIFIER") || check("TYPEDEF_NAME") || check("KEYWORD")) {
            sb.append(current().getTokenData());
            advance();
        }
        while (match("::")) {
            sb.append("::");
            if (check("IDENTIFIER") || check("TYPEDEF_NAME") || check("KEYWORD")) {
                sb.append(current().getTokenData());
                advance();
            } else {
                recordError("Expected identifier after ::");
                break;
            }
        }
        if (check("<")) {
            sb.append(parseTemplateArgumentList());
        }
        return sb.toString();
    }

    protected String parseTemplateArgumentList() {
        StringBuilder sb = new StringBuilder();
        if (!match("<")) {
            return "";
        }
        sb.append("<");
        int depth = 1;
        while (!isEof() && depth > 0) {
            if (check("<")) {
                sb.append(parseTemplateArgumentList());
                continue;
            }
            if (check(">")) {
                advance();
                sb.append(">");
                depth--;
                if (depth == 0) break;
                continue;
            }
            if (check("COMMA") && depth == 1) {
                sb.append(current().getTokenData());
                advance();
                continue;
            }
            sb.append(current().getTokenData());
            advance();
        }
        return sb.toString();
    }

    protected boolean isQualifierToken(CodeSnippetToken t) {
        if (t == null) return false;
        String data = t.getTokenData();
        if (data == null) return false;
        return QUALIFIER_KEYWORDS.contains(data.toLowerCase());
    }

    protected AstNode parseDeclaration() {
        AstNode typeNode = parseType();
        if (checkKeyword("using")) {
            // using ns::name; or using namespace ...
            StringBuilder sb = new StringBuilder("using");
            while (!isEof() && !check("SEMICOLON")) {
                sb.append(' ').append(current().getTokenData());
                advance();
            }
            match("SEMICOLON");
            return createNode("UsingDeclaration", sb.toString());
        }

        // Function definition / prototype
        if (check("IDENTIFIER") && peek(1) != null && "(".equals(peek(1).getTokenData())) {
            String name = current().getTokenData();
            advance();
            return parseFunctionDefinitionRest(name, typeNode);
        }

        // Variable declaration(s)
        List<AstNode> declarators = new ArrayList<>();
        do {
            AstNode varNode = createNode("VariableDeclaration", "");
            varNode.getChildren().add(cloneNode(typeNode));
            if (check("IDENTIFIER")) {
                varNode.getChildren().add(createNode("Identifier", current().getTokenData()));
                advance();
            } else if (check("MULTIPLY") || check("*")) {
                // pointer declarator without name? skip
            }
            // array dimensions
            while (check("LSQBRACKET")) {
                advance();
                AstNode dim = createNode("ArrayDimension", "");
                if (!check("RSQBRACKET")) {
                    dim.getChildren().add(parseExpression());
                }
                expect("RSQBRACKET");
                varNode.getChildren().add(dim);
            }
            // initializer
            if (match("=") || match("ASSIGN")) {
                AstNode init = parseAssignment();
                // Represent initializer as assignment-like expression for stability.
                AstNode assign = createNode("AssignmentExpression", "=");
                // left placeholder is the declared identifier; reuse last identifier node if possible
                AstNode idNode = findLastIdentifier(varNode);
                assign.getChildren().add(idNode != null ? cloneNode(idNode) : createNode("Identifier", ""));
                assign.getChildren().add(init);
                varNode.getChildren().add(assign);
            }
            declarators.add(varNode);
        } while (match("COMMA"));

        match("SEMICOLON");

        if (declarators.size() == 1) return declarators.get(0);
        AstNode declList = createNode("DeclarationList", "");
        declList.getChildren().addAll(declarators);
        return declList;
    }

    protected AstNode parseFunctionDefinitionRest(String name, AstNode typeNode) {
        String previousFunction = currentFunctionName;
        currentFunctionName = name;
        AstNode fn = createNode("FunctionDefinition", name);
        if (typeNode != null) fn.getChildren().add(cloneNode(typeNode));
        fn.getChildren().add(createNode("Identifier", name));

        // parameters
        expect("LPAREN");
        AstNode params = createNode("ParameterList", "");
        if (!check("RPAREN")) {
            do {
                if (check("RPAREN")) break;
                AstNode param = parseParameter();
                if (param != null) params.getChildren().add(param);
            } while (match("COMMA"));
        }
        expect("RPAREN");
        if (!params.getChildren().isEmpty()) fn.getChildren().add(params);

        // body
        AstNode body = null;
        if (check("LBRACE")) {
            body = parseCompoundStatement();
        } else if (check("SEMICOLON")) {
            match("SEMICOLON");
        } else {
            // skip to semicolon/brace
            while (!isEof() && !check("SEMICOLON") && !check("LBRACE")) advance();
            match("SEMICOLON");
        }
        if (body != null) fn.getChildren().add(body);

        currentFunctionName = previousFunction;
        return fn;
    }

    protected AstNode parseParameter() {
        if (check("RPAREN")) return null;
        AstNode typeNode = parseType();
        AstNode param = createNode("ParameterDeclaration", "");
        param.getChildren().add(cloneNode(typeNode));
        if (check("IDENTIFIER")) {
            param.getChildren().add(createNode("Identifier", current().getTokenData()));
            advance();
        }
        // array dimensions
        while (check("LSQBRACKET")) {
            advance();
            expect("RSQBRACKET");
        }
        return param;
    }

    protected AstNode parseTypeDefinition() {
        String kind = lowerData(current());
        advance();
        String name = kind;
        if (check("IDENTIFIER")) {
            name = current().getTokenData();
            advance();
        }
        // skip template args for class template? already handled outside maybe
        // base class list
        while (!isEof() && !check("LBRACE") && !check("SEMICOLON")) advance();
        if (check("SEMICOLON")) {
            match("SEMICOLON");
            return createNode("TypeDeclaration", name);
        }
        if (!check("LBRACE")) {
            match("SEMICOLON");
            return createNode("TypeDeclaration", name);
        }
        AstNode node = createNode(kind.equals("class") ? "ClassDefinition" :
                kind.equals("struct") ? "StructDefinition" :
                kind.equals("union") ? "UnionDefinition" : "EnumDefinition", name);
        expect("LBRACE");
        while (!isEof() && !check("RBRACE")) {
            if (check("KEYWORD")) {
                String d = lowerData(current());
                if (d.equals("public") || d.equals("private") || d.equals("protected")) {
                    advance();
                    match("COLON");
                    continue;
                }
            }
            AstNode member = parseExternalDeclaration();
            if (member != null) node.getChildren().add(member);
        }
        expect("RBRACE");
        match("SEMICOLON");
        return node;
    }

    protected AstNode parseNamespaceDefinition() {
        advance(); // namespace
        String name = "anonymous";
        if (check("IDENTIFIER")) {
            name = current().getTokenData();
            advance();
        }
        AstNode node = createNode("NamespaceDefinition", name);
        if (check("LBRACE")) {
            expect("LBRACE");
            while (!isEof() && !check("RBRACE")) {
                AstNode decl = parseExternalDeclaration();
                if (decl != null) node.getChildren().add(decl);
                if (pos == pos) { /* no-op */ }
            }
            expect("RBRACE");
        } else {
            match("SEMICOLON");
        }
        return node;
    }

    protected AstNode parseTemplateDeclaration() {
        advance(); // template
        String args = "";
        if (check("<")) {
            args = parseTemplateArgumentList();
        }
        AstNode inner = parseExternalDeclaration();
        AstNode node = createNode("TemplateDeclaration", args);
        if (inner != null) node.getChildren().add(inner);
        return node;
    }

    // ================= Statements =================

    protected AstNode parseStatement() {
        if (isEof()) return null;
        if (check("LBRACE")) return parseCompoundStatement();
        if (checkKeyword("if")) return parseIfStatement();
        if (checkKeyword("switch")) return parseSwitchStatement();
        if (checkKeyword("while")) return parseWhileStatement();
        if (checkKeyword("do")) return parseDoWhileStatement();
        if (checkKeyword("for")) return parseForStatement();
        if (checkKeyword("return")) return parseReturnStatement();
        if (checkKeyword("break")) { advance(); match("SEMICOLON"); return createNode("BreakStatement", "break"); }
        if (checkKeyword("continue")) { advance(); match("SEMICOLON"); return createNode("ContinueStatement", "continue"); }
        if (checkKeyword("case")) {
            // stray case
            advance();
            AstNode val = parseExpression();
            match("COLON");
            return createNode("CaseLabel", val != null ? val.getNodeValue() : "");
        }
        if (checkKeyword("default")) {
            advance();
            match("COLON");
            return createNode("DefaultLabel", "default");
        }
        if (isDeclarationStart()) {
            AstNode decl = parseDeclaration();
            return decl;
        }
        return parseExpressionStatement();
    }

    protected AstNode parseCompoundStatement() {
        expect("LBRACE");
        AstNode block = createNode("CompoundStatement", "");
        while (!isEof() && !check("RBRACE")) {
            AstNode stmt = parseStatement();
            if (stmt != null) block.getChildren().add(stmt);
        }
        expect("RBRACE");
        return block;
    }

    protected AstNode parseIfStatement() {
        expect("IF");
        expect("LPAREN");
        AstNode cond = parseExpression();
        expect("RPAREN");
        AstNode thenStmt = parseStatement();
        AstNode ifNode = createNode("IfStatement", "");
        if (cond != null) ifNode.getChildren().add(cond);
        if (thenStmt != null) ifNode.getChildren().add(thenStmt);
        if (matchKeyword("else")) {
            AstNode elseStmt = parseStatement();
            AstNode elseNode = createNode("Else", "");
            if (elseStmt != null) elseNode.getChildren().add(elseStmt);
            ifNode.getChildren().add(elseNode);
        }
        return ifNode;
    }

    protected AstNode parseWhileStatement() {
        expect("WHILE");
        expect("LPAREN");
        AstNode cond = parseExpression();
        expect("RPAREN");
        AstNode body = parseStatement();
        AstNode node = createNode("WhileStatement", "");
        if (cond != null) node.getChildren().add(cond);
        if (body != null) node.getChildren().add(body);
        return node;
    }

    protected AstNode parseDoWhileStatement() {
        expect("DO");
        AstNode body = parseStatement();
        expectKeyword("while");
        expect("LPAREN");
        AstNode cond = parseExpression();
        expect("RPAREN");
        match("SEMICOLON");
        AstNode node = createNode("DoStatement", "");
        if (body != null) node.getChildren().add(body);
        if (cond != null) node.getChildren().add(cond);
        return node;
    }

    protected AstNode parseForStatement() {
        expect("FOR");
        expect("LPAREN");
        AstNode init = null;
        if (!check("SEMICOLON")) {
            if (isTypeStart()) {
                AstNode typeNode = parseType();
                if (check("IDENTIFIER")) {
                    AstNode varNode = createNode("VariableDeclaration", "");
                    varNode.getChildren().add(cloneNode(typeNode));
                    varNode.getChildren().add(createNode("Identifier", current().getTokenData()));
                    advance();
                    if (match("=") || match("ASSIGN")) {
                        AstNode initExpr = parseAssignment();
                        AstNode assign = createNode("AssignmentExpression", "=");
                        AstNode idNode = findLastIdentifier(varNode);
                        assign.getChildren().add(idNode != null ? cloneNode(idNode) : createNode("Identifier", ""));
                        assign.getChildren().add(initExpr);
                        varNode.getChildren().add(assign);
                    }
                    init = varNode;
                } else {
                    init = parseExpression();
                }
            } else {
                init = parseExpression();
            }
        }
        expect("SEMICOLON");
        AstNode cond = check("SEMICOLON") ? null : parseExpression();
        expect("SEMICOLON");
        AstNode upd = check("RPAREN") ? null : parseExpression();
        expect("RPAREN");
        AstNode body = parseStatement();
        AstNode node = createNode("ForStatement", "");
        if (init != null) node.getChildren().add(init);
        if (cond != null) node.getChildren().add(cond);
        if (upd != null) node.getChildren().add(upd);
        if (body != null) node.getChildren().add(body);
        return node;
    }

    protected AstNode parseSwitchStatement() {
        expect("SWITCH");
        expect("LPAREN");
        AstNode expr = parseExpression();
        expect("RPAREN");
        AstNode node = createNode("SwitchStatement", "");
        if (expr != null) node.getChildren().add(expr);
        if (check("LBRACE")) {
            expect("LBRACE");
            while (!isEof() && !check("RBRACE")) {
                if (checkKeyword("case")) {
                    advance();
                    AstNode label = parseExpression();
                    match("COLON");
                    AstNode caseNode = createNode("CaseStatement", label != null ? label.getNodeValue() : "");
                    if (label != null) caseNode.getChildren().add(label);
                    while (!isEof() && !check("RBRACE") && !checkKeyword("case") &&
                            !checkKeyword("default")) {
                        if (checkKeyword("break")) {
                            advance();
                            match("SEMICOLON");
                            caseNode.getChildren().add(createNode("BreakStatement", "break"));
                            break;
                        }
                        AstNode s = parseStatement();
                        if (s != null) caseNode.getChildren().add(s);
                    }
                    node.getChildren().add(caseNode);
                } else if (checkKeyword("default")) {
                    advance();
                    match("COLON");
                    AstNode defNode = createNode("DefaultStatement", "default");
                    while (!isEof() && !check("RBRACE") && !checkKeyword("case") &&
                            !checkKeyword("default")) {
                        if (checkKeyword("break")) {
                            advance();
                            match("SEMICOLON");
                            defNode.getChildren().add(createNode("BreakStatement", "break"));
                            break;
                        }
                        AstNode s = parseStatement();
                        if (s != null) defNode.getChildren().add(s);
                    }
                    node.getChildren().add(defNode);
                } else {
                    AstNode s = parseStatement();
                    if (s != null) node.getChildren().add(s);
                }
            }
            expect("RBRACE");
        }
        return node;
    }

    protected AstNode parseReturnStatement() {
        expect("RETURN");
        AstNode node = createNode("ReturnStatement", "");
        if (!check("SEMICOLON")) {
            node.getChildren().add(parseExpression());
        }
        match("SEMICOLON");
        return node;
    }

    protected AstNode parseExpressionStatement() {
        if (match("SEMICOLON")) return null;
        AstNode e = parseExpression();
        match("SEMICOLON");
        return e;
    }

    // ================= Expressions =================

    protected AstNode parseExpression() {
        return parseAssignment();
    }

    protected AstNode parseAssignment() {
        AstNode left = parseConditional();
        if (left != null && isAssignmentOp(current())) {
            String op = getTokenTypeName(current());
            String opData = current().getTokenData();
            advance();
            AstNode right = parseAssignment();
            if (opData != null && opData.endsWith("=") && !opData.equals("=") && opData.length() > 1) {
                String mathOp = opData.substring(0, opData.length() - 1).trim();
                AstNode math = createNode("BinaryExpression", mathOp);
                math.getChildren().add(cloneNode(left));
                math.getChildren().add(right);
                AstNode assign = createNode("AssignmentExpression", "=");
                assign.getChildren().add(left);
                assign.getChildren().add(math);
                return assign;
            }
            if (op.equals("PLUS_ASSIGN") || op.equals("MINUS_ASSIGN") ||
                    op.equals("MUL_ASSIGN") || op.equals("DIV_ASSIGN")) {
                String mathOp = switch (op) {
                    case "PLUS_ASSIGN" -> "+";
                    case "MINUS_ASSIGN" -> "-";
                    case "MUL_ASSIGN" -> "*";
                    case "DIV_ASSIGN" -> "/";
                    default -> "+";
                };
                AstNode math = createNode("BinaryExpression", mathOp);
                math.getChildren().add(cloneNode(left));
                math.getChildren().add(right);
                AstNode assign = createNode("AssignmentExpression", "=");
                assign.getChildren().add(left);
                assign.getChildren().add(math);
                return assign;
            }
            AstNode assign = createNode("AssignmentExpression", "=");
            assign.getChildren().add(left);
            assign.getChildren().add(right);
            return assign;
        }
        // postfix increment/decrement normalization
        if (left != null && (check("INCREMENT") || check("DECREMENT"))) {
            String op = check("INCREMENT") ? "+" : "-";
            advance();
            AstNode one = createNode("NumberLiteral", "1");
            AstNode math = createNode("BinaryExpression", op);
            math.getChildren().add(cloneNode(left));
            math.getChildren().add(one);
            AstNode assign = createNode("AssignmentExpression", "=");
            assign.getChildren().add(left);
            assign.getChildren().add(math);
            return assign;
        }
        return left;
    }

    protected AstNode parseConditional() {
        AstNode cond = parseLogicalOr();
        if (match("?")) {
            AstNode thenExpr = parseExpression();
            expect("COLON");
            AstNode elseExpr = parseConditional();
            AstNode node = createNode("TernaryExpression", "?:");
            node.getChildren().add(cond);
            node.getChildren().add(thenExpr);
            node.getChildren().add(elseExpr);
            return node;
        }
        return cond;
    }

    protected AstNode parseLogicalOr() {
        AstNode left = parseLogicalAnd();
        while (check("OR") || check("||")) {
            advance();
            AstNode right = parseLogicalAnd();
            AstNode node = createNode("BinaryExpression", "||");
            node.getChildren().add(left);
            node.getChildren().add(right);
            left = node;
        }
        return left;
    }

    protected AstNode parseLogicalAnd() {
        AstNode left = parseEquality();
        while (check("AND") || check("&&")) {
            advance();
            AstNode right = parseEquality();
            AstNode node = createNode("BinaryExpression", "&&");
            node.getChildren().add(left);
            node.getChildren().add(right);
            left = node;
        }
        return left;
    }

    protected AstNode parseEquality() {
        AstNode left = parseRelational();
        while (check("EQUAL") || check("==") || check("NOT_EQUAL") || check("!=")) {
            String op = current().getTokenData();
            if (op == null || op.isBlank()) op = getTokenTypeName(current());
            advance();
            AstNode right = parseRelational();
            AstNode node = createNode("BinaryExpression", op);
            node.getChildren().add(left);
            node.getChildren().add(right);
            left = node;
        }
        return left;
    }

    protected AstNode parseRelational() {
        AstNode left = parseAdditive();
        while (check("LESS") || check("<") || check("GREATER") || check(">") ||
                check("LESS_EQUAL") || check("<=") || check("GREATER_EQUAL") || check(">=")) {
            String op = current().getTokenData();
            if (op == null || op.isBlank()) op = getTokenTypeName(current());
            advance();
            AstNode right = parseAdditive();
            AstNode node = createNode("BinaryExpression", op);
            node.getChildren().add(left);
            node.getChildren().add(right);
            left = node;
        }
        return left;
    }

    protected AstNode parseAdditive() {
        AstNode left = parseMultiplicative();
        while (check("PLUS") || check("+") || check("MINUS") || check("-")) {
            String op = current().getTokenData();
            if (op == null || op.isBlank()) op = getTokenTypeName(current());
            advance();
            AstNode right = parseMultiplicative();
            AstNode node = createNode("BinaryExpression", op);
            node.getChildren().add(left);
            node.getChildren().add(right);
            left = node;
        }
        return left;
    }

    protected AstNode parseMultiplicative() {
        AstNode left = parseUnary();
        while (check("MULTIPLY") || check("*") || check("DIVIDE") || check("/") ||
                check("MODULO") || check("%")) {
            String op = current().getTokenData();
            if (op == null || op.isBlank()) op = getTokenTypeName(current());
            advance();
            AstNode right = parseUnary();
            AstNode node = createNode("BinaryExpression", op);
            node.getChildren().add(left);
            node.getChildren().add(right);
            left = node;
        }
        return left;
    }

    protected AstNode parseUnary() {
        if (check("INCREMENT") || check("++") || check("DECREMENT") || check("--") ||
                check("PLUS") || check("+") || check("MINUS") || check("-") ||
                check("NOT") || check("!") || check("BIT_NOT") || check("~") ||
                check("MULTIPLY") || check("*") || check("BIT_AND") || check("&")) {
            String op = current().getTokenData();
            if (op == null || op.isBlank()) op = getTokenTypeName(current());
            advance();
            AstNode operand = parseUnary();
            AstNode node = createNode("UnaryExpression", op);
            node.getChildren().add(operand);
            return node;
        }
        if (check("LPAREN")) {
            int saved = pos;
            advance();
            if (isTypeStart()) {
                AstNode typeNode = parseType();
                if (check("RPAREN")) {
                    advance();
                    AstNode expr = parseUnary();
                    AstNode cast = createNode("CastExpression", "");
                    cast.getChildren().add(typeNode);
                    cast.getChildren().add(expr);
                    return cast;
                }
            }
            pos = saved;
        }
        if (checkKeyword("sizeof")) {
            advance();
            AstNode node = createNode("SizeofExpression", "sizeof");
            if (check("LPAREN")) {
                advance();
                if (isTypeStart()) {
                    node.getChildren().add(parseType());
                } else {
                    node.getChildren().add(parseExpression());
                }
                expect("RPAREN");
            } else {
                node.getChildren().add(parseUnary());
            }
            return node;
        }
        return parsePostfix();
    }

    protected AstNode parsePostfix() {
        AstNode node = parsePrimary();
        while (true) {
            if (check("LSQBRACKET")) {
                advance();
                AstNode index = parseExpression();
                expect("RSQBRACKET");
                AstNode arr = createNode("ArraySubscript", "");
                arr.getChildren().add(node);
                arr.getChildren().add(index);
                node = arr;
            } else if (check("LPAREN")) {
                // function call
                advance();
                String callee = extractCallee(node);
                AstNode call = createNode(isRecursiveCall(callee) ? "RecursiveCall" : "FunctionCall", callee);
                // keep callee node as first child for compatibility
                call.getChildren().add(cloneNode(node));
                if (!check("RPAREN")) {
                    call.getChildren().add(parseExpression());
                    while (match("COMMA")) {
                        call.getChildren().add(parseExpression());
                    }
                }
                expect("RPAREN");
                node = call;
            } else if (check("DOT") || check(".") || check("ARROW") || check("->")) {
                String op = current().getTokenData();
                if (op == null || op.isBlank()) op = getTokenTypeName(current());
                advance();
                String member = "";
                if (check("IDENTIFIER")) {
                    member = current().getTokenData();
                    advance();
                }
                AstNode memberNode = createNode("MemberExpression", op);
                memberNode.getChildren().add(node);
                memberNode.getChildren().add(createNode("Identifier", member));
                node = memberNode;
            } else if (check("INCREMENT") || check("++") || check("DECREMENT") || check("--")) {
                String op = current().getTokenData();
                if (op == null || op.isBlank()) op = getTokenTypeName(current());
                advance();
                AstNode pe = createNode("UnaryExpression", op + " (postfix)");
                pe.getChildren().add(node);
                node = pe;
            } else {
                break;
            }
        }
        return node;
    }

    protected AstNode parsePrimary() {
        if (isEof()) return null;
        if (check("NUMBER")) {
            CodeSnippetToken t = advance();
            return createNode("NumberLiteral", t.getTokenData());
        }
        if (check("STRING_LITERAL")) {
            CodeSnippetToken t = advance();
            return createNode("StringLiteral", t.getTokenData());
        }
        if (check("CHAR_LITERAL")) {
            CodeSnippetToken t = advance();
            return createNode("CharLiteral", t.getTokenData());
        }
        if (check("IDENTIFIER")) {
            CodeSnippetToken t = advance();
            return createNode("Identifier", t.getTokenData());
        }
        if (check("LPAREN")) {
            advance();
            AstNode e = parseExpression();
            expect("RPAREN");
            return e;
        }
        if (!check("SEMICOLON") && !check("RBRACE") && !check("EOF") && !check("TOKEN_EOF")) {
            recordError("Unexpected token in expression: " + tokenText(current()));
            advance();
            return createNode("Unknown", tokenText(current()));
        }
        return null;
    }

    // ================= Helpers =================

    protected String extractCallee(AstNode node) {
        if (node == null) return "";
        if ("Identifier".equals(node.getNodeType())) return node.getNodeValue();
        if ("MemberExpression".equals(node.getNodeType()) && node.getChildren() != null && !node.getChildren().isEmpty()) {
            AstNode last = node.getChildren().get(node.getChildren().size() - 1);
            if ("Identifier".equals(last.getNodeType())) return last.getNodeValue();
        }
        return node.getNodeValue() == null ? "" : node.getNodeValue();
    }

    protected boolean isRecursiveCall(String callee) {
        return callee != null && !callee.isBlank() && callee.equals(currentFunctionName);
    }

    protected AstNode findLastIdentifier(AstNode node) {
        if (node == null) return null;
        if ("Identifier".equals(node.getNodeType())) return node;
        if (node.getChildren() != null) {
            for (int i = node.getChildren().size() - 1; i >= 0; i--) {
                AstNode found = findLastIdentifier(node.getChildren().get(i));
                if (found != null) return found;
            }
        }
        return null;
    }

    protected boolean isAssignmentOp(CodeSnippetToken t) {
        if (t == null) return false;
        String type = getTokenTypeName(t);
        if (ASSIGNMENT_OPS.contains(type)) return true;
        String data = t.getTokenData();
        return data != null && (data.equals("=") || data.endsWith("="));
    }

    protected boolean checkKeyword(String keyword) {
        if (!check("KEYWORD")) {
            // also allow direct data match for keyword tokens stored as their own TokenType
            if (current() != null && keyword.equalsIgnoreCase(current().getTokenData())) {
                // ensure it is not an identifier? accept
                return true;
            }
            return false;
        }
        return keyword.equalsIgnoreCase(current().getTokenData());
    }

    protected boolean matchKeyword(String keyword) {
        if (checkKeyword(keyword)) {
            advance();
            return true;
        }
        return false;
    }

    protected void expectKeyword(String keyword) {
        if (!matchKeyword(keyword)) {
            recordError("Expected keyword " + keyword + " but got " + tokenText(current()));
        }
    }

    @Override
    public Set<String> supportedLanguages() {
        return Set.of();
    }

    // token helpers

    protected boolean isEof() {
        CodeSnippetToken t = current();
        if (t == null) return true;
        String type = getTokenTypeName(t);
        if (type != null && (type.equalsIgnoreCase("TOKEN_EOF") || type.equalsIgnoreCase("EOF"))) {
            return true;
        }
        return pos >= tokens.size() - 1 && (t.getTokenData() == null || t.getTokenData().isEmpty())
                && tokens.size() > 0;
    }

    protected CodeSnippetToken current() {
        if (tokens == null || tokens.isEmpty()) return null;
        if (pos >= tokens.size()) return tokens.get(tokens.size() - 1);
        return tokens.get(pos);
    }

    protected CodeSnippetToken peek(int offset) {
        if (tokens == null || tokens.isEmpty()) return null;
        int idx = pos + offset;
        if (idx < 0 || idx >= tokens.size()) return null;
        return tokens.get(idx);
    }

    protected boolean check(String expected) {
        CodeSnippetToken cur = current();
        if (cur == null) return "EOF".equalsIgnoreCase(expected) || "TOKEN_EOF".equalsIgnoreCase(expected);
        String currentType = getTokenTypeName(cur);
        String currentData = cur.getTokenData();
        if (expected.equalsIgnoreCase(currentType) || expected.equalsIgnoreCase(currentData)) {
            return true;
        }
        // support keyword stored as TokenType.KEYWORD but expected concrete keyword
        if (currentType != null && currentType.equalsIgnoreCase("KEYWORD") &&
                expected.equalsIgnoreCase(currentData)) {
            return true;
        }
        return false;
    }

    protected boolean match(String t) {
        if (check(t)) {
            advance();
            return true;
        }
        return false;
    }

    protected void expect(String t) {
        if (!check(t)) {
            recordError("Expected " + t + " but got " + tokenText(current()));
        }
        advance();
    }

    protected CodeSnippetToken advance() {
        CodeSnippetToken t = current();
        if (tokens != null && !tokens.isEmpty() && pos < tokens.size() - 1) {
            pos++;
        }
        return t;
    }

    protected String getTokenTypeName(CodeSnippetToken token) {
        if (token == null) return "EOF";
        return token.getTokenType() != null ? token.getTokenType() : "UNKNOWN";
    }

    protected String tokenText(CodeSnippetToken t) {
        if (t == null) return "<null>";
        String data = t.getTokenData();
        if (data != null && !data.isEmpty()) return data;
        return getTokenTypeName(t);
    }

    protected String lowerData(CodeSnippetToken t) {
        if (t == null || t.getTokenData() == null) return "";
        return t.getTokenData().toLowerCase();
    }

    protected void recordError(String message) {
        parseErrors.add(message);
    }

    protected AstNode createNode(String type, String value) {
        AstNode n = new AstNode();
        n.setNodeType(type);
        n.setNodeValue(value == null ? "" : value);
        n.setChildren(new ArrayList<>());
        return n;
    }

    protected AstNode cloneNode(AstNode o) {
        if (o == null) return null;
        AstNode c = createNode(o.getNodeType(), o.getNodeValue());
        if (o.getChildren() != null) {
            for (AstNode ch : o.getChildren()) {
                c.getChildren().add(cloneNode(ch));
            }
        }
        return c;
    }

    protected void normalizeAst(AstNode node) {
        if (node == null || node.getChildren() == null) return;
        for (AstNode c : new ArrayList<>(node.getChildren())) {
            normalizeAst(c);
        }
        node.getChildren().removeIf(c -> c == null);
    }
}
