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
    private LanguageParser lastParser;
    private List<String> lastErrors = new ArrayList<>();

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

    public synchronized AstNode parse(String code, String language, List<CodeSnippetToken> tokens) {
        String lang = language != null ? language.toLowerCase() : "unknown";
        LanguageParser parser = parserMap.get(lang);
        lastErrors = new ArrayList<>();

        if (parser == null) {
            lastParser = null;
            lastErrors.add("Unsupported language: " + (language == null ? "null" : language));
            log.warn("Unsupported language '{}', no parser available", language);
            return null;
        }

        try {
            lastParser = parser;
            AstNode result = parser.parse(tokens);
            lastErrors.addAll(parser.getParseErrors());
            return result;
        } catch (Exception e) {
            lastErrors.add("Parser exception: " + e.getMessage());
            log.error("Failed to parse {} code: {}", language, e.getMessage(), e);
            return null;
        }
    }

    public List<String> getLastParseErrors() {
        List<String> result = new ArrayList<>(lastErrors);
        if (lastParser != null) {
            for (String e : lastParser.getParseErrors()) {
                if (!result.contains(e)) result.add(e);
            }
        }
        return result;
    }
}