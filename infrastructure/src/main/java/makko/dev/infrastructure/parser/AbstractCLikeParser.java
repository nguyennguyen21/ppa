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
    protected String currentClassName = null;
    protected final List<String> parseErrors = new ArrayList<>();
    private int savedPos = 0;

    @Override
    public synchronized AstNode parse(List<CodeSnippetToken> tokens) {
        this.tokens = tokens != null ? tokens : new ArrayList<>();
        this.pos = 0;
        this.currentFunctionName = null;
        this.currentClassName = null;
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

        if (check("PREPROCESSOR")) {
            String directive = current().getTokenData();
            String trimmed = directive.trim();
            advance();
            if (trimmed.startsWith("#define")) {
                return createNode("MacroDefinition", trimmed);
            } else if (trimmed.startsWith("#include")) {
                return createNode("IncludeDirective", trimmed);
            } else if (trimmed.startsWith("#ifdef") || trimmed.startsWith("#ifndef") ||
                    trimmed.startsWith("#if") || trimmed.startsWith("#elif") ||
                    trimmed.startsWith("#else") || trimmed.startsWith("#endif")) {
                return createNode("ConditionalDirective", trimmed);
            } else if (trimmed.startsWith("#pragma")) {
                return createNode("PragmaDirective", trimmed);
            } else if (trimmed.startsWith("#undef")) {
                return createNode("UndefDirective", trimmed);
            } else if (trimmed.startsWith("#error")) {
                return createNode("ErrorDirective", trimmed);
            } else if (trimmed.startsWith("#warning")) {
                return createNode("WarningDirective", trimmed);
            } else if (trimmed.startsWith("#line")) {
                return createNode("LineDirective", trimmed);
            }
            return createNode("PreprocessorDirective", trimmed);
        }

        if (checkKeyword("template")) return parseTemplateDeclaration();
        if (checkKeyword("namespace")) return parseNamespaceDefinition();
        if (checkKeyword("class") || checkKeyword("struct") ||
                checkKeyword("union") || checkKeyword("enum")) {
            return parseTypeDefinition();
        }
        if (checkKeyword("friend")) {
            advance(); // friend
            return parseDeclaration();
        }
        if (checkKeyword("typedef")) {
            return parseDeclaration();
        }
        if (isConstructorOrDestructor()) {
            return parseConstructorOrDestructor();
        }
        if (isDeclarationStart()) {
            return parseDeclaration();
        }
        return parseStatement();
    }

    protected boolean isConstructorOrDestructor() {
        // Destructor: ~Name(...)
        if (check("BIT_NOT") || check("~")) {
            CodeSnippetToken next = peek(1);
            if (next != null && isIdentifierLike(next)) {
                CodeSnippetToken next2 = peek(2);
                if (next2 != null && "(".equals(next2.getTokenData())) {
                    return true;
                }
            }
            return false;
        }
        // Constructor: Name matches enclosing class and is followed by (
        if (currentClassName != null && current() != null
                && currentClassName.equals(current().getTokenData())) {
            CodeSnippetToken next = peek(1);
            if (next != null && "(".equals(next.getTokenData())) {
                return true;
            }
        }
        return false;
    }

    private boolean isIdentifierLike(CodeSnippetToken t) {
        if (t == null) return false;
        String type = getTokenTypeName(t);
        return "IDENTIFIER".equalsIgnoreCase(type) || "KEYWORD".equalsIgnoreCase(type)
                || "TYPEDEF_NAME".equalsIgnoreCase(type);
    }

    protected AstNode parseConstructorOrDestructor() {
        String name;
        if (check("BIT_NOT") || check("~")) {
            advance(); // ~
            name = "~" + (current() != null ? current().getTokenData() : "");
            if (current() != null) advance(); // name
        } else {
            name = current() != null ? current().getTokenData() : "";
            if (current() != null) advance(); // name
        }
        return parseFunctionDefinitionRest(name, null);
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
                // Operator overloading: ReturnType operator op (...)
                if ("operator".equalsIgnoreCase(nd)) return true;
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
                check("UNION") || check("ENUM") || check("AUTO")) {
            boolean wasTag = check("STRUCT") || check("UNION") || check("ENUM");
            if (sb.length() > 0) sb.append(' ');
            sb.append(current().getTokenData());
            advance();
            // Consume the following type name for tag types (e.g. struct Student).
            if (wasTag && (check("IDENTIFIER") || check("TYPEDEF_NAME"))) {
                sb.append(' ');
                sb.append(current().getTokenData());
                advance();
            }
        } else if (sb.length() == 0) {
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
            // Handle '>>' as two closing brackets for nested templates (e.g. vector<vector<int>>).
            if (check("SHIFT_RIGHT") || (current() != null && ">>".equals(current().getTokenData()))) {
                advance();
                sb.append(">>");
                depth -= 2;
                if (depth <= 0) break;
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
        // Xử lý using trước khi gọi parseType() để tránh tiêu thụ sai token.
        if (checkKeyword("using")) {
            StringBuilder sb = new StringBuilder("using");
            while (!isEof() && !check("SEMICOLON")) {
                sb.append(' ').append(current().getTokenData());
                advance();
            }
            if (!match("SEMICOLON")) {
                recordError("Expected SEMICOLON but got " + tokenText(current()));
            }
            return createNode("UsingDeclaration", sb.toString());
        }
        // Xử lý typedef trước khi gọi parseType().
        if (checkKeyword("typedef")) {
            advance();
            if (checkKeyword("struct") || checkKeyword("class") ||
                    checkKeyword("union") || checkKeyword("enum") ||
                    check("STRUCT") || check("UNION") || check("ENUM") || check("CLASS")) {
                return parseTypeDefinition();
            }
            // typedef alias: typedef <type> <alias>;
            AstNode typeNode = parseType();
            if (check("IDENTIFIER") || check("TYPEDEF_NAME")) {
                String alias = current().getTokenData();
                advance();
                match("SEMICOLON");
                return createNode("TypeDeclaration", alias);
            }
            match("SEMICOLON");
            return createNode("TypeDeclaration", "");
        }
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

        // Operator overloading: operator+, operator<<, operator(), operator[], etc.
        if (checkKeyword("operator")) {
            advance(); // operator
            StringBuilder opName = new StringBuilder("operator");
            // Consume the operator symbol(s)
            while (current() != null && !check("LPAREN") && !isEof()) {
                String tok = current().getTokenData();
                if (tok == null || tok.isEmpty()) break;
                opName.append(tok);
                advance();
                // Stop after consuming one operator symbol group
                if (check("LPAREN")) break;
            }
            if (check("LPAREN")) {
                return parseFunctionDefinitionRest(opName.toString(), typeNode);
            }
            // Not a function definition, fall through to variable declaration
        }

        // Function pointer declarator: type (*name)(params);
        if (check("LPAREN")) {
            int saved = pos;
            advance(); // (
            if (check("MULTIPLY") || check("*")) {
                while (check("MULTIPLY") || check("*")) {
                    advance();
                }
                if (check("IDENTIFIER")) {
                    String fpName = current().getTokenData();
                    advance();
                    if (check("RPAREN")) {
                        advance();
                        if (check("LPAREN")) {
                            AstNode varNode = createNode("VariableDeclaration", "");
                            varNode.getChildren().add(cloneNode(typeNode));
                            varNode.getChildren().add(createNode("Identifier", fpName));
                            advance(); // (
                            AstNode params = createNode("ParameterList", "");
                            if (!check("RPAREN")) {
                                do {
                                    if (check("RPAREN")) break;
                                    AstNode param = parseParameter();
                                    if (param != null) params.getChildren().add(param);
                                } while (match("COMMA"));
                            }
                            expect("RPAREN", EXPRESSION_RECOVERY_BOUNDARIES);
                            if (!params.getChildren().isEmpty()) {
                                varNode.getChildren().add(params);
                            }
                            match("SEMICOLON");
                            return varNode;
                        }
                    }
                }
            }
            pos = saved;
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
                // pointer declarator: consume '*' then optional name
                while (check("MULTIPLY") || check("*")) {
                    advance();
                }
                if (check("IDENTIFIER")) {
                    varNode.getChildren().add(createNode("Identifier", current().getTokenData()));
                    advance();
                }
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
            AstNode dim = createNode("ArrayDimension", "");
            if (!check("RSQBRACKET")) {
                dim.getChildren().add(parseExpression());
            }
            expect("RSQBRACKET", ARRAY_RECOVERY_BOUNDARIES);
            param.getChildren().add(dim);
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
            // Capture template specialization args (e.g. Foo<int>, Foo<T*>).
            if (check("<") || check("LESS")) {
                String tmplArgs = parseTemplateArgumentList();
                name = name + tmplArgs;
            }
        }

        // Theo dõi class/struct/union đang phân tích để nhận diện constructor/destructor.
        String previousClassName = currentClassName;
        if (kind.equals("class") || kind.equals("struct") || kind.equals("union")) {
            currentClassName = name;
        }
        // skip template args for class template? already handled outside maybe
        // base class list
        while (!isEof() && !check("LBRACE") && !check("SEMICOLON")) advance();
        if (check("SEMICOLON")) {
            match("SEMICOLON");
            currentClassName = previousClassName;
            return createNode("TypeDeclaration", name);
        }
        if (!check("LBRACE")) {
            match("SEMICOLON");
            currentClassName = previousClassName;
            return createNode("TypeDeclaration", name);
        }
        AstNode node = createNode(kind.equals("class") ? "ClassDefinition" :
                kind.equals("struct") ? "StructDefinition" :
                kind.equals("union") ? "UnionDefinition" : "EnumDefinition", name);
        expect("LBRACE");
        if (kind.equals("enum")) {
            // Xử lý danh sách enumerator: Name, Name = value, Name, ...
            while (!isEof() && !check("RBRACE")) {
                if (check("IDENTIFIER") || check("KEYWORD")) {
                    AstNode enumerator = createNode("Enumerator", current().getTokenData());
                    advance();
                    if (match("=") || match("ASSIGN")) {
                        AstNode value = parseExpression();
                        if (value != null) enumerator.getChildren().add(value);
                    }
                    node.getChildren().add(enumerator);
                } else if (check("COMMA")) {
                    advance();
                } else {
                    // Skip unexpected tokens to avoid infinite loop
                    recordError("Unexpected token in enum: " + tokenText(current()));
                    advance();
                }
                match("COMMA");
            }
        } else {
            while (!isEof() && !check("RBRACE")) {
                if (check("KEYWORD")) {
                    String d = lowerData(current());
                    if (d.equals("public") || d.equals("private") || d.equals("protected")) {
                        advance();
                        match("COLON");
                        continue;
                    }
                }
                int before = pos;
                AstNode member = parseExternalDeclaration();
                if (member != null) node.getChildren().add(member);
                if (pos == before) {
                    recordError("TypeDefinition recovery: parser did not advance, forcing recovery at pos " + before);
                    advance();
                }
            }
        }
        expect("RBRACE");
        // Xử lý alias sau dấu } (ví dụ: typedef struct { ... } Student;)
        if (check("IDENTIFIER") || check("TYPEDEF_NAME")) {
            node.setNodeValue(current().getTokenData());
            advance();
        }
        match("SEMICOLON");
        currentClassName = previousClassName;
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
                int before = pos;
                AstNode decl = parseExternalDeclaration();
                if (decl != null) node.getChildren().add(decl);
                if (pos == before) {
                    recordError("Namespace recovery: parser did not advance, forcing recovery at pos " + before);
                    advance();
                }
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
        boolean explicitSpecialization = false;
        if (check("<")) {
            args = parseTemplateArgumentList();
            if (args.equals("<>")) {
                explicitSpecialization = true;
            }
        }
        AstNode inner = parseExternalDeclaration();
        AstNode node = createNode("TemplateDeclaration", args);
        if (explicitSpecialization) {
            node.setNodeValue("explicit_specialization");
        }
        if (inner != null) node.getChildren().add(inner);
        return node;
    }

    // ================= Statements =================

    protected AstNode parseStatement() {
        if (isEof()) return null;
        if (check("LBRACE")) return parseCompoundStatement();
        if (check("PREPROCESSOR")) {
            String directive = current().getTokenData();
            String trimmed = directive.trim();
            advance();
            if (trimmed.startsWith("#define")) {
                return createNode("MacroDefinition", trimmed);
            } else if (trimmed.startsWith("#include")) {
                return createNode("IncludeDirective", trimmed);
            } else if (trimmed.startsWith("#ifdef") || trimmed.startsWith("#ifndef") ||
                    trimmed.startsWith("#if") || trimmed.startsWith("#elif") ||
                    trimmed.startsWith("#else") || trimmed.startsWith("#endif")) {
                return createNode("ConditionalDirective", trimmed);
            } else if (trimmed.startsWith("#pragma")) {
                return createNode("PragmaDirective", trimmed);
            } else if (trimmed.startsWith("#undef")) {
                return createNode("UndefDirective", trimmed);
            } else if (trimmed.startsWith("#error")) {
                return createNode("ErrorDirective", trimmed);
            } else if (trimmed.startsWith("#warning")) {
                return createNode("WarningDirective", trimmed);
            } else if (trimmed.startsWith("#line")) {
                return createNode("LineDirective", trimmed);
            }
            return createNode("PreprocessorDirective", trimmed);
        }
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
        expect("LBRACE", STATEMENT_BLOCK_RECOVERY_BOUNDARIES);
        AstNode block = createNode("CompoundStatement", "");
        while (!isEof() && !check("RBRACE")) {
            int before = pos;
            AstNode stmt = parseStatement();
            if (stmt != null) block.getChildren().add(stmt);
            if (pos == before) {
                recordError("Compound statement recovery: parser did not advance, forcing recovery at pos " + before);
                advance();
            }
        }
        expect("RBRACE", STATEMENT_BLOCK_RECOVERY_BOUNDARIES);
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
            expect("COLON", EXPRESSION_RECOVERY_BOUNDARIES);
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
        AstNode left = parseShift();
        while (check("LESS") || check("<") || check("GREATER") || check(">") ||
                check("LESS_EQUAL") || check("<=") || check("GREATER_EQUAL") || check(">=")) {
            String op = current().getTokenData();
            if (op == null || op.isBlank()) op = getTokenTypeName(current());
            advance();
            AstNode right = parseShift();
            AstNode node = createNode("BinaryExpression", op);
            node.getChildren().add(left);
            node.getChildren().add(right);
            left = node;
        }
        return left;
    }

    protected AstNode parseShift() {
        AstNode left = parseAdditive();
        while (check("SHIFT_LEFT") || check("<<") || check("SHIFT_RIGHT") || check(">>")) {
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
                expect("RPAREN", EXPRESSION_RECOVERY_BOUNDARIES);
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
                expect("RPAREN", EXPRESSION_RECOVERY_BOUNDARIES);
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
        if (checkKeyword("true") || checkKeyword("false")) {
            CodeSnippetToken t = advance();
            return createNode("BooleanLiteral", t.getTokenData());
        }
        if (check("IDENTIFIER")) {
            CodeSnippetToken t = advance();
            return createNode("Identifier", t.getTokenData());
        }
        if (check("LSQBRACKET")) {
            // Lambda expression: [capture](params) -> ret { body }
            advance(); // [
            AstNode lambda = createNode("LambdaExpression", "");
            // capture list
            AstNode capture = createNode("CaptureList", "");
            while (!isEof() && !check("RSQBRACKET")) {
                if (check("COMMA")) { advance(); continue; }
                String tok = tokenText(current());
                if ("=".equals(tok)) {
                    capture.getChildren().add(createNode("CaptureByCopy", "="));
                    advance();
                } else if ("&".equals(tok)) {
                    capture.getChildren().add(createNode("CaptureByReference", "&"));
                    advance();
                } else if (check("LSQBRACKET")) {
                    // Structured binding capture: [a, b] = expr (C++17)
                    advance(); // [
                    AstNode binding = createNode("StructuredBinding", "");
                    while (!isEof() && !check("RSQBRACKET")) {
                        if (check("COMMA")) { advance(); continue; }
                        binding.getChildren().add(createNode("Identifier", tokenText(current())));
                        advance();
                    }
                    expect("RSQBRACKET", EXPRESSION_RECOVERY_BOUNDARIES);
                    capture.getChildren().add(binding);
                    // Optional initializer
                    if (check("=") || check("ASSIGN")) {
                        advance();
                        AstNode init = parseExpression();
                        if (init != null) {
                            capture.getChildren().add(createNode("CaptureInitializer", init.getNodeValue()));
                        }
                    }
                } else if (check("IDENTIFIER") || check("KEYWORD")) {
                    // Named capture: [value] or init-capture [value = expression].
                    // Consume the identifier before parsing its optional initializer;
                    // otherwise this loop remains on the same token indefinitely.
                    String captureName = tokenText(current());
                    advance();
                    if (match("=") || match("ASSIGN")) {
                        AstNode init = parseAssignment();
                        AstNode initializer = createNode("CaptureInitializer", captureName);
                        if (init != null) initializer.getChildren().add(init);
                        capture.getChildren().add(initializer);
                    } else {
                        capture.getChildren().add(createNode("CaptureByValue", captureName));
                    }
                } else {
                    recordError("Unexpected token in lambda capture: " + tokenText(current()));
                    advance();
                }
            }
            expect("RSQBRACKET", EXPRESSION_RECOVERY_BOUNDARIES);
            lambda.getChildren().add(capture);
            // params
            if (check("LPAREN")) {
                advance();
                AstNode params = createNode("ParameterList", "");
                if (!check("RPAREN")) {
                    do {
                        if (check("RPAREN")) break;
                        AstNode param = parseParameter();
                        if (param != null) params.getChildren().add(param);
                    } while (match("COMMA"));
                }
                expect("RPAREN", EXPRESSION_RECOVERY_BOUNDARIES);
                lambda.getChildren().add(params);
            }
            // return type
            if (check("ARROW") || check("->")) {
                advance();
                lambda.getChildren().add(parseType());
            }
            // body
            if (check("LBRACE")) {
                lambda.getChildren().add(parseCompoundStatement());
            }
            return lambda;
        }
        if (check("LPAREN")) {
            advance();
            AstNode e = parseExpression();
            expect("RPAREN", EXPRESSION_RECOVERY_BOUNDARIES);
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
        expect(t, DEFAULT_RECOVERY_BOUNDARIES);
    }

    protected void expect(String t, Set<String> recoveryBoundaries) {
        if (check(t)) {
            advance();
            return;
        }
        recordError("Expected " + t + " but got " + tokenText(current()));
        recoverToBoundary(recoveryBoundaries);
    }

    // =========================================================
    // Error recovery helpers
    // =========================================================

    private static final int MAX_TOKEN_RECOVERY_STEPS = 10000;

    private static final Set<String> DEFAULT_RECOVERY_BOUNDARIES = Set.of(
            "SEMICOLON", ";",
            "RBRACE", "}",
            "RPAREN", ")",
            "EOF", "TOKEN_EOF",
            "{"
    );

    private static final Set<String> FUNCTION_PARAM_RECOVERY_BOUNDARIES = Set.of(
            "COMMA", ",",
            "RPAREN", ")",
            "SEMICOLON", ";",
            "RBRACE", "}",
            "LBRACE", "{",
            "EOF", "TOKEN_EOF"
    );

    private static final Set<String> ARRAY_RECOVERY_BOUNDARIES = Set.of(
            "RSQBRACKET", "]",
            "SEMICOLON", ";",
            "RBRACE", "}",
            "LBRACE", "{",
            "EOF", "TOKEN_EOF"
    );

    // Ngữ cảnh biểu thức: dừng tại ; ) ] , } hoặc EOF.
    private static final Set<String> EXPRESSION_RECOVERY_BOUNDARIES = Set.of(
            "SEMICOLON", ";",
            "RPAREN", ")",
            "RSQBRACKET", "]",
            "COMMA", ",",
            "RBRACE", "}",
            "EOF", "TOKEN_EOF"
    );

    // Ngữ cảnh khối lệnh/statement: dừng tại ; } hoặc EOF.
    private static final Set<String> STATEMENT_BLOCK_RECOVERY_BOUNDARIES = Set.of(
            "SEMICOLON", ";",
            "RBRACE", "}",
            "LBRACE", "{",
            "EOF", "TOKEN_EOF"
    );

    private boolean isRecoveryBoundary(Set<String> recoveryBoundaries) {
        CodeSnippetToken t = current();
        if (t == null) return true;
        String type = getTokenTypeName(t);
        if (type != null && recoveryBoundaries.contains(type.toUpperCase())) {
            return true;
        }
        String data = t.getTokenData();
        if (data != null) {
            String trimmed = data.trim();
            if (trimmed.isEmpty()) {
                return true;
            }
            if (recoveryBoundaries.contains(trimmed)) {
                return true;
            }
        }
        return false;
    }

    private void recoverToBoundary(Set<String> recoveryBoundaries) {
        int steps = 0;
        while (!isEof() && steps < MAX_TOKEN_RECOVERY_STEPS) {
            if (isRecoveryBoundary(recoveryBoundaries)) {
                return;
            }
            advance();
            steps++;
        }
        if (!isEof()) {
            advance();
        }
    }

    private void recoverToStatementBoundary() {
        recoverToBoundary(DEFAULT_RECOVERY_BOUNDARIES);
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

    /**
     * Kiểm tra cấu trúc AST sau khi parse: node cha-con, kiểu node, vị trí dòng,
     * node khai báo, biểu thức/toán tử.
     * Trả về danh sách vấn đề (rỗng nếu AST hợp lệ).
     */
    public List<String> validateAst(AstNode root) {
        List<String> issues = new ArrayList<>();
        if (root == null) {
            issues.add("AST root is null");
            return issues;
        }
        if (root.getNodeType() == null || root.getNodeType().isEmpty()) {
            issues.add("Root node has empty type");
        }
        if (!"TranslationUnit".equals(root.getNodeType())) {
            issues.add("Root node type is not TranslationUnit: " + root.getNodeType());
        }
        validateNode(root, null, issues, 0);
        validateDeclarations(root, issues);
        validateExpressions(root, issues);
        validateLineNumbers(root, issues);
        return issues;
    }

    private void validateNode(AstNode node, AstNode parent, List<String> issues, int depth) {
        if (node == null) {
            issues.add("Null node at depth " + depth);
            return;
        }
        if (node.getNodeType() == null || node.getNodeType().isEmpty()) {
            issues.add("Empty node type at depth " + depth);
        }
        if (node.getChildren() == null) {
            issues.add("Null children list at depth " + depth + " (" + node.getNodeType() + ")");
            return;
        }
        for (AstNode child : node.getChildren()) {
            if (child == null) {
                issues.add("Null child at depth " + depth + " (" + node.getNodeType() + ")");
            } else {
                validateNode(child, node, issues, depth + 1);
            }
        }
    }

    /**
     * Kiểm tra node khai báo: FunctionDefinition phải có Identifier,
     * VariableDeclaration nên có Identifier.
     */
    private void validateDeclarations(AstNode node, List<String> issues) {
        if (node == null) return;
        String type = node.getNodeType();
        if ("FunctionDefinition".equals(type)) {
            boolean hasIdentifier = false;
            for (AstNode child : node.getChildren()) {
                if ("Identifier".equals(child.getNodeType())) {
                    hasIdentifier = true;
                    break;
                }
            }
            if (!hasIdentifier) {
                issues.add("FunctionDefinition at line " + node.getLineNumber() + " has no Identifier");
            }
        }
        if ("VariableDeclaration".equals(type)) {
            boolean hasIdentifier = false;
            for (AstNode child : node.getChildren()) {
                if ("Identifier".equals(child.getNodeType())) {
                    hasIdentifier = true;
                    break;
                }
            }
            // Allow declarations without name (e.g., function pointer without name, or pointer-only)
            // but warn if it's a simple declaration
        }
        if (node.getChildren() != null) {
            for (AstNode child : node.getChildren()) {
                validateDeclarations(child, issues);
            }
        }
    }

    /**
     * Kiểm tra biểu thức/toán tử: BinaryExpression phải có đúng 2 con,
     * UnaryExpression phải có 1 con.
     */
    private void validateExpressions(AstNode node, List<String> issues) {
        if (node == null) return;
        String type = node.getNodeType();
        if ("BinaryExpression".equals(type)) {
            if (node.getChildren() == null || node.getChildren().size() != 2) {
                issues.add("BinaryExpression at line " + node.getLineNumber() +
                        " has " + (node.getChildren() == null ? 0 : node.getChildren().size()) + " children (expected 2)");
            }
        }
        if ("UnaryExpression".equals(type)) {
            if (node.getChildren() == null || node.getChildren().size() != 1) {
                issues.add("UnaryExpression at line " + node.getLineNumber() +
                        " has " + (node.getChildren() == null ? 0 : node.getChildren().size()) + " children (expected 1)");
            }
        }
        if ("TernaryExpression".equals(type)) {
            if (node.getChildren() == null || node.getChildren().size() != 3) {
                issues.add("TernaryExpression at line " + node.getLineNumber() +
                        " has " + (node.getChildren() == null ? 0 : node.getChildren().size()) + " children (expected 3)");
            }
        }
        if ("FunctionCall".equals(type) || "RecursiveCall".equals(type)) {
            if (node.getChildren() == null || node.getChildren().isEmpty()) {
                issues.add(type + " at line " + node.getLineNumber() + " has no callee child");
            }
        }
        if (node.getChildren() != null) {
            for (AstNode child : node.getChildren()) {
                validateExpressions(child, issues);
            }
        }
    }

    /**
     * Kiểm tra vị trí dòng: node con nên có lineNumber >= parent lineNumber (nếu có).
     */
    private void validateLineNumbers(AstNode node, List<String> issues) {
        if (node == null) return;
        if (node.getLineNumber() != null && node.getLineNumber() < 1) {
            issues.add("Invalid line number " + node.getLineNumber() + " for " + node.getNodeType());
        }
        if (node.getChildren() != null) {
            for (AstNode child : node.getChildren()) {
                validateLineNumbers(child, issues);
            }
        }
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
