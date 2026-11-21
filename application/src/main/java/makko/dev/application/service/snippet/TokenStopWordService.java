package makko.dev.application.service.snippet;

import makko.dev.domain.entity.CodeSnippetToken;
import org.springframework.stereotype.Service;

import java.util.Set;

/**
 * Xac dinh token co phai stop-word hay khong.
 *
 * <p>Tach tu SnippetMetricsService vi xac dinh stop-word la trach nhiem xu ly
 * token, khong phai tinh toan metrics. Logic va tap stop-word giu nguyen 100%.</p>
 */
@Service
public class TokenStopWordService {

    private static final Set<String> STOP_WORDS = Set.of(
            "int", "void", "char", "float", "double", "long", "short", "unsigned", "signed",
            "const", "static", "auto", "register", "extern", "volatile", "return", "if", "else",
            "{", "}", "(", ")", "[", "]", ";", ",", ":", "::"
    );

    private static final Set<String> STOP_WORD_TOKEN_TYPES = Set.of(
            "SEMICOLON", "LBRACE", "RBRACE", "LPAREN", "RPAREN"
    );

    public boolean isStopWord(CodeSnippetToken token) {
        if (token == null) {
            return false;
        }
        String data = token.getTokenData();
        String type = token.getTokenType();
        return (data != null && STOP_WORDS.contains(data))
                || (type != null && STOP_WORD_TOKEN_TYPES.contains(type));
    }
}
