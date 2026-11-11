package makko.dev.application.search;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Optional;

@Component
public class GeminiAiSearchClient implements AiSearchClient {

    private final HttpClient httpClient;
    private final String apiKey;
    private final Duration timeout;

    public GeminiAiSearchClient(
            @Value("${GEMINI_API_KEY:}") String apiKey,
            @Value("${SEARCH_AI_TIMEOUT_MS:5000}") long timeoutMs) {
        this.apiKey = apiKey;
        this.timeout = Duration.ofMillis(timeoutMs);
        this.httpClient = HttpClient.newBuilder().connectTimeout(timeout).build();
    }

    @Override
    public Optional<SearchFilter> parse(String naturalQuery) {
        if (apiKey == null || apiKey.isBlank()) {
            return Optional.empty();
        }
        if (naturalQuery == null || naturalQuery.isBlank() || naturalQuery.length() > 200) {
            return Optional.empty();
        }
        try {
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create("https://api.example.com/parse"))
                    .timeout(timeout)
                    .header("Authorization", "Bearer " + apiKey)
                    .POST(HttpRequest.BodyPublishers.ofString("{\"q\":\"" + naturalQuery + "\"}"))
                    .build();
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200) {
                return Optional.empty();
            }
            // Giu don gian: khong parse JSON that, tra ve empty de an toan.
            return Optional.empty();
        } catch (Exception ex) {
            return Optional.empty();
        }
    }
}