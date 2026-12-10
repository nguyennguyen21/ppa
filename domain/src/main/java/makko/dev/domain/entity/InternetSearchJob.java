package makko.dev.domain.entity;

import makko.dev.domain.enums.InternetSearchStatus;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Mot lan tim kiem ma nguon tren Internet cho mot snippet.
 *
 * <p>Tuong ung bang {@code internet_search_jobs}. Quan he 1-N voi
 * {@link ExternalCodeMatch}.</p>
 */
public class InternetSearchJob {

    private Long id;
    private CodeSnippet snippet;
    private String assignmentId;
    private InternetSearchStatus status;

    /** JSON array ten provider, vi du {@code ["GITHUB","GITLAB"]}. */
    private String providers;

    private Integer totalQueries;
    private Integer totalResults;
    private LocalDateTime startedAt;
    private LocalDateTime completedAt;
    private String errorMessage;
    private LocalDateTime createdAt;

    // Relationships
    private List<ExternalCodeMatch> matches = new ArrayList<>();

    public InternetSearchJob() {}

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public CodeSnippet getSnippet() { return snippet; }
    public void setSnippet(CodeSnippet snippet) { this.snippet = snippet; }

    public String getAssignmentId() { return assignmentId; }
    public void setAssignmentId(String assignmentId) { this.assignmentId = assignmentId; }

    public InternetSearchStatus getStatus() { return status; }
    public void setStatus(InternetSearchStatus status) { this.status = status; }

    public String getProviders() { return providers; }
    public void setProviders(String providers) { this.providers = providers; }

    public Integer getTotalQueries() { return totalQueries; }
    public void setTotalQueries(Integer totalQueries) { this.totalQueries = totalQueries; }

    public Integer getTotalResults() { return totalResults; }
    public void setTotalResults(Integer totalResults) { this.totalResults = totalResults; }

    public LocalDateTime getStartedAt() { return startedAt; }
    public void setStartedAt(LocalDateTime startedAt) { this.startedAt = startedAt; }

    public LocalDateTime getCompletedAt() { return completedAt; }
    public void setCompletedAt(LocalDateTime completedAt) { this.completedAt = completedAt; }

    public String getErrorMessage() { return errorMessage; }
    public void setErrorMessage(String errorMessage) { this.errorMessage = errorMessage; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }

    public List<ExternalCodeMatch> getMatches() { return matches; }
    public void setMatches(List<ExternalCodeMatch> matches) { this.matches = matches; }
}
