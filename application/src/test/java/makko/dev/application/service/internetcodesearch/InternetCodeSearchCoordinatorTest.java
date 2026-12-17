package makko.dev.application.service.internetcodesearch;

import makko.dev.application.service.internetcodesearch.model.ExternalCodeDocument;
import makko.dev.application.service.internetcodesearch.model.ExternalSearchResult;
import makko.dev.application.service.internetcodesearch.port.ExternalCodeFetcher;
import makko.dev.application.service.internetcodesearch.port.SearchProvider;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class InternetCodeSearchCoordinatorTest {

    private final ExternalCodeNormalizer normalizer = new ExternalCodeNormalizer();
    private final ExternalSourceDeduplicator deduplicator = new ExternalSourceDeduplicator();
    private final CodeQueryGenerator queryGenerator = new CodeQueryGenerator();

    @Test
    void querySearchReturnsOnlyTopKBestMatches() {
        var coordinator = coordinator(
                List.of(result("a"), result("b"), result("c")),
                java.util.Map.of(
                        "a", "int binarySearch(int arr[], int n, int x) { int low = 0, high = n - 1; return mid; }",
                        "b", "void bubbleSort(int a[], int n) { for (int i = 0; i < n; i++) for (int j = 0; j < n; j++) swap(a[i], a[j]); }",
                        "c", "binary search tree insert node left right parent root key value"));

        var outcome = coordinator.searchByQuery("binary search mid low high", "cpp", 2);

        assertEquals(2, outcome.matches().size());
        assertTrue(outcome.matches().get(0).getSimilarityScore()
                .compareTo(outcome.matches().get(1).getSimilarityScore()) >= 0);
        assertEquals("a", outcome.matches().get(0).getDocument().getExternalId());
    }

    @Test
    void snippetSearchRespectsRequestedTopK() {
        var coordinator = coordinator(
                List.of(result("a"), result("b"), result("c")),
                java.util.Map.of(
                        "a", "int binarySearch(int arr[], int n, int x) { int low = 0, high = n - 1; while (low <= high) { int mid = low + (high - low) / 2; if (arr[mid] == x) return mid; } return -1; }",
                        "b", "int linearSearch(int arr[], int n, int x) { for (int i = 0; i < n; i++) if (arr[i] == x) return i; return -1; }",
                        "c", "void printArray(int arr[], int n) { for (int i = 0; i < n; i++) printf(\"%d \", arr[i]); }"));

        String studentCode = "int binarySearch(int arr[], int n, int x) {\n"
                + "  int low = 0, high = n - 1;\n"
                + "  while (low <= high) {\n"
                + "    int mid = low + (high - low) / 2;\n"
                + "    if (arr[mid] == x) return mid;\n"
                + "  }\n"
                + "  return -1;\n"
                + "}";

        var outcome = coordinator.searchAndMatch(studentCode, "cpp", "binary search", 1);

        assertEquals(1, outcome.matches().size());
        assertEquals("a", outcome.matches().get(0).getDocument().getExternalId());
        assertFalse(outcome.queries().isEmpty());
        assertTrue(outcome.queries().get(0).startsWith("\""));
        assertFalse(outcome.queries().get(0).contains(";"));
    }

    private InternetCodeSearchCoordinator coordinator(List<ExternalSearchResult> results,
                                                      java.util.Map<String, String> codeById) {
        SearchProvider provider = new SearchProvider() {
            @Override public String getProviderName() { return "FAKE"; }
            @Override public boolean isEnabled() { return true; }
            @Override public List<ExternalSearchResult> search(String query, String language, int limit) {
                return results;
            }
        };

        ExternalCodeFetcher fetcher = result -> {
            String code = codeById.get(result.getExternalId());
            if (code == null) return Optional.empty();
            ExternalCodeDocument doc = new ExternalCodeDocument();
            doc.setProvider(result.getProvider());
            doc.setExternalId(result.getExternalId());
            doc.setRepositoryName(result.getRepositoryName());
            doc.setFilePath(result.getFilePath());
            doc.setSourceUrl(result.getSourceUrl());
            doc.setLanguage(result.getLanguage());
            doc.setRawContent(code);
            return Optional.of(doc);
        };

        return new InternetCodeSearchCoordinator(List.of(provider), fetcher, queryGenerator,
                deduplicator, normalizer);
    }

    private static ExternalSearchResult result(String id) {
        return new ExternalSearchResult("FAKE", id, "repo/" + id, id + ".cpp",
                "https://github.com/repo/" + id + "/blob/main/" + id + ".cpp", "cpp", null);
    }
}
