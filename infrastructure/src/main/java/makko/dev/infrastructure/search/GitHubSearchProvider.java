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
 * GitHub Code Search provider.
 * Chi tra ve metadata + URL tai raw (contents API). Khong can DB moi.
 */
@Component
public class GitHubSearchProvider implements SearchProvider {

    private static final Logger log = LoggerFactory.getLogger(GitHubSearchProvider.class);
    private static final String API = "https://api.github.com/search/code";

    private final ObjectMapper mapper = new ObjectMapper();
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();

    @Value("${ppa.internet-search.github.enabled:true}")
    private boolean enabled = true;
    @Value("${ppa.internet-search.github.token:}")
    private String token;
    @Value("${ppa.internet-search.timeout-seconds:15}")
    private int timeoutSeconds = 15;

    @Override
    public String getProviderName() { return "GITHUB"; }

    @Override
    public boolean isEnabled() {
        return enabled && token != null && !token.isBlank();
    }

    @Override
    public List<ExternalSearchResult> search(String query, String language, int limit) {
        List<ExternalSearchResult> out = new ArrayList<>();
        if (!isEnabled() || query == null || query.isBlank()) return out;
        try {
            String q = query;
            // GitHub code search yeu cau qualifier; them language neu chua co
            if (!q.toLowerCase().contains("language:")) {
                String lang = mapLanguage(language);
                if (!lang.isBlank()) q = q + " language:" + lang;
            }
            String url = API + "?q=" + enc(q) + "&per_page=" + Math.max(1, Math.min(limit, 10));
            HttpRequest.Builder b = HttpRequest.newBuilder()
                    .uri(URI.create(url))
                    .timeout(Duration.ofSeconds(timeoutSeconds))
                    .header("Accept", "application/vnd.github+json")
                    .header("User-Agent", "PPA-Internet-Code-Search");
            if (token != null && !token.isBlank()) b.header("Authorization", "Bearer " + token.trim());
            HttpResponse<String> resp = http.send(b.GET().build(), HttpResponse.BodyHandlers.ofString());
            if (resp.statusCode() == 403 || resp.statusCode() == 429) {
                log.warn("GitHub search rate-limited or forbidden: {}", resp.statusCode());
                return out;
            }
            if (resp.statusCode() < 200 || resp.statusCode() >= 300) {
                log.warn("GitHub search HTTP {}: {}", resp.statusCode(), truncate(resp.body(), 200));
                return out;
            }
            JsonNode root = mapper.readTree(resp.body());
            JsonNode items = root.path("items");
            if (!items.isArray()) return out;
            for (JsonNode item : items) {
                String path = text(item, "path");
                String htmlUrl = text(item, "html_url");
                String apiUrl = text(item, "url");
                JsonNode repo = item.path("repository");
                String repoName = text(repo, "full_name");
                // contents API url (item.url) cho phep lay raw content
                String externalId = repoName + ":" + path;
                ExternalSearchResult r = new ExternalSearchResult(
                        getProviderName(), externalId, repoName, path, htmlUrl, language, null);
                // dung apiUrl lam sourceUrl noi bo cho fetcher (uu tien), van luu htmlUrl qua externalId/repo
                // ta encode apiUrl vao sourceUrl neu co, con khong dung htmlUrl
                r.setSourceUrl(apiUrl != null && !apiUrl.isBlank() ? apiUrl : htmlUrl);
                out.add(r);
            }
        } catch (Exception e) {
            log.warn("GitHub search error: {}", e.getMessage());
        }
        return out;
    }

    private static String mapLanguage(String lang) {
        if (lang == null) return "";
        String l = lang.toLowerCase();
        if (l.contains("cpp") || l.contains("c++")) return "C++";
        if (l.equals("c")) return "C";
        if (l.contains("java")) return "Java";
        if (l.contains("python")) return "Python";
        return "";
    }

    private static String enc(String s) { return URLEncoder.encode(s, StandardCharsets.UTF_8); }
    private static String text(JsonNode n, String field) {
        JsonNode v = n == null ? null : n.get(field);
        return (v == null || v.isNull()) ? "" : v.asText("");
    }
    private static String truncate(String s, int max) { return s == null ? null : (s.length() <= max ? s : s.substring(0, max)); }
}
