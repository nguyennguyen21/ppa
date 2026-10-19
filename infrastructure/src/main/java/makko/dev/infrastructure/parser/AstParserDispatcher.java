package makko.dev.infrastructure.parser;

import makko.dev.domain.entity.AstNode;
import makko.dev.domain.entity.CodeSnippetToken;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.*;

@Component
public class AstParserDispatcher {
    private static final Logger log = LoggerFactory.getLogger(AstParserDispatcher.class);
    private final Map<String, LanguageParser> parserMap = new HashMap<>();
    private final LanguageParser fallbackParser;

    public AstParserDispatcher(List<LanguageParser> parsers) {
        for (LanguageParser p : parsers) {
            for (String lang : p.supportedLanguages()) {
                parserMap.put(lang.toLowerCase(), p);
            }
        }
        fallbackParser = parsers.stream()
                .filter(p -> p.supportedLanguages().contains("c"))
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("No C parser available as fallback"));
        log.info("AstParserDispatcher initialized with {} languages", parserMap.keySet());
    }

    public AstNode parse(String code, String language, List<CodeSnippetToken> tokens) {
        String lang = language != null ? language.toLowerCase() : "unknown";
        LanguageParser parser = parserMap.getOrDefault(lang, fallbackParser);

        if (parser == fallbackParser && !lang.equals("c")) {
            log.warn("No specific parser for '{}', falling back to C parser", language);
        }

        try {
            return parser.parse(tokens);
        } catch (Exception e) {
            log.error("Failed to parse {} code: {}", language, e.getMessage(), e);
            return null;
        }
    }
}