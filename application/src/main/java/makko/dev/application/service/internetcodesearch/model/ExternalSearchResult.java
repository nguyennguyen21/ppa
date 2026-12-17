package makko.dev.application.service.internetcodesearch.model;

import java.util.Objects;

/**
 * Ket qua tim kiem tho (chua tai noi dung file).
 */
public class ExternalSearchResult {
    private String provider;
    private String externalId;
    private String repositoryName;
    private String filePath;
    private String sourceUrl;
    private String fetchUrl;
    private String language;
    private String snippet;

    public ExternalSearchResult() {}

    public ExternalSearchResult(String provider, String externalId, String repositoryName,
                                String filePath, String sourceUrl, String language, String snippet) {
        this.provider = provider;
        this.externalId = externalId;
        this.repositoryName = repositoryName;
        this.filePath = filePath;
        this.sourceUrl = sourceUrl;
        this.language = language;
        this.snippet = snippet;
    }

    public String getProvider() { return provider; }
    public void setProvider(String provider) { this.provider = provider; }
    public String getExternalId() { return externalId; }
    public void setExternalId(String externalId) { this.externalId = externalId; }
    public String getRepositoryName() { return repositoryName; }
    public void setRepositoryName(String repositoryName) { this.repositoryName = repositoryName; }
    public String getFilePath() { return filePath; }
    public void setFilePath(String filePath) { this.filePath = filePath; }
    public String getSourceUrl() { return sourceUrl; }
    public void setSourceUrl(String sourceUrl) { this.sourceUrl = sourceUrl; }
    /** URL dung de tai noi dung (co the khac URL hien thi, vd GitHub contents API). */
    public String getFetchUrl() { return fetchUrl; }
    public void setFetchUrl(String fetchUrl) { this.fetchUrl = fetchUrl; }
    public String getLanguage() { return language; }
    public void setLanguage(String language) { this.language = language; }
    public String getSnippet() { return snippet; }
    public void setSnippet(String snippet) { this.snippet = snippet; }

    /**
     * Khoa dedup uu tien theo provider+externalId, fallback URL/path.
     */
    public String dedupKey() {
        if (provider != null && externalId != null && !externalId.isBlank()) {
            return provider.toLowerCase() + "|" + externalId;
        }
        if (sourceUrl != null && !sourceUrl.isBlank()) {
            return sourceUrl.trim().toLowerCase();
        }
        return Objects.toString(provider, "") + "|" + Objects.toString(repositoryName, "") + "|" + Objects.toString(filePath, "");
    }
}
