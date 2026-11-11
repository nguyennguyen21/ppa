package makko.dev.application.search;

import java.util.Optional;

public interface AiSearchClient {
    Optional<SearchFilter> parse(String naturalQuery);
}