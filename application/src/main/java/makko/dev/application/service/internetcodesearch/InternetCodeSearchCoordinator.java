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
 */
@Service
public class InternetCodeSearchCoordinator {

    private static final Logger log = LoggerFactory.getLogger(InternetCodeSearchCoordinator.class);

    /** Keyword ngon ngu: co trong moi bai nen khong dung de ket luan dao van. */
    private static final Set<String> STOP_WORDS = Set.of(
            "int", "void", "char", "float", "double", "bool", "auto", "return", "if", "else", "for", "while",
            "do", "switch", "case", "default", "break", "continue", "goto", "sizeof", "unsigned", "signed",
            "long", "short", "const", "static", "class", "struct", "union", "enum", "template", "typename",
            "public", "private", "protected", "virtual", "override", "final", "new", "delete", "this",
            "true", "false", "null", "nullptr", "include", "define", "ifdef", "endif", "pragma", "using",
            "namespace", "std", "main", "printf", "scanf", "cout", "cin", "endl", "string", "str", "out",
            "system", "println", "vector", "queue", "stack", "push", "pop", "size", "length", "begin", "end"
    );

    private final List<SearchProvider> providers;
    private final ExternalCodeFetcher fetcher;
    private final CodeQueryGenerator queryGenerator;
    private final ExternalSourceDeduplicator deduplicator;
    private final ExternalCodeNormalizer normalizer;

    @Value("${ppa.internet-search.max-queries:4}")
    private int maxQueries = 4;
    @Value("${ppa.internet-search.max-results-per-provider:5}")
    private int maxResultsPerProvider = 5;
    @Value("${ppa.internet-search.max-fetch:8}")
    private int maxFetch = 8;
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
        String source = studentCode == null ? "" : studentCode;
        String normalizedStudent = normalizer.normalize(source);
        Set<String> studentTokens = tokens(normalizedStudent);

        List<String> queries = queryGenerator.generate(source, language, algorithmName, maxQueries);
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
        if (unique.size() > maxFetch) unique = unique.subList(0, maxFetch);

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
                ExternalMatchCandidate m = score(studentTokens, normalizedStudent, doc);
                if (m.getSimilarityScore().doubleValue() >= minScore) {
                    matches.add(m);
                }
            } catch (Exception e) {
                log.warn("Fetch/match failed for {}: {}", r.getSourceUrl(), e.getMessage());
            }
        }

        matches.sort(Comparator.comparing(ExternalMatchCandidate::getSimilarityScore).reversed());
        return new SearchOutcome(providerNames, queries, allResults.size(), unique.size(), matches);
    }

    private ExternalMatchCandidate score(Set<String> studentTokens, String normalizedStudent, ExternalCodeDocument doc) {
        Set<String> docTokens = tokens(doc.getNormalizedContent());
        double jaccard = jaccard(studentTokens, docTokens);
        double containment = containment(studentTokens, docTokens);
        double line = lineOverlap(normalizedStudent, doc.getNormalizedContent());
        // trong so: containment quan trong cho dao van/doi ten bien, line overlap giup phat hien copy doan
        double score = (0.45 * containment + 0.35 * jaccard + 0.20 * line) * 100.0;
        if (score > 100) score = 100;
        if (score < 0) score = 0;

        ExternalMatchCandidate m = new ExternalMatchCandidate();
        m.setDocument(doc);
        m.setSimilarityScore(BigDecimal.valueOf(score).setScale(2, RoundingMode.HALF_UP));
        m.setMatchingAlgorithm("TOKEN_JACCARD_CONTAINMENT_LINE");
        m.setLocalStartLine(1);
        m.setLocalEndLine(countLines(normalizedStudent));
        m.setSourceStartLine(1);
        m.setSourceEndLine(countLines(doc.getNormalizedContent()));
        m.setMatchedExcerpt(doc.getExcerpt());
        return m;
    }

    private static Set<String> tokens(String normalized) {
        Set<String> s = new HashSet<>();
        if (normalized == null || normalized.isBlank()) return s;
        for (String t : normalized.toLowerCase(Locale.ROOT).split("[^a-z0-9_]+")) {
            if (t.length() < 2) continue;
            if (STOP_WORDS.contains(t)) continue;
            s.add(t);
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
        // chia theo a (phia bai nop): "bao nhieu phan code cua sinh vien co trong nguon ngoai".
        // Chia theo min(a,b) lam file ngoai ngan bi diem 1.0 gia tao.
        return (double) inter.size() / (double) a.size();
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

    public record SearchOutcome(List<String> providers,
                                List<String> queries,
                                int totalRawResults,
                                int uniqueResults,
                                List<ExternalMatchCandidate> matches) {}
}

