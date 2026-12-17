package makko.dev.application.dto.response;

import java.util.List;

/**
 * Ket qua tim ma nguon truc tiep bang query + top-k.
 * Khong gan voi mot snippet/job nen khong can luu DB.
 */
public class InternetQuerySearchResponse {
    private String query;
    private String language;
    private int topK;
    private List<String> providers;
    private int totalQueries;
    private int totalResults;
    private List<InternetSearchResponse.MatchItem> matches;

    public String getQuery() { return query; }
    public void setQuery(String query) { this.query = query; }
    public String getLanguage() { return language; }
    public void setLanguage(String language) { this.language = language; }
    public int getTopK() { return topK; }
    public void setTopK(int topK) { this.topK = topK; }
    public List<String> getProviders() { return providers; }
    public void setProviders(List<String> providers) { this.providers = providers; }
    public int getTotalQueries() { return totalQueries; }
    public void setTotalQueries(int totalQueries) { this.totalQueries = totalQueries; }
    public int getTotalResults() { return totalResults; }
    public void setTotalResults(int totalResults) { this.totalResults = totalResults; }
    public List<InternetSearchResponse.MatchItem> getMatches() { return matches; }
    public void setMatches(List<InternetSearchResponse.MatchItem> matches) { this.matches = matches; }
}
