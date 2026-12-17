package makko.dev.application.service.internetcodesearch;

import makko.dev.application.service.internetcodesearch.model.ExternalCodeDocument;
import makko.dev.application.service.internetcodesearch.model.ExternalMatchCandidate;
import makko.dev.application.service.internetcodesearch.model.ExternalSearchResult;
import makko.dev.application.service.internetcodesearch.port.ExternalCodeFetcher;
import makko.dev.application.service.internetcodesearch.port.SearchProvider;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Dieu phoi: sinh query -> search nhieu provider -> dedup -> fetch -> normalize -> match.
 * Khong persist DB; UseCase se lo luu job/source/match.
 *
 * <p>Hai che do:</p>
 * <ul>
 *   <li>{@link #searchAndMatch}: sinh query tu code sinh vien, cham diem voi code do.</li>
 *   <li>{@link #searchByQuery}: tim truc tiep theo mot query nguoi dung nhap, tra top-k.</li>
 * </ul>
 */
@Service
public class InternetCodeSearchCoordinator {

    private static final Logger log = LoggerFactory.getLogger(InternetCodeSearchCoordinator.class);

    private final List<SearchProvider> providers;
    private final ExternalCodeFetcher fetcher;
    private final CodeQueryGenerator queryGenerator;
    private final ExternalSourceDeduplicator deduplicator;
    private final ExternalCodeNormalizer normalizer;

    @Value("${ppa.internet-search.max-queries:3}")
    private int maxQueries = 3;
    @Value("${ppa.internet-search.max-results-per-provider:5}")
    private int maxResultsPerProvider = 5;
    @Value("${ppa.internet-search.max-fetch:10}")
    private int maxFetch = 10;
    @Value("${ppa.internet-search.top-k:10}")
    private int topK = 10;
    @Value("${ppa.internet-search.min-score:35.0}")
    private double minScore = 35.0;

    public InternetCodeSearchCoordinator(List<SearchProvider> providers,
                                         ExternalCodeFetcher fetcher,
                                         CodeQueryGenerator queryGenerator,
                                         ExternalSourceDeduplicator deduplicator,
                                         ExternalCodeNormalizer normalizer) {
        this.providers = providers;
        this.fetcher = fetcher;
        this.queryGenerator = queryGenerator;
        this.deduplicator = deduplicator;
        this.normalizer = normalizer;
    }

    public SearchOutcome searchAndMatch(String studentCode, String language, String algorithmName) {
        return searchAndMatch(studentCode, language, algorithmName, 0);
    }

    /**
     * @param requestedTopK so ket qua tot nhat can tra ve; <= 0 dung cau hinh top-k.
     */
    public SearchOutcome searchAndMatch(String studentCode, String language, String algorithmName, int requestedTopK) {
        String source = studentCode == null ? "" : studentCode;
        String normalizedStudent = normalizer.normalize(source);
        Set<String> studentTokens = tokens(normalizedStudent);

        int k = requestedTopK > 0 ? requestedTopK : topK;
        List<String> queries = queryGenerator.generate(source, language, algorithmName, maxQueries);
        SearchRun run = runQueries(queries, language, Math.max(maxFetch, k));

        List<ExternalMatchCandidate> matches = fetchAndMatch(
                run.unique(), studentTokens, normalizedStudent, true);
        matches.sort(Comparator.comparing(ExternalMatchCandidate::getSimilarityScore).reversed());
        matches = limit(matches, k);

        return new SearchOutcome(run.providers(), queries, run.totalRawResults(), run.unique().size(), matches);
    }

    /**
     * Tim ma nguon truc tiep bang mot query (khong can snippet), tra ve top-k tai lieu
     * giong query nhat. Dung cho endpoint {@code /internet-search/query}.
     */
    public QuerySearchOutcome searchByQuery(String query, String language, int requestedTopK) {
        String q = query == null ? "" : query.trim();
        int k = requestedTopK > 0 ? requestedTopK : topK;
        if (q.isBlank()) {
            return new QuerySearchOutcome(q, language, k, List.of(), 0, 0, List.of());
        }

        List<String> queries = List.of(q);
        SearchRun run = runQueries(queries, language, Math.max(maxFetch, k));

        String normalizedQuery = normalizer.normalize(q);
        Set<String> queryTokens = tokens(normalizedQuery);
        List<ExternalMatchCandidate> matches = fetchAndMatch(
                run.unique(), queryTokens, normalizedQuery, false);
        matches.sort(Comparator.comparing(ExternalMatchCandidate::getSimilarityScore).reversed());
        matches = limit(matches, k);

        return new QuerySearchOutcome(q, language, k, run.providers(), run.totalRawResults(),
                run.unique().size(), matches);
    }

    /** Goi moi provider dang bat cho tung query, dedup va gioi han so tai lieu se fetch. */
    private SearchRun runQueries(List<String> queries, String language, int fetchLimit) {
        List<ExternalSearchResult> allResults = new ArrayList<>();
        List<String> providerNames = new ArrayList<>();

        for (SearchProvider provider : providers) {
            if (provider == null || !provider.isEnabled()) continue;
            providerNames.add(provider.getProviderName());
            for (String q : queries) {
                try {
                    List<ExternalSearchResult> rs = provider.search(q, language, maxResultsPerProvider);
                    if (rs != null) allResults.addAll(rs);
                } catch (Exception e) {
                    // provider loi -> bo qua, khong pha ca job
                    log.warn("Search provider {} failed for query '{}': {}", provider.getProviderName(), q, e.getMessage());
                }
            }
        }

        List<ExternalSearchResult> unique = deduplicator.deduplicate(allResults);
        if (unique.size() > fetchLimit) unique = new ArrayList<>(unique.subList(0, fetchLimit));
        return new SearchRun(providerNames, allResults.size(), unique);
    }

    /**
     * Tai noi dung tung ket qua va cham diem.
     *
     * @param requireMinScore true voi che do so khop snippet (loai ket qua duoi nguong),
     *                        false voi query search (luon tra top-k).
     */
    private List<ExternalMatchCandidate> fetchAndMatch(List<ExternalSearchResult> unique,
                                                       Set<String> referenceTokens,
                                                       String normalizedReference,
                                                       boolean requireMinScore) {
        List<ExternalMatchCandidate> matches = new ArrayList<>();
        Set<String> seenHashes = new HashSet<>();
        for (ExternalSearchResult r : unique) {
            try {
                var docOpt = fetcher.fetch(r);
                if (docOpt.isEmpty()) continue;
                ExternalCodeDocument doc = docOpt.get();
                if (doc.getRawContent() == null || doc.getRawContent().isBlank()) continue;
                doc.setNormalizedContent(normalizer.normalize(doc.getRawContent()));
                doc.setContentHash(normalizer.sha256(doc.getNormalizedContent()));
                doc.setExcerpt(normalizer.excerpt(doc.getRawContent(), 400));
                if (doc.getContentHash() != null && !seenHashes.add(doc.getContentHash())) {
                    continue; // cung noi dung
                }
                ExternalMatchCandidate m = score(referenceTokens, normalizedReference, doc);
                if (!requireMinScore || m.getSimilarityScore().doubleValue() >= minScore) {
                    matches.add(m);
                }
            } catch (Exception e) {
                log.warn("Fetch/match failed for {}: {}", r.getSourceUrl(), e.getMessage());
            }
        }
        return matches;
    }

    private ExternalMatchCandidate score(Set<String> referenceTokens, String normalizedReference, ExternalCodeDocument doc) {
        Set<String> docTokens = tokens(doc.getNormalizedContent());
        double jaccard = jaccard(referenceTokens, docTokens);
        double containment = containment(referenceTokens, docTokens);
        double line = lineOverlap(normalizedReference, doc.getNormalizedContent());
        // trong so: containment quan trong cho dao van/doi ten bien, line overlap giup phat hien copy doan
        double score = (0.45 * containment + 0.35 * jaccard + 0.20 * line) * 100.0;
        if (score > 100) score = 100;
        if (score < 0) score = 0;

        ExternalMatchCandidate m = new ExternalMatchCandidate();
        m.setDocument(doc);
        m.setSimilarityScore(BigDecimal.valueOf(score).setScale(2, RoundingMode.HALF_UP));
        m.setMatchingAlgorithm("TOKEN_JACCARD_CONTAINMENT_LINE");
        m.setLocalStartLine(1);
        m.setLocalEndLine(countLines(normalizedReference));
        m.setSourceStartLine(1);
        m.setSourceEndLine(countLines(doc.getNormalizedContent()));
        m.setMatchedExcerpt(doc.getExcerpt());
        return m;
    }

    private static List<ExternalMatchCandidate> limit(List<ExternalMatchCandidate> matches, int k) {
        if (k <= 0 || matches.size() <= k) return matches;
        return new ArrayList<>(matches.subList(0, k));
    }

    private static Set<String> tokens(String normalized) {
        Set<String> s = new HashSet<>();
        if (normalized == null || normalized.isBlank()) return s;
        for (String raw : normalized.split("[^A-Za-z0-9_]+")) {
            if (raw.isEmpty()) continue;
            // binarySearch / binary_search -> binary + search de tang recall
            String spaced = raw.replace('_', ' ')
                    .replaceAll("([a-z0-9])([A-Z])", "$1 $2")
                    .replaceAll("([A-Z]+)([A-Z][a-z])", "$1 $2");
            for (String t : spaced.toLowerCase(Locale.ROOT).split("\\s+")) {
                if (t.length() < 2) continue;
                if (t.equals("str") || t.equals("c") || t.equals("0")) continue;
                s.add(t);
            }
        }
        return s;
    }

    private static double jaccard(Set<String> a, Set<String> b) {
        if (a.isEmpty() || b.isEmpty()) return 0;
        Set<String> inter = new HashSet<>(a);
        inter.retainAll(b);
        Set<String> union = new HashSet<>(a);
        union.addAll(b);
        return union.isEmpty() ? 0 : (double) inter.size() / (double) union.size();
    }

    private static double containment(Set<String> a, Set<String> b) {
        if (a.isEmpty() || b.isEmpty()) return 0;
        Set<String> inter = new HashSet<>(a);
        inter.retainAll(b);
        int min = Math.min(a.size(), b.size());
        return min == 0 ? 0 : (double) inter.size() / (double) min;
    }

    private static double lineOverlap(String a, String b) {
        Set<String> la = normalizedLines(a);
        Set<String> lb = normalizedLines(b);
        return containment(la, lb); // reuse containment
    }

    private static Set<String> normalizedLines(String s) {
        Set<String> out = new HashSet<>();
        if (s == null) return out;
        for (String line : s.split("\\R")) {
            String t = line.trim().toLowerCase(Locale.ROOT);
            if (t.length() < 8) continue;
            out.add(t);
        }
        return out;
    }

    private static int countLines(String s) {
        if (s == null || s.isEmpty()) return 0;
        int lines = 1;
        for (int i = 0; i < s.length(); i++) if (s.charAt(i) == '\n') lines++;
        return lines;
    }

    private record SearchRun(List<String> providers, int totalRawResults, List<ExternalSearchResult> unique) {}

    public record SearchOutcome(List<String> providers,
                                List<String> queries,
                                int totalRawResults,
                                int uniqueResults,
                                List<ExternalMatchCandidate> matches) {}

    public record QuerySearchOutcome(String query,
                                     String language,
                                     int topK,
                                     List<String> providers,
                                     int totalRawResults,
                                     int uniqueResults,
                                     List<ExternalMatchCandidate> matches) {}
}
