package makko.dev.infrastructure.parser;

import makko.dev.application.dto.result.ParseResult;
import makko.dev.application.service.ast.AstParserService;
import makko.dev.domain.entity.AstNode;
import makko.dev.domain.entity.CodeSnippetToken;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

@Service
public class ControlledAstParserService implements AstParserService {

    private final AstParserDispatcher dispatcher;
    private final CLexerParse lexer;

    public ControlledAstParserService(AstParserDispatcher dispatcher, CLexerParse lexer) {
        this.dispatcher = dispatcher;
        this.lexer = lexer;
    }

    @Override
    public ParseResult parse(String code, String language) {
        long startTime = System.currentTimeMillis();

        if (code == null || code.isBlank()) {
            // Không có nội dung -> trả về kết quả rỗng, caller quyết định fallback như trước.
            return new ParseResult(null, new ArrayList<>(), "Controlled-C-Cpp-Parser", 0);
        }

        List<CodeSnippetToken> tokens = lexer.tokenize(code);
        List<String> lexErrors = new ArrayList<>(lexer.getLastLexErrors());
        ParseResult parseResult = dispatcher.parse(code, language, tokens);

        // Gom lỗi lexer + parser của Đúng request hiện tại, không dùng biến dùng chung.
        List<String> errors = new ArrayList<>();
        if (parseResult.getErrors() != null) {
            errors.addAll(parseResult.getErrors());
        }
        errors.addAll(lexErrors);

        return new ParseResult(
                parseResult.getAst(),
                errors,
                parseResult.getParserUsed(),
                System.currentTimeMillis() - startTime
        );
    }
}
