package makko.dev.application.usecase.internetcodesearch;

import makko.dev.application.service.internetcodesearch.InternetCodeSearchCoordinator;
import makko.dev.application.service.internetcodesearch.model.ExternalMatchCandidate;
import makko.dev.domain.entity.CodeSnippet;
import makko.dev.domain.entity.ExternalCodeMatch;
import makko.dev.domain.entity.ExternalCodeSource;
import makko.dev.domain.entity.InternetSearchJob;
import makko.dev.domain.enums.InternetSearchStatus;
import makko.dev.domain.repository.CodeSnippetRepository;
import makko.dev.domain.repository.ExternalCodeMatchRepository;
import makko.dev.domain.repository.ExternalCodeSourceRepository;
import makko.dev.domain.repository.InternetSearchJobRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Use case: tim code tren Internet cho 1 snippet va luu ket qua vao DB.
 * DB khong doi schema; dung cac bang external_code_* da co.
 */
@Service
public class SearchInternetCodeUseCase {

    private static final Logger log = LoggerFactory.getLogger(SearchInternetCodeUseCase.class);

    private final CodeSnippetRepository snippetRepository;
    private final InternetSearchJobRepository jobRepository;
    private final ExternalCodeSourceRepository sourceRepository;
    private final ExternalCodeMatchRepository matchRepository;
    private final InternetCodeSearchCoordinator coordinator;

    @Value("${ppa.internet-search.enabled:false}")
    private boolean enabled = false;

    public SearchInternetCodeUseCase(CodeSnippetRepository snippetRepository,
                                     InternetSearchJobRepository jobRepository,
                                     ExternalCodeSourceRepository sourceRepository,
                                     ExternalCodeMatchRepository matchRepository,
                                     InternetCodeSearchCoordinator coordinator) {
        this.snippetRepository = snippetRepository;
        this.jobRepository = jobRepository;
        this.sourceRepository = sourceRepository;
        this.matchRepository = matchRepository;
        this.coordinator = coordinator;
    }

    public InternetSearchJob execute(Integer snippetId) {
        return execute(snippetId, 0);
    }

    /**
     * @param topK so ket qua tot nhat can luu/tra ve; <= 0 dung cau hinh top-k.
     */
    public InternetSearchJob execute(Integer snippetId, int topK) {
        CodeSnippet snippet = snippetRepository.findById(snippetId)
                .orElseThrow(() -> new IllegalArgumentException("Snippet not found: " + snippetId));

        InternetSearchJob job = new InternetSearchJob();
        job.setSnippet(snippet);
        job.setAssignmentId(snippet.getAssignmentId());
        job.setStatus(InternetSearchStatus.RUNNING);
        job.setProviders("[]");
        job.setTotalQueries(0);
        job.setTotalResults(0);
        job.setStartedAt(LocalDateTime.now());
        job.setCreatedAt(LocalDateTime.now());
        job = jobRepository.save(job);

        if (!enabled) {
            job.setStatus(InternetSearchStatus.FAILED);
            job.setErrorMessage("Internet search is disabled. Set ppa.internet-search.enabled=true and configure provider tokens.");
            job.setCompletedAt(LocalDateTime.now());
            return jobRepository.update(job);
        }

        try {
            String code = snippet.getNormalizedContent() != null && !snippet.getNormalizedContent().isBlank()
                    ? snippet.getNormalizedContent() : snippet.getRawContent();
            var outcome = coordinator.searchAndMatch(code, snippet.getLanguage(), snippet.getAlgorithmName(), topK);

            job.setProviders(toJsonArray(outcome.providers()));
            job.setTotalQueries(outcome.queries().size());
            job.setTotalResults(outcome.totalRawResults());

            // xoa match cu cua job nay (an toan khi retry)
            matchRepository.deleteBySearchJobId(job.getId());

            for (ExternalMatchCandidate c : outcome.matches()) {
                ExternalCodeSource source = upsertSource(c);
                ExternalCodeMatch match = new ExternalCodeMatch();
                match.setSearchJob(job);
                match.setSource(source);
                match.setLocalStartLine(c.getLocalStartLine());
                match.setLocalEndLine(c.getLocalEndLine());
                match.setSourceStartLine(c.getSourceStartLine());
                match.setSourceEndLine(c.getSourceEndLine());
                match.setSimilarityScore(c.getSimilarityScore());
                match.setMatchingAlgorithm(c.getMatchingAlgorithm());
                match.setMatchedExcerpt(c.getMatchedExcerpt());
                match.setCreatedAt(LocalDateTime.now());
                matchRepository.save(match);
            }

            job.setStatus(InternetSearchStatus.COMPLETED);
            job.setCompletedAt(LocalDateTime.now());
            job.setErrorMessage(null);
            return jobRepository.update(job);
        } catch (Exception e) {
            log.error("Internet search failed for snippet {}: {}", snippetId, e.getMessage(), e);
            job.setStatus(InternetSearchStatus.FAILED);
            job.setErrorMessage(truncate(e.getMessage(), 1000));
            job.setCompletedAt(LocalDateTime.now());
            return jobRepository.update(job);
        }
    }

    public Optional<InternetSearchJob> getJob(Long jobId) {
        return jobRepository.findById(jobId);
    }

    public List<InternetSearchJob> getJobsBySnippet(Integer snippetId) {
        return jobRepository.findBySnippetId(snippetId);
    }

    public List<ExternalCodeMatch> getMatches(Long jobId) {
        return matchRepository.findBySearchJobIdOrderBySimilarityScoreDesc(jobId);
    }

    /** Bat/tat tinh nang theo {@code ppa.internet-search.enabled}. */
    public boolean isEnabled() {
        return enabled;
    }

    /**
     * Tim truc tiep theo query nguoi dung nhap (khong can snippet, khong ghi DB).
     */
    public InternetCodeSearchCoordinator.QuerySearchOutcome searchByQuery(String query, String language, int topK) {
        if (!enabled) {
            throw new IllegalStateException("Internet search is disabled");
        }
        return coordinator.searchByQuery(query, language, topK);
    }

    public ResultView getResult(Long jobId) {
        InternetSearchJob job = jobRepository.findById(jobId)
                .orElseThrow(() -> new IllegalArgumentException("Job not found: " + jobId));
        List<ExternalCodeMatch> matches = matchRepository.findBySearchJobIdOrderBySimilarityScoreDesc(jobId);
        return new ResultView(job, matches);
    }

    private ExternalCodeSource upsertSource(ExternalMatchCandidate c) {
        var doc = c.getDocument();
        Optional<ExternalCodeSource> existing = Optional.empty();
        if (doc.getProvider() != null && doc.getExternalId() != null && !doc.getExternalId().isBlank()) {
            existing = sourceRepository.findByProviderAndExternalId(doc.getProvider(), doc.getExternalId());
        }
        if (existing.isEmpty() && doc.getContentHash() != null) {
            List<ExternalCodeSource> byHash = sourceRepository.findByContentHash(doc.getContentHash());
            if (!byHash.isEmpty()) existing = Optional.of(byHash.get(0));
        }
        ExternalCodeSource src = existing.orElseGet(ExternalCodeSource::new);
        src.setProvider(doc.getProvider());
        src.setExternalId(doc.getExternalId());
        src.setRepositoryName(doc.getRepositoryName());
        src.setFilePath(doc.getFilePath());
        src.setSourceUrl(doc.getSourceUrl());
        src.setLanguage(doc.getLanguage());
        src.setContentHash(doc.getContentHash());
        src.setSourceExcerpt(doc.getExcerpt());
        src.setFetchedAt(doc.getFetchedAt() != null ? doc.getFetchedAt() : LocalDateTime.now());
        if (src.getCreatedAt() == null) src.setCreatedAt(LocalDateTime.now());
        return existing.isPresent() ? sourceRepository.update(src) : sourceRepository.save(src);
    }

    private static String toJsonArray(List<String> items) {
        if (items == null || items.isEmpty()) return "[]";
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < items.size(); i++) {
            if (i > 0) sb.append(',');
            sb.append('"').append(items.get(i).replace("\\", "\\\\").replace("\"", "\\\"")).append('"');
        }
        sb.append(']');
        return sb.toString();
    }

    private static String truncate(String s, int max) {
        if (s == null) return null;
        return s.length() <= max ? s : s.substring(0, max);
    }

    public record ResultView(InternetSearchJob job, List<ExternalCodeMatch> matches) {}
}
