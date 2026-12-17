package makko.dev.infrastructure.fetcher;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import makko.dev.application.service.internetcodesearch.model.ExternalCodeDocument;
import makko.dev.application.service.internetcodesearch.model.ExternalSearchResult;
import makko.dev.application.service.internetcodesearch.port.ExternalCodeFetcher;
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
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Tai noi dung ma nguon tu cac URL da duoc provider tra ve.
 * Chi cho phep domain tin cay (chong SSRF).
 */
@Component
public class HttpExternalCodeFetcher implements ExternalCodeFetcher {

    private static final Logger log = LoggerFactory.getLogger(HttpExternalCodeFetcher.class);
    private static final Set<String> ALLOWED_HOSTS = Set.of(
            "api.github.com", "raw.githubusercontent.com", "github.com",
            "gitlab.com", "api.stackexchange.com", "stackoverflow.com"
    );
    private static final Pattern CODE_BLOCK = Pattern.compile("(?s)<pre><code[^>]*>(.*?)</code></pre>");
    private static final Pattern QUESTION_ID = Pattern.compile("/questions/(\\d+)");

    private final ObjectMapper mapper = new ObjectMapper();
    private final HttpClient http = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .followRedirects(HttpClient.Redirect.NORMAL)
            .build();

    @Value("${ppa.internet-search.timeout-seconds:15}")
    private int timeoutSeconds = 15;
    @Value("${ppa.internet-search.max-bytes:200000}")
    private int maxBytes = 200000;
    @Value("${ppa.internet-search.github.token:}")
    private String githubToken;
    @Value("${ppa.internet-search.gitlab.token:}")
    private String gitlabToken;
    @Value("${ppa.internet-search.stackexchange.site:stackoverflow}")
    private String stackExchangeSite = "stackoverflow";
    @Value("${ppa.internet-search.stackexchange.key:}")
    private String stackExchangeKey;

    @Override
    public Optional<ExternalCodeDocument> fetch(ExternalSearchResult result) {
        if (result == null) return Optional.empty();
        String targetUrl = result.getFetchUrl() != null && !result.getFetchUrl().isBlank()
                ? result.getFetchUrl() : result.getSourceUrl();
        String displayUrl = result.getSourceUrl() != null && !result.getSourceUrl().isBlank()
                ? result.getSourceUrl() : targetUrl;
        if (targetUrl == null || targetUrl.isBlank()) {
            return Optional.empty();
        }
        try {
            URI uri = URI.create(targetUrl);
            if (!isAllowed(uri)) {
                log.warn("Blocked fetch to non-allowed host: {}", uri.getHost());
                return Optional.empty();
            }
            String host = uri.getHost() == null ? "" : uri.getHost().toLowerCase();
            String content;
            if (host.contains("api.github.com") && uri.getPath().contains("/contents/")) {
                content = fetchGithubContentApi(uri);
            } else if ("STACKEXCHANGE".equals(result.getProvider())) {
                // StackOverflow chan scrape HTML (403); dung API chinh thuc de lay body cau hoi/dap an.
                content = fetchStackExchange(result);
            } else {
                content = fetchPlainText(uri, result.getProvider());
            }

            if (content == null) return Optional.empty();
            if (content.getBytes(StandardCharsets.UTF_8).length > maxBytes) {
                content = new String(content.getBytes(StandardCharsets.UTF_8), 0, maxBytes, StandardCharsets.UTF_8);
            }
            if (isProbablyBinary(content)) {
                return Optional.empty();
            }
            if (content.isBlank()) return Optional.empty();

            ExternalCodeDocument doc = new ExternalCodeDocument();
            doc.setProvider(result.getProvider());
            doc.setExternalId(result.getExternalId());
            doc.setRepositoryName(result.getRepositoryName());
            doc.setFilePath(result.getFilePath());
            doc.setSourceUrl(displayUrl);
            doc.setLanguage(result.getLanguage());
            doc.setRawContent(content);
            doc.setFetchedAt(LocalDateTime.now());
            return Optional.of(doc);
        } catch (Exception e) {
            log.warn("Fetch failed for {}: {}", displayUrl, e.getMessage());
            return Optional.empty();
        }
    }

    private String fetchGithubContentApi(URI uri) throws Exception {
        HttpRequest.Builder b = HttpRequest.newBuilder(uri)
                .timeout(Duration.ofSeconds(timeoutSeconds))
                .header("Accept", "application/vnd.github+json")
                .header("User-Agent", "PPA-Internet-Code-Search");
        if (githubToken != null && !githubToken.isBlank()) b.header("Authorization", "Bearer " + githubToken.trim());
        HttpResponse<String> resp = http.send(b.GET().build(), HttpResponse.BodyHandlers.ofString());
        if (resp.statusCode() < 200 || resp.statusCode() >= 300) return null;
        JsonNode node = mapper.readTree(resp.body());
        String encoding = node.path("encoding").asText("");
        String encoded = node.path("content").asText("");
        if ("base64".equalsIgnoreCase(encoding) && !encoded.isBlank()) {
            String cleaned = encoded.replace("\n", "").replace("\r", "");
            return new String(Base64.getDecoder().decode(cleaned), StandardCharsets.UTF_8);
        }
        // fallback: download_url
        String downloadUrl = node.path("download_url").asText("");
        if (!downloadUrl.isBlank()) {
            return fetchPlainText(URI.create(downloadUrl), "GITHUB");
        }
        return null;
    }

    private String fetchStackExchange(ExternalSearchResult result) throws Exception {
        String questionId = result.getExternalId();
        if (questionId == null || !questionId.matches("\\d+")) {
            questionId = questionIdFromUrl(result.getSourceUrl());
        }
        if (questionId == null) {
            return null;
        }

        String best = extractLongestCodeBlock(fetchStackExchangeBody("/questions/" + questionId), "");
        best = extractLongestCodeBlock(fetchStackExchangeBody(
                "/questions/" + questionId + "/answers?sort=votes&order=desc&pagesize=5"), best);
        return best.isBlank() ? null : best;
    }

    /** Goi StackExchange API, tra ve body HTML (cau hoi hoac danh sach cau tra loi). */
    private String fetchStackExchangeBody(String path) throws Exception {
        StringBuilder url = new StringBuilder("https://api.stackexchange.com/2.3")
                .append(path)
                .append(path.contains("?") ? "&" : "?")
                .append("site=").append(URLEncoder.encode(stackExchangeSite, StandardCharsets.UTF_8))
                .append("&filter=withbody");
        if (stackExchangeKey != null && !stackExchangeKey.isBlank()) {
            url.append("&key=").append(URLEncoder.encode(stackExchangeKey.trim(), StandardCharsets.UTF_8));
        }
        HttpRequest req = HttpRequest.newBuilder(URI.create(url.toString()))
                .timeout(Duration.ofSeconds(timeoutSeconds))
                .header("User-Agent", "PPA-Internet-Code-Search")
                .header("Accept", "application/json")
                .GET().build();
        HttpResponse<String> resp = http.send(req, HttpResponse.BodyHandlers.ofString());
        if (resp.statusCode() < 200 || resp.statusCode() >= 300) {
            log.warn("StackExchange API HTTP {}: {}", resp.statusCode(), truncate(resp.body(), 200));
            return "";
        }
        JsonNode root = mapper.readTree(resp.body());
        if (root.path("error_id").isInt() && root.path("error_id").asInt() != 0) {
            log.warn("StackExchange API error: {}", root.path("error_message").asText());
            return "";
        }
        StringBuilder html = new StringBuilder();
        JsonNode items = root.path("items");
        if (items.isArray()) {
            for (JsonNode item : items) {
                html.append(item.path("body").asText(""));
            }
        }
        return html.toString();
    }

    private String extractLongestCodeBlock(String html, String currentBest) {
        if (html == null || html.isBlank()) return currentBest;
        Matcher m = CODE_BLOCK.matcher(html);
        String best = currentBest == null ? "" : currentBest;
        while (m.find()) {
            String code = htmlUnescape(stripTags(m.group(1))).trim();
            if (code.length() > best.length()) best = code;
        }
        return best;
    }

    private static String questionIdFromUrl(String url) {
        if (url == null) return null;
        Matcher m = QUESTION_ID.matcher(url);
        return m.find() ? m.group(1) : null;
    }

    private String fetchPlainText(URI uri, String provider) throws Exception {
        HttpRequest.Builder b = HttpRequest.newBuilder(uri)
                .timeout(Duration.ofSeconds(timeoutSeconds))
                .header("User-Agent", "PPA-Internet-Code-Search")
                .header("Accept", "text/plain,application/vnd.github.raw,application/json,*/*");
        if ("GITHUB".equals(provider) && githubToken != null && !githubToken.isBlank()) {
            b.header("Authorization", "Bearer " + githubToken.trim());
        }
        if ("GITLAB".equals(provider) && gitlabToken != null && !gitlabToken.isBlank()) {
            b.header("PRIVATE-TOKEN", gitlabToken.trim());
        }
        HttpResponse<String> resp = http.send(b.GET().build(), HttpResponse.BodyHandlers.ofString());
        if (resp.statusCode() < 200 || resp.statusCode() >= 300) return null;
        return resp.body();
    }

    private static boolean isAllowed(URI uri) {
        if (uri == null) return false;
        String scheme = uri.getScheme();
        if (scheme == null || !(scheme.equalsIgnoreCase("https") || scheme.equalsIgnoreCase("http"))) return false;
        String host = uri.getHost();
        if (host == null) return false;
        String h = host.toLowerCase();
        for (String allowed : ALLOWED_HOSTS) {
            if (h.equals(allowed) || h.endsWith("." + allowed)) return true;
        }
        return false;
    }

    private static boolean isProbablyBinary(String s) {
        if (s == null) return false;
        int len = Math.min(s.length(), 2000);
        int bad = 0;
        for (int i = 0; i < len; i++) {
            char c = s.charAt(i);
            if (c == 0) return true;
            if (Character.isISOControl(c) && c != '\n' && c != '\r' && c != '\t') bad++;
        }
        return bad > len * 0.02;
    }

    private static String truncate(String s, int max) {
        return s == null ? null : (s.length() <= max ? s : s.substring(0, max));
    }

    private static String stripTags(String s) {
        return s.replaceAll("<[^>]+>", "");
    }

    private static String htmlUnescape(String s) {
        return s.replace("&lt;", "<").replace("&gt;", ">").replace("&amp;", "&").replace("&quot;", "\"").replace("&#39;", "'");
    }
}
