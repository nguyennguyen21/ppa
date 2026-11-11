package makko.dev.application.search;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;

@Service
public class ProductSearchService {

    private final AiSearchClient aiClient;
    private final boolean aiEnabled;

    public ProductSearchService(AiSearchClient aiClient,
                               @Value("${SEARCH_AI_ENABLED:false}") boolean aiEnabled) {
        this.aiClient = aiClient;
        this.aiEnabled = aiEnabled;
    }

    public List<String> search(String query) {
        if (aiEnabled) {
            Optional<SearchFilter> filter = aiClient.parse(query);
            if (filter.isPresent()) {
                return searchByFilter(filter.get());
            }
        }
        return searchByKeyword(query);
    }

    private List<String> searchByFilter(SearchFilter filter) {
        return List.of("ket qua theo bo loc: " + filter.keyword());
    }

    private List<String> searchByKeyword(String query) {
        return List.of("ket qua theo tu khoa: " + query);
    }
}