package makko.dev.infrastructure.parser;

import makko.dev.application.dto.result.ParseResult;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ControlledAstParserServiceTest {

    private final AstParserDispatcher dispatcher = new AstParserDispatcher(
            List.of(new CParser(), new CppParser()));
    private final CLexerParse lexer = new CLexerParse();
    private final ControlledAstParserService service = new ControlledAstParserService(dispatcher, lexer);

    private static final String VALID_CODE = "int add(int a, int b) { return a + b; }";
    private static final String INVALID_CODE = "const char* s = \"abc;";

    @Test
    void returnsParseResultForCurrentParse() {
        ParseResult result = service.parse(VALID_CODE, "c");

        assertNotNull(result);
        assertNotNull(result.getAst());
        assertTrue(result.getErrors().isEmpty());
        assertTrue(result.isValid());
        assertEquals("Controlled-C-Cpp-Parser", result.getParserUsed());
        assertTrue(result.getParseTimeMs() >= 0);
    }

    @Test
    void doesNotReuseErrorsBetweenParses() {
        // Parse thất bại -> lỗi phải chỉ gắn với lần parse đó.
        ParseResult first = service.parse(INVALID_CODE, "c");
        assertTrue(first.getErrors().stream().anyMatch(e -> e != null && e.contains("Unterminated string literal")));

        // Lần parse sau không được kế thừa lỗi của lần trước.
        ParseResult second = service.parse(VALID_CODE, "c");
        assertTrue(second.getErrors().isEmpty());
        assertTrue(second.isValid());
    }

    @Test
    void concurrentParsesDoNotShareErrors() throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            Future<ParseResult> firstFuture = pool.submit(() -> service.parse(INVALID_CODE, "c"));
            Future<ParseResult> secondFuture = pool.submit(() -> service.parse(VALID_CODE, "c"));

            ParseResult first = firstFuture.get(20, TimeUnit.SECONDS);
            ParseResult second = secondFuture.get(20, TimeUnit.SECONDS);

            assertTrue(first.getErrors().stream().anyMatch(e -> e != null && e.contains("Unterminated string literal")));
            assertTrue(second.getErrors().isEmpty());
            assertTrue(second.isValid());
        } finally {
            pool.shutdownNow();
        }
    }
}
