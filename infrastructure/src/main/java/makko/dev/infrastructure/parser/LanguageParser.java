package makko.dev.infrastructure.parser;

import makko.dev.domain.entity.AstNode;
import makko.dev.domain.entity.CodeSnippetToken;

import java.util.List;
import java.util.Set;

/**
 * Strategy interface for language-specific parsers.
 */
public interface LanguageParser {
    Set<String> supportedLanguages();
    AstNode parse(List<CodeSnippetToken> tokens);

    default List<String> getParseErrors() {
        return List.of();
    }
}