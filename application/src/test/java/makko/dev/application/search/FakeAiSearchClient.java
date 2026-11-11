package makko.dev.application.search;

import java.util.Optional;

public class FakeAiSearchClient implements AiSearchClient {
    private Optional<SearchFilter> next = Optional.empty();

    public void setNext(Optional<SearchFilter> value) {
        this.next = value;
    }

    @Override
    public Optional<SearchFilter> parse(String naturalQuery) {
        return next;
    }
}