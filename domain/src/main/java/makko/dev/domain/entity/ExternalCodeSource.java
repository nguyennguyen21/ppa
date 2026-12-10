package makko.dev.domain.entity;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Mot nguon ma nguon tim thay tren Internet (GitHub, GitLab, StackOverflow...).
 *
 * <p>Tuong ung bang {@code external_code_sources}. Du lieu duoc luu lai de tai
 * su dung cho nhieu lan tim kiem khac nhau.</p>
 */
public class ExternalCodeSource {

    private Long id;
    private String provider;
    private String externalId;
    private String repositoryName;
    private String filePath;
    private String sourceUrl;
    private String language;
    private String contentHash;
    private String sourceExcerpt;
    private LocalDateTime fetchedAt;
    private LocalDateTime createdAt;

    // Relationships
    private List<ExternalCodeMatch> matches = new ArrayList<>();

    public ExternalCodeSource() {}

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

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

    public String getLanguage() { return language; }
    public void setLanguage(String language) { this.language = language; }

    public String getContentHash() { return contentHash; }
    public void setContentHash(String contentHash) { this.contentHash = contentHash; }

    public String getSourceExcerpt() { return sourceExcerpt; }
    public void setSourceExcerpt(String sourceExcerpt) { this.sourceExcerpt = sourceExcerpt; }

    public LocalDateTime getFetchedAt() { return fetchedAt; }
    public void setFetchedAt(LocalDateTime fetchedAt) { this.fetchedAt = fetchedAt; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }

    public List<ExternalCodeMatch> getMatches() { return matches; }
    public void setMatches(List<ExternalCodeMatch> matches) { this.matches = matches; }
}
