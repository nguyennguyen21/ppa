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
 * GitLab global search (projects scope) - dung de tim project/code co lien quan.
 * Khi khong co token/public instance khong cho phep, provider tu dong bo qua.
 */
@Component
public class GitLabSearchProvider implements SearchProvider {

    private static final Logger log = LoggerFactory.getLogger(GitLabSearchProvider.class);

    private final ObjectMapper mapper = new ObjectMapper();
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();

    // Mac dinh tat: GitLab public chi cho tim project (tra HTML trang project,
    // khong tra code) nen ket qua la rac. Bat khi co instance bat code search.
    @Value("${ppa.internet-search.gitlab.enabled:false}")
    private boolean enabled = false;
    @Value("${ppa.internet-search.gitlab.base-url:https://gitlab.com}")
    private String baseUrl;
    @Value("${ppa.internet-search.gitlab.token:}")
    private String token;
    @Value("${ppa.internet-search.timeout-seconds:15}")
    private int timeoutSeconds = 15;

    @Override
    public String getProviderName() { return "GITLAB"; }

    @Override
    public boolean isEnabled() {
        return enabled && baseUrl != null && !baseUrl.isBlank();
    }

    @Override
    public List<ExternalSearchResult> search(String query, String language, int limit) {
        List<ExternalSearchResult> out = new ArrayList<>();
        if (!isEnabled() || query == null || query.isBlank()) return out;
        try {
            // Dung project search de tranh han che cua global code search.
            String q = stripQualifiers(query);
            String url = trimEnd(baseUrl) + "/api/v4/projects?search=" + enc(q) + "&per_page=" + Math.max(1, Math.min(limit, 10)) + "&simple=true";
            HttpRequest.Builder b = HttpRequest.newBuilder()
                    .uri(URI.create(url))
                    .timeout(Duration.ofSeconds(timeoutSeconds))
                    .header("User-Agent", "PPA-Internet-Code-Search");
            if (token != null && !token.isBlank()) b.header("PRIVATE-TOKEN", token.trim());
            HttpResponse<String> resp = http.send(b.GET().build(), HttpResponse.BodyHandlers.ofString());
            if (resp.statusCode() == 403 || resp.statusCode() == 429) {
                log.warn("GitLab search rate-limited/forbidden: {}", resp.statusCode());
                return out;
            }
            if (resp.statusCode() < 200 || resp.statusCode() >= 300) {
                log.warn("GitLab search HTTP {}: {}", resp.statusCode(), truncate(resp.body(), 200));
                return out;
            }
            JsonNode arr = mapper.readTree(resp.body());
            if (!arr.isArray()) return out;
            for (JsonNode item : arr) {
                String id = item.path("id").asText("");
                String name = item.path("path_with_namespace").asText("");
                String webUrl = item.path("web_url").asText("");
                if (webUrl.isBlank()) continue;
                // tra ve project URL; fetcher se bo qua neu khong phai raw file (an toan)
                out.add(new ExternalSearchResult(getProviderName(), id, name, "", webUrl, language, item.path("description").asText("")));
            }
        } catch (Exception e) {
            log.warn("GitLab search error: {}", e.getMessage());
        }
        return out;
    }

    private static String stripQualifiers(String q) {
        return q.replaceAll("(?i)\\blanguage:[^\\s]+", " ").replaceAll("\\s+", " ").trim();
    }
    private static String enc(String s) { return URLEncoder.encode(s, StandardCharsets.UTF_8); }
    private static String trimEnd(String s) { return s.endsWith("/") ? s.substring(0, s.length() - 1) : s; }
    private static String truncate(String s, int max) { return s == null ? null : (s.length() <= max ? s : s.substring(0, max)); }
}
