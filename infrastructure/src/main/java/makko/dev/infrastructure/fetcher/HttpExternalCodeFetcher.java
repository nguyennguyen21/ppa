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

    @Override
    public Optional<ExternalCodeDocument> fetch(ExternalSearchResult result) {
        if (result == null || result.getSourceUrl() == null || result.getSourceUrl().isBlank()) {
            return Optional.empty();
        }
        try {
            URI uri = URI.create(result.getSourceUrl());
            if (!isAllowed(uri)) {
                log.warn("Blocked fetch to non-allowed host: {}", uri.getHost());
                return Optional.empty();
            }
            String host = uri.getHost() == null ? "" : uri.getHost().toLowerCase();
            String content;
            if (host.contains("api.github.com") && uri.getPath().contains("/contents/")) {
                content = fetchGithubContentApi(uri);
            } else if (host.contains("stackoverflow.com") && result.getProvider() != null && result.getProvider().equals("STACKEXCHANGE")) {
                content = fetchStackOverflowPage(uri);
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
            // Trang HTML (project page, trang loi...) khong phai code: khong cham diem.
            if (isProbablyHtml(content)) {
                return Optional.empty();
            }
            if (content.isBlank()) return Optional.empty();

            ExternalCodeDocument doc = new ExternalCodeDocument();
            doc.setProvider(result.getProvider());
            doc.setExternalId(result.getExternalId());
            doc.setRepositoryName(result.getRepositoryName());
            doc.setFilePath(result.getFilePath());
            doc.setSourceUrl(result.getSourceUrl());
            doc.setLanguage(result.getLanguage());
            doc.setRawContent(content);
            doc.setFetchedAt(LocalDateTime.now());
            return Optional.of(doc);
        } catch (Exception e) {
            log.warn("Fetch failed for {}: {}", result.getSourceUrl(), e.getMessage());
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

    private String fetchStackOverflowPage(URI uri) throws Exception {
        String html = fetchPlainText(uri, "STACKEXCHANGE");
        if (html == null) return null;
        // lay code block dai nhat
        Matcher m = CODE_BLOCK.matcher(html);
        String best = "";
        while (m.find()) {
            String code = htmlUnescape(stripTags(m.group(1))).trim();
            if (code.length() > best.length()) best = code;
        }
        return best.isBlank() ? null : best;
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

    private static boolean isProbablyHtml(String s) {
        if (s == null) return false;
        String head = s.substring(0, Math.min(s.length(), 512)).toLowerCase(java.util.Locale.ROOT);
        return head.contains("<!doctype html") || head.contains("<html");
    }

    private static String stripTags(String s) { return s.replaceAll("<[^>]+>", ""); }
    private static String htmlUnescape(String s) {
        return s.replace("&lt;", "<").replace("&gt;", ">").replace("&amp;", "&").replace("&quot;", "\"").replace("&#39;", "'");
    }
}
