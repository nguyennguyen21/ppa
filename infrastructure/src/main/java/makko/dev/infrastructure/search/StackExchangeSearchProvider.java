package makko.dev.infrastructure.search;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import makko.dev.application.service.internetcodesearch.model.ExternalSearchResult;
import makko.dev.application.service.internetcodesearch.port.SearchProvider;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

/**
 * StackExchange search (StackOverflow). Tra ve link bai viet co code.
 * Fetcher se co gang lay code block tu API answers/questions neu co.
 */
@Component
public class StackExchangeSearchProvider implements SearchProvider {

    private static final Logger log = LoggerFactory.getLogger(StackExchangeSearchProvider.class);
    private static final String API = "https://api.stackexchange.com/2.3/search/advanced";

    private final ObjectMapper mapper = new ObjectMapper();
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();

    @Value("${ppa.internet-search.stackexchange.enabled:true}")
    private boolean enabled = true;
    @Value("${ppa.internet-search.stackexchange.site:stackoverflow}")
    private String site;
    @Value("${ppa.internet-search.stackexchange.key:}")
    private String key;
    @Value("${ppa.internet-search.timeout-seconds:15}")
    private int timeoutSeconds = 15;

    @Override
    public String getProviderName() { return "STACKEXCHANGE"; }

    @Override
    public boolean isEnabled() { return enabled; }

    @Override
    public List<ExternalSearchResult> search(String query, String language, int limit) {
        List<ExternalSearchResult> out = new ArrayList<>();
        if (!isEnabled() || query == null || query.isBlank()) return out;
        try {
            String q = stripQualifiers(query);
            StringBuilder url = new StringBuilder(API)
                    .append("?order=desc&sort=relevance&site=").append(enc(site))
                    .append("&pagesize=").append(Math.max(1, Math.min(limit, 10)))
                    .append("&q=").append(enc(q));
            if (key != null && !key.isBlank()) url.append("&key=").append(enc(key.trim()));
            // tag theo language neu co
            String tag = tagFor(language);
            if (!tag.isBlank()) url.append("&tagged=").append(enc(tag));

            HttpRequest req = HttpRequest.newBuilder()
                    .uri(URI.create(url.toString()))
                    .timeout(Duration.ofSeconds(timeoutSeconds))
                    .header("User-Agent", "PPA-Internet-Code-Search")
                    .header("Accept", "application/json")
                    .GET().build();
            HttpResponse<String> resp = http.send(req, HttpResponse.BodyHandlers.ofString());
            if (resp.statusCode() < 200 || resp.statusCode() >= 300) {
                log.warn("StackExchange search HTTP {}: {}", resp.statusCode(), truncate(resp.body(), 200));
                return out;
            }
            JsonNode root = mapper.readTree(resp.body());
            if (root.path("error_id").isInt() && root.path("error_id").asInt() != 0) {
                log.warn("StackExchange API error: {}", root.path("error_message").asText());
                return out;
            }
            JsonNode items = root.path("items");
            if (!items.isArray()) return out;
            for (JsonNode item : items) {
                String qid = item.path("question_id").asText("");
                String title = item.path("title").asText("");
                String link = item.path("link").asText("");
                if (link.isBlank()) continue;
                out.add(new ExternalSearchResult(getProviderName(), qid, "stackoverflow", title, link, language, title));
            }
        } catch (Exception e) {
            log.warn("StackExchange search error: {}", e.getMessage());
        }
        return out;
    }

    private static String tagFor(String lang) {
        if (lang == null) return "";
        String l = lang.toLowerCase();
        if (l.contains("cpp") || l.contains("c++")) return "c++";
        if (l.equals("c")) return "c";
        if (l.contains("java")) return "java";
        if (l.contains("python")) return "python";
        return "";
    }

    private static String stripQualifiers(String q) {
        return q.replaceAll("(?i)\\blanguage:[^\\s]+", " ").replaceAll("\\s+", " ").trim();
    }
    private static String enc(String s) { return URLEncoder.encode(s, StandardCharsets.UTF_8); }
    private static String truncate(String s, int max) { return s == null ? null : (s.length() <= max ? s : s.substring(0, max)); }
}
