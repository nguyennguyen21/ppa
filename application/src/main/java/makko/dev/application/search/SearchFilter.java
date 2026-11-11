package makko.dev.application.search;

import java.util.List;

public record SearchFilter(
        String keyword,
        Double maxPrice,
        List<String> categories
) {
    public SearchFilter {
        categories = categories == null ? List.of() : List.copyOf(categories);
    }
}