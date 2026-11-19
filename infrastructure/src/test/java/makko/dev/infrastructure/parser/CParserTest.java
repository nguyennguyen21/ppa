package makko.dev.infrastructure.parser;

import makko.dev.domain.entity.AstNode;
import makko.dev.domain.entity.CodeSnippetToken;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CParserTest {

    private final CParser parser = new CParser();
    private final CppParser cppParser = new CppParser();

    @BeforeEach
    void setUp() {
    }

    private AstNode parse(String code) {
        List<CodeSnippetToken> tokens = new CLexerParse().tokenize(code);
        return parser.parse(tokens);
    }

    private AstNode parseCpp(String code) {
        List<CodeSnippetToken> tokens = new CLexerParse().tokenize(code);
        return cppParser.parse(tokens);
    }

    @Test
    void parsesFunctionWithIfAndReturn() {
        AstNode root = parse("int add(int a, int b) { if (a > b) { return a; } return b; }");
        assertNotNull(root);
        assertEquals("TranslationUnit", root.getNodeType());
        assertEquals(1, root.getChildren().size());
        assertEquals("FunctionDefinition", root.getChildren().get(0).getNodeType());
    }

    @Test
    void parsesExpressionWithPrecedence() {
        AstNode root = parse("int x = 1 + 2 * 3;");
        assertNotNull(root);
        assertEquals(1, root.getChildren().size());
        AstNode varDecl = root.getChildren().get(0);
        assertEquals("VariableDeclaration", varDecl.getNodeType());
        AstNode assign = varDecl.getChildren().get(2);
        assertEquals("AssignmentExpression", assign.getNodeType());
        AstNode binary = assign.getChildren().get(1);
        assertEquals("BinaryExpression", binary.getNodeType());
        assertEquals("+", binary.getNodeValue());
    }

    @Test
    void recoversWhenExpectingTokenDoesNotMatch() {
        AstNode root = parse("int f(int a) { return (a + b; }");
        assertNotNull(root);
        List<String> errors = parser.getParseErrors();
        assertTrue(errors.stream().anyMatch(e -> e != null && e.contains("Expected RPAREN")));
    }

    @Test
    void recoversFunctionParameterListAtCommaOrRParenBoundary() {
        AstNode root = parse("int f(int a, int b { return 1; }");
        assertNotNull(root);
        List<String> errors = parser.getParseErrors();
        assertTrue(errors.stream().anyMatch(e -> e != null && e.contains("Expected RPAREN")));
    }

    @Test
    void recoversArrayDimensionAtClosingBracketBoundary() {
        AstNode root = parse("int a[10; }");
        assertNotNull(root);
        List<String> errors = parser.getParseErrors();
        assertTrue(errors.stream().anyMatch(e -> e != null && e.contains("Expected RSQBRACKET")));
    }

    @Test
    void compoundStatementParsesMultipleStatements() {
        AstNode root = parse("int f() { int x = 1; int y = 2; return x + y; }");
        assertNotNull(root);
        assertEquals(1, root.getChildren().size());
        assertEquals("FunctionDefinition", root.getChildren().get(0).getNodeType());
        assertTrue(parser.getParseErrors().isEmpty());
    }

    @Test
    void unclosedBlockIsRecoveredWithoutHanging() {
        AstNode root = parse("int f() { if (a > b) { return a; }");
        assertNotNull(root);
        assertTrue(parser.getParseErrors().stream().anyMatch(e -> e != null && !e.isEmpty()));
    }

    @Test
    void parsesNamespaceDefinition() {
        AstNode root = parseCpp("namespace MyNs { int x; }");
        assertNotNull(root);
        assertEquals(1, root.getChildren().size());
        assertEquals("NamespaceDefinition", root.getChildren().get(0).getNodeType());
        assertEquals("MyNs", root.getChildren().get(0).getNodeValue());
    }

    @Test
    void parsesNestedNamespaceAndClass() {
        AstNode root = parseCpp("namespace Outer { class Inner { int x; } }");
        assertNotNull(root);
        assertEquals(1, root.getChildren().size());
        AstNode ns = root.getChildren().get(0);
        assertEquals("NamespaceDefinition", ns.getNodeType());
        assertEquals("Outer", ns.getNodeValue());
        assertEquals(1, ns.getChildren().size());
        assertEquals("ClassDefinition", ns.getChildren().get(0).getNodeType());
        assertTrue(parser.getParseErrors().isEmpty());
    }

    @Test
    void parsesSwitchDoWhileAndNestedLoops() {
        String code = """
                int f(int x) {
                    switch (x) {
                        case 1:
                            while (x > 0) { break; }
                            break;
                        default:
                            do { break; } while (false);
                    }
                }
                """;
        AstNode root = parse(code);
        assertNotNull(root);
        assertTrue(parser.getParseErrors().isEmpty());
    }

    @Test
    void parsesShiftOperator() {
        AstNode root = parse("int main() { int x = 10; int y = x << 2; return y; }");
        assertNotNull(root);
        assertTrue(parser.getParseErrors().isEmpty());
    }

    @Test
    void parsesStructTypeAndPointer() {
        AstNode root = parse("struct Student { int id; char name[100]; }; struct Student *student;");
        assertNotNull(root);
        assertTrue(parser.getParseErrors().isEmpty());
    }

    @Test
    void parsesTypedefStruct() {
        AstNode root = parse("typedef struct { int id; int age; } Student; Student s;");
        assertNotNull(root);
        assertTrue(parser.getParseErrors().isEmpty());
    }

    @Test
    void parsesConstructorAndDestructor() {
        AstNode root = parse("class Student { public: Student() { } ~Student() { } void display() { } };");
        assertNotNull(root);
        assertTrue(parser.getParseErrors().isEmpty());
    }

    @Test
    void parsesNestedTemplate() {
        AstNode root = parseCpp("std::vector<std::vector<int>> numbers;");
        assertNotNull(root);
        assertTrue(cppParser.getParseErrors().isEmpty());
    }

    @Test
    void parsesFunctionPointer() {
        AstNode root = parse("int (*operation)(int, int); int add(int a, int b) { return a + b; }");
        assertNotNull(root);
        assertTrue(parser.getParseErrors().isEmpty());
    }

    @Test
    void parsesLambdaExpression() {
        AstNode root = parseCpp("int main() { auto f = [x, &y](int a) -> int { return a + x; }; }");
        assertNotNull(root);
        assertTrue(cppParser.getParseErrors().isEmpty());
    }

    @Test
    void parsesNestedStruct() {
        AstNode root = parse("struct Outer { struct Inner { int x; } inner; int y; };");
        assertNotNull(root);
        assertTrue(parser.getParseErrors().isEmpty());
    }

    @Test
    void parsesArrayDeclaration() {
        AstNode root = parse("int arr[10]; int matrix[3][4];");
        assertNotNull(root);
        assertTrue(parser.getParseErrors().isEmpty());
    }

    @Test
    void parsesLinkedListStruct() {
        AstNode root = parse("struct Node { int data; struct Node *next; };");
        assertNotNull(root);
        assertTrue(parser.getParseErrors().isEmpty());
    }

    @Test
    void parsesBinarySearchTree() {
        String code = """
                struct TreeNode {
                    int val;
                    struct TreeNode *left;
                    struct TreeNode *right;
                };
                struct TreeNode* insert(struct TreeNode* root, int val) {
                    if (root == NULL) {
                        struct TreeNode* node = (struct TreeNode*)malloc(sizeof(struct TreeNode));
                        node->val = val;
                        node->left = NULL;
                        node->right = NULL;
                        return node;
                    }
                    if (val < root->val) {
                        root->left = insert(root->left, val);
                    } else {
                        root->right = insert(root->right, val);
                    }
                    return root;
                }
                """;
        AstNode root = parse(code);
        assertNotNull(root);
        assertTrue(parser.getParseErrors().isEmpty());
    }

    @Test
    void parsesSortingFunction() {
        String code = """
                void bubbleSort(int arr[], int n) {
                    for (int i = 0; i < n - 1; i++) {
                        for (int j = 0; j < n - i - 1; j++) {
                            if (arr[j] > arr[j + 1]) {
                                int temp = arr[j];
                                arr[j] = arr[j + 1];
                                arr[j + 1] = temp;
                            }
                        }
                    }
                }
                """;
        AstNode root = parse(code);
        assertNotNull(root);
        assertTrue(parser.getParseErrors().isEmpty());
    }

    @Test
    void parsesBinarySearch() {
        String code = """
                int binarySearch(int arr[], int l, int r, int x) {
                    while (l <= r) {
                        int mid = l + (r - l) / 2;
                        if (arr[mid] == x) return mid;
                        if (arr[mid] < x) l = mid + 1;
                        else r = mid - 1;
                    }
                    return -1;
                }
                """;
        AstNode root = parse(code);
        assertNotNull(root);
        assertTrue(parser.getParseErrors().isEmpty());
    }

    @Test
    void parsesRecursiveFactorial() {
        String code = """
                int factorial(int n) {
                    if (n <= 1) return 1;
                    return n * factorial(n - 1);
                }
                """;
        AstNode root = parse(code);
        assertNotNull(root);
        assertTrue(parser.getParseErrors().isEmpty());
    }

    @Test
    void parsesDfsBfs() {
        String code = """
                void dfs(int node, int visited[], int adj[][100], int n) {
                    visited[node] = 1;
                    for (int i = 0; i < n; i++) {
                        if (adj[node][i] && !visited[i]) {
                            dfs(i, visited, adj, n);
                        }
                    }
                }
                """;
        AstNode root = parse(code);
        assertNotNull(root);
        assertTrue(parser.getParseErrors().isEmpty());
    }

    @Test
    void parsesOperatorOverloading() {
        String code = """
                class Complex {
                public:
                    Complex operator+(const Complex& other) {
                        Complex result;
                        return result;
                    }
                    bool operator==(const Complex& other) {
                        return true;
                    }
                    friend ostream& operator<<(ostream& os, const Complex& c) {
                        return os;
                    }
                };
                """;
        AstNode root = parse(code);
        assertNotNull(root);
        assertTrue(parser.getParseErrors().isEmpty());
    }

    @Test
    void parsesTemplateSpecialization() {
        String code = """
                template<typename T>
                struct Foo {
                    T value;
                };

                template<>
                struct Foo<int> {
                    int value;
                };

                template<typename T>
                struct Foo<T*> {
                    T* value;
                };
                """;
        AstNode root = parseCpp(code);
        assertNotNull(root);
        assertTrue(cppParser.getParseErrors().isEmpty());
    }

    @Test
    void parsesNestedUnionAndEnum() {
        String code = """
                struct Outer {
                    union {
                        int i;
                        float f;
                    } data;
                    enum Color { RED, GREEN, BLUE };
                };
                """;
        AstNode root = parse(code);
        assertNotNull(root);
        assertTrue(parser.getParseErrors().isEmpty());
    }

    @Test
    void parsesMacroAndPreprocessorDirectives() {
        String code = """
                #define MAX 100
                #include <stdio.h>
                #ifdef DEBUG
                #pragma once
                #endif
                int main() { return 0; }
                """;
        AstNode root = parse(code);
        assertNotNull(root);
        assertTrue(parser.getParseErrors().isEmpty());
    }

    @Test
    void parsesLambdaCaptureByValueAndReference() {
        AstNode root = parseCpp("int main() { int x = 1, y = 2; auto f = [=, &y](int a) { return a + x + y; }; }");
        assertNotNull(root);
        assertTrue(cppParser.getParseErrors().isEmpty());
    }

    @Test
    void parsesLambdaWithCaptureInitializer() {
        AstNode root = parseCpp("int main() { auto f = [x = 1, &y = z](int a) { return a + x; }; }");
        assertNotNull(root);
        assertTrue(cppParser.getParseErrors().isEmpty());
    }

    @Test
    void parsesGenericLambda() {
        AstNode root = parseCpp("int main() { auto f = [](auto x, auto y) { return x + y; }; }");
        assertNotNull(root);
        assertTrue(cppParser.getParseErrors().isEmpty());
    }
}
