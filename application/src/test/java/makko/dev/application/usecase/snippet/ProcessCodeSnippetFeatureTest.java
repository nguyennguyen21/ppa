package makko.dev.application.usecase.snippet;

import makko.dev.domain.entity.CodeFeatureMetrics;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ProcessCodeSnippetFeatureTest {

    private final SnippetProcessingOrchestrator useCase = new SnippetProcessingOrchestrator();

    @Test
    void calculatesBasicCountsForCpp() {
        String code = """
                #include <iostream>
                using namespace std;

                int add(int a, int b) {
                    if (a > b) {
                        return a;
                    } else {
                        return b;
                    }
                }

                int main() {
                    for (int i = 0; i < 3; i++) {
                        cout << add(i, i + 1) << endl;
                    }
                    return 0;
                }
                """;

        CodeFeatureMetrics m = useCase.calculateMetrics(code, "cpp");

        assertEquals(2, m.getFunctionCountFeat());
        assertEquals(1, m.getLoopCountFeat());
        // We only assert non-negative and basic sanity:
        assertTrue(m.getStatementCount() > 0);
        assertTrue(m.getCyclomaticComplexityFeat() >= 2);
        assertTrue(m.getFunctionLengthMax() > 0);
    }

    @Test
    void statementCountDoesNotDoubleCountReturn() {
        String code = """
                int f() {
                    int x = 1;
                    return x;
                }
                """;
        CodeFeatureMetrics m = useCase.calculateMetrics(code, "cpp");
        // 2 statements (int x = 1; return x;)
        assertEquals(2, m.getStatementCount());
    }

    @Test
    void cyclomaticComplexityCountsBranches() {
        String code = """
                int f(int x) {
                    if (x > 0 && x < 10) {
                        return 1;
                    } else if (x == 0) {
                        return 2;
                    }
                    return 0;
                }
                """;
        CodeFeatureMetrics m = useCase.calculateMetrics(code, "cpp");
        // 1 base + 2 if + 1 && = 4
        assertEquals(4, m.getCyclomaticComplexityFeat());
    }

    @Test
    void functionLengthsAreMeasured() {
        String code = """
                int f() {
                    return 1;
                }
                """;
        CodeFeatureMetrics m = useCase.calculateMetrics(code, "cpp");
        assertEquals(1, m.getFunctionCountFeat());
        assertTrue(m.getFunctionLengthAvg().doubleValue() > 0);
        assertTrue(m.getFunctionLengthMax() > 0);
    }

    @Test
    void handlesCommentContainingBracesAndKeywords() {
        String code = """
                // if (false) { for (;;) }
                int f() {
                    return 1; // }
                }
                """;
        CodeFeatureMetrics m = useCase.calculateMetrics(code, "cpp");
        assertEquals(1, m.getFunctionCountFeat());
        assertTrue(m.getCyclomaticComplexityFeat() >= 1);
    }

    @Test
    void handlesStringLiteralsWithKeywords() {
        String code = """
                int f() {
                    const char* s = "if (x) { for }";
                    return 0;
                }
                """;
        CodeFeatureMetrics m = useCase.calculateMetrics(code, "cpp");
        assertEquals(1, m.getFunctionCountFeat());
        // 'if/for' inside string must not inflate cyclomatic complexity.
        assertEquals(1, m.getCyclomaticComplexityFeat());
    }

    @Test
    void emptyCodeReturnsZeroMetrics() {
        CodeFeatureMetrics m = useCase.calculateMetrics("", "cpp");
        assertEquals(0, m.getLineCount());
        assertEquals(0, m.getFunctionCountFeat());
        assertEquals(0, m.getStatementCount());
    }

    @Test
    void commentOnlyCodeDoesNotCrash() {
        String code = """
                // only comment
                /* another comment */
                """;
        CodeFeatureMetrics m = useCase.calculateMetrics(code, "cpp");
        assertTrue(m.getCommentCountFeat() >= 1);
    }
}