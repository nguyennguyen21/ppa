package makko.dev.application.service.ml.feature;
import makko.dev.application.service.ml.feature.CodeTransformer;

import org.junit.jupiter.api.Test;

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

class CodeTransformerTest {

    @Test
    void renameVariables() {
        String code = "int foo = bar + baz;";
        String out = CodeTransformer.renameVariables(code);
        assertTrue(out.contains("v0") || out.contains("v1"));
        assertFalse(out.contains("foo") && out.contains("bar"));
    }

    @Test
    void removeComments() {
        String code = "int x = 1; // comment\n/* block */\nint y = 2;";
        String out = CodeTransformer.removeComments(code);
        assertFalse(out.contains("comment"));
        assertFalse(out.contains("block"));
    }

    @Test
    void stability() {
        List<String> a = List.of("ai","human");
        List<String> b = List.of("ai","human");
        assertEquals(1.0, CodeTransformer.stability(a, b), 1e-9);
    }
}
