package makko.dev.presentation.controller;

import makko.dev.application.dto.response.InternetSearchResponse;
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

    private final SearchInternetCodeUseCase searchInternetCodeUseCase;

    public InternetCodeSearchController(SearchInternetCodeUseCase searchInternetCodeUseCase) {
        this.searchInternetCodeUseCase = searchInternetCodeUseCase;
    }

    /**
     * Tao job tim kiem code tren Internet cho 1 snippet va tra ve ket qua.
     */
    @PostMapping("/snippets/{snippetId}")
    public ResponseEntity<InternetSearchResponse> searchBySnippet(@PathVariable Integer snippetId) {
        log.info("Internet code search requested for snippet {}", snippetId);
        InternetSearchJob job = searchInternetCodeUseCase.execute(snippetId);
        SearchInternetCodeUseCase.ResultView view = searchInternetCodeUseCase.getResult(job.getId());
        return ResponseEntity.ok(toResponse(view));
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
