package makko.dev.application.service.ast;

import makko.dev.domain.entity.AstNode;

import java.util.List;

/**
 * Controlled C/C++ parser service used by the AST processing pipeline.
 * Implementations may combine the lexer and parser dispatcher without exposing
 * infrastructure classes to the application layer.
 */
public interface AstParserService {
    /**
     * Parse source code into the PPA AST model.
     *
     * @return root AST node, or {@code null} when parsing could not produce a tree.
     */
    AstNode parse(String code, String language);

    /**
     * Errors recorded during the most recent {@link #parse(String, String)} call.
     */
    List<String> getLastParseErrors();
}
