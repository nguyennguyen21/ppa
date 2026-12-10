package makko.dev.application.dto.response;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public class InternetSearchResponse {
    private Long jobId;
    private Integer snippetId;
    private String status;
    private List<String> providers;
    private Integer totalQueries;
    private Integer totalResults;
    private String errorMessage;
    private LocalDateTime startedAt;
    private LocalDateTime completedAt;
    private List<MatchItem> matches;

    public Long getJobId() { return jobId; }
    public void setJobId(Long jobId) { this.jobId = jobId; }
    public Integer getSnippetId() { return snippetId; }
    public void setSnippetId(Integer snippetId) { this.snippetId = snippetId; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public List<String> getProviders() { return providers; }
    public void setProviders(List<String> providers) { this.providers = providers; }
    public Integer getTotalQueries() { return totalQueries; }
    public void setTotalQueries(Integer totalQueries) { this.totalQueries = totalQueries; }
    public Integer getTotalResults() { return totalResults; }
    public void setTotalResults(Integer totalResults) { this.totalResults = totalResults; }
    public String getErrorMessage() { return errorMessage; }
    public void setErrorMessage(String errorMessage) { this.errorMessage = errorMessage; }
    public LocalDateTime getStartedAt() { return startedAt; }
    public void setStartedAt(LocalDateTime startedAt) { this.startedAt = startedAt; }
    public LocalDateTime getCompletedAt() { return completedAt; }
    public void setCompletedAt(LocalDateTime completedAt) { this.completedAt = completedAt; }
    public List<MatchItem> getMatches() { return matches; }
    public void setMatches(List<MatchItem> matches) { this.matches = matches; }

    public static class MatchItem {
        private Long matchId;
        private String provider;
        private String repositoryName;
        private String filePath;
        private String sourceUrl;
        private String language;
        private BigDecimal similarityScore;
        private String matchingAlgorithm;
        private Integer localStartLine;
        private Integer localEndLine;
        private Integer sourceStartLine;
        private Integer sourceEndLine;
        private String matchedExcerpt;

        public Long getMatchId() { return matchId; }
        public void setMatchId(Long matchId) { this.matchId = matchId; }
        public String getProvider() { return provider; }
        public void setProvider(String provider) { this.provider = provider; }
        public String getRepositoryName() { return repositoryName; }
        public void setRepositoryName(String repositoryName) { this.repositoryName = repositoryName; }
        public String getFilePath() { return filePath; }
        public void setFilePath(String filePath) { this.filePath = filePath; }
        public String getSourceUrl() { return sourceUrl; }
        public void setSourceUrl(String sourceUrl) { this.sourceUrl = sourceUrl; }
        public String getLanguage() { return language; }
        public void setLanguage(String language) { this.language = language; }
        public BigDecimal getSimilarityScore() { return similarityScore; }
        public void setSimilarityScore(BigDecimal similarityScore) { this.similarityScore = similarityScore; }
        public String getMatchingAlgorithm() { return matchingAlgorithm; }
        public void setMatchingAlgorithm(String matchingAlgorithm) { this.matchingAlgorithm = matchingAlgorithm; }
        public Integer getLocalStartLine() { return localStartLine; }
        public void setLocalStartLine(Integer localStartLine) { this.localStartLine = localStartLine; }
        public Integer getLocalEndLine() { return localEndLine; }
        public void setLocalEndLine(Integer localEndLine) { this.localEndLine = localEndLine; }
        public Integer getSourceStartLine() { return sourceStartLine; }
        public void setSourceStartLine(Integer sourceStartLine) { this.sourceStartLine = sourceStartLine; }
        public Integer getSourceEndLine() { return sourceEndLine; }
        public void setSourceEndLine(Integer sourceEndLine) { this.sourceEndLine = sourceEndLine; }
        public String getMatchedExcerpt() { return matchedExcerpt; }
        public void setMatchedExcerpt(String matchedExcerpt) { this.matchedExcerpt = matchedExcerpt; }
    }
}
