package makko.dev.infrastructure.parser;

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
    private List<String> lastErrors = List.of();

    public ControlledAstParserService(AstParserDispatcher dispatcher, CLexerParse lexer) {
        this.dispatcher = dispatcher;
        this.lexer = lexer;
    }

    @Override
    public AstNode parse(String code, String language) {
        if (code == null || code.isBlank()) {
            return null;
        }
        List<CodeSnippetToken> tokens = lexer.tokenize(code);
        lastErrors = new ArrayList<>(lexer.getLastLexErrors());
        AstNode root = dispatcher.parse(code, language, tokens);
        lastErrors.addAll(dispatcher.getLastParseErrors());
        return root;
    }

    @Override
    public List<String> getLastParseErrors() {
        return lastErrors;
    }
}
