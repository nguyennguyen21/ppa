package makko.dev.presentation.controller;

import makko.dev.application.dto.response.InternetQuerySearchResponse;
import makko.dev.application.dto.response.InternetSearchResponse;
import makko.dev.application.service.internetcodesearch.model.ExternalMatchCandidate;
import makko.dev.application.usecase.internetcodesearch.SearchInternetCodeUseCase;
import makko.dev.domain.entity.ExternalCodeMatch;
import makko.dev.domain.entity.InternetSearchJob;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

@RestController
@RequestMapping("/api/v1/internet-search")
public class InternetCodeSearchController {

    private static final Logger log = LoggerFactory.getLogger(InternetCodeSearchController.class);
    private static final int MAX_TOP_K = 50;

    private final SearchInternetCodeUseCase searchInternetCodeUseCase;

    public InternetCodeSearchController(SearchInternetCodeUseCase searchInternetCodeUseCase) {
        this.searchInternetCodeUseCase = searchInternetCodeUseCase;
    }

    /**
     * Tao job tim kiem code tren Internet cho 1 snippet va tra ve ket qua.
     *
     * @param topK so ket qua tot nhat can tra ve (tuy chon, mac dinh theo cau hinh).
     */
    @PostMapping("/snippets/{snippetId}")
    public ResponseEntity<InternetSearchResponse> searchBySnippet(
            @PathVariable Integer snippetId,
            @RequestParam(name = "topK", required = false) Integer topK) {
        int k = clampTopK(topK);
        log.info("Internet code search requested for snippet {} (topK={})", snippetId, k);
        InternetSearchJob job = searchInternetCodeUseCase.execute(snippetId, k);
        SearchInternetCodeUseCase.ResultView view = searchInternetCodeUseCase.getResult(job.getId());
        return ResponseEntity.ok(toResponse(view));
    }

    /**
     * Tim ma nguon truc tiep bang query + top-k (khong can snippet, khong ghi DB).
     *
     * <p>Vi du: {@code GET /api/v1/internet-search/query?q=int%20mid%20=%20low%20+%20(high%20-%20low)%20/%202&language=cpp&topK=5}</p>
     */
    @GetMapping("/query")
    public ResponseEntity<InternetQuerySearchResponse> searchByQuery(
            @RequestParam(name = "q") String q,
            @RequestParam(name = "language", required = false) String language,
            @RequestParam(name = "topK", required = false) Integer topK) {
        if (q == null || q.isBlank()) {
            return ResponseEntity.badRequest().build();
        }
        if (!searchInternetCodeUseCase.isEnabled()) {
            return ResponseEntity.status(org.springframework.http.HttpStatus.SERVICE_UNAVAILABLE).build();
        }
        int k = clampTopK(topK);
        log.info("Internet code query search: '{}' language={} topK={}", q, language, k);

        var outcome = searchInternetCodeUseCase.searchByQuery(q, language, k);

        InternetQuerySearchResponse resp = new InternetQuerySearchResponse();
        resp.setQuery(outcome.query());
        resp.setLanguage(outcome.language());
        resp.setTopK(outcome.topK());
        resp.setProviders(outcome.providers());
        resp.setTotalQueries(1);
        resp.setTotalResults(outcome.totalRawResults());

        List<InternetSearchResponse.MatchItem> items = new ArrayList<>();
        for (ExternalMatchCandidate c : outcome.matches()) {
            items.add(toMatchItem(c));
        }
        resp.setMatches(items);
        return ResponseEntity.ok(resp);
    }

    /**
     * Lay ket qua job.
     */
    @GetMapping("/jobs/{jobId}")
    public ResponseEntity<InternetSearchResponse> getJob(@PathVariable Long jobId) {
        return ResponseEntity.ok(toResponse(searchInternetCodeUseCase.getResult(jobId)));
    }

    /**
     * Liet ke job theo snippet.
     */
    @GetMapping("/snippets/{snippetId}/jobs")
    public ResponseEntity<List<InternetSearchResponse>> getJobsBySnippet(@PathVariable Integer snippetId) {
        List<InternetSearchJob> jobs = searchInternetCodeUseCase.getJobsBySnippet(snippetId);
        List<InternetSearchResponse> out = new ArrayList<>();
        for (InternetSearchJob job : jobs) {
            out.add(toResponse(searchInternetCodeUseCase.getResult(job.getId())));
        }
        return ResponseEntity.ok(out);
    }

    private InternetSearchResponse toResponse(SearchInternetCodeUseCase.ResultView view) {
        InternetSearchJob job = view.job();
        List<ExternalCodeMatch> matches = view.matches();

        InternetSearchResponse resp = new InternetSearchResponse();
        resp.setJobId(job.getId());
        resp.setSnippetId(job.getSnippet() != null ? job.getSnippet().getCodeId() : null);
        resp.setStatus(job.getStatus() != null ? job.getStatus().name() : null);
        resp.setProviders(parseProviders(job.getProviders()));
        resp.setTotalQueries(job.getTotalQueries());
        resp.setTotalResults(job.getTotalResults());
        resp.setErrorMessage(job.getErrorMessage());
        resp.setStartedAt(job.getStartedAt());
        resp.setCompletedAt(job.getCompletedAt());

        List<InternetSearchResponse.MatchItem> items = new ArrayList<>();
        if (matches != null) {
            for (ExternalCodeMatch m : matches) {
                InternetSearchResponse.MatchItem item = new InternetSearchResponse.MatchItem();
                item.setMatchId(m.getId());
                if (m.getSource() != null) {
                    item.setProvider(m.getSource().getProvider());
                    item.setRepositoryName(m.getSource().getRepositoryName());
                    item.setFilePath(m.getSource().getFilePath());
                    item.setSourceUrl(m.getSource().getSourceUrl());
                    item.setLanguage(m.getSource().getLanguage());
                }
                item.setSimilarityScore(m.getSimilarityScore());
                item.setMatchingAlgorithm(m.getMatchingAlgorithm());
                item.setLocalStartLine(m.getLocalStartLine());
                item.setLocalEndLine(m.getLocalEndLine());
                item.setSourceStartLine(m.getSourceStartLine());
                item.setSourceEndLine(m.getSourceEndLine());
                item.setMatchedExcerpt(m.getMatchedExcerpt());
                items.add(item);
            }
        }
        resp.setMatches(items);
        return resp;
    }

    private static InternetSearchResponse.MatchItem toMatchItem(ExternalMatchCandidate c) {
        InternetSearchResponse.MatchItem item = new InternetSearchResponse.MatchItem();
        var doc = c.getDocument();
        if (doc != null) {
            item.setProvider(doc.getProvider());
            item.setRepositoryName(doc.getRepositoryName());
            item.setFilePath(doc.getFilePath());
            item.setSourceUrl(doc.getSourceUrl());
            item.setLanguage(doc.getLanguage());
        }
        item.setSimilarityScore(c.getSimilarityScore());
        item.setMatchingAlgorithm(c.getMatchingAlgorithm());
        item.setLocalStartLine(c.getLocalStartLine());
        item.setLocalEndLine(c.getLocalEndLine());
        item.setSourceStartLine(c.getSourceStartLine());
        item.setSourceEndLine(c.getSourceEndLine());
        item.setMatchedExcerpt(c.getMatchedExcerpt());
        return item;
    }

    private static int clampTopK(Integer topK) {
        if (topK == null || topK <= 0) return 0; // 0 = dung cau hinh ppa.internet-search.top-k
        return Math.min(topK, MAX_TOP_K);
    }

    private static List<String> parseProviders(String providersJson) {
        if (providersJson == null || providersJson.isBlank()) return List.of();
        String s = providersJson.trim();
        if (s.startsWith("[") && s.endsWith("]")) {
            s = s.substring(1, s.length() - 1).trim();
            if (s.isEmpty()) return List.of();
            List<String> out = new ArrayList<>();
            for (String part : s.split(",")) {
                String p = part.trim();
                if (p.startsWith("\"") && p.endsWith("\"") && p.length() >= 2) {
                    p = p.substring(1, p.length() - 1);
                }
                if (!p.isBlank()) out.add(p);
            }
            return out;
        }
        return Arrays.asList(providersJson);
    }
}
