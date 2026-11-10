package makko.dev.application.service.similarity;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;

/**
 * Winnowing Algorithm Implementation for Code Plagiarism Detection
 *
 * Ported to the C++ (rolling hash + monotonic deque) algorithm provided:
 *   - preprocess : remove all whitespace + lowercase (C++ preprocess)
 *   - k-gram rolling hash (Rabin-Karp, base P = 31)  (C++ getFingerprintHashes)
 *   - sliding-window minimum via monotonic deque     (C++ getFingerprintHashes)
 *   - Jaccard similarity on fingerprint sets        (delegated to JaccardSimilarityService)
 *
 * Line numbers are tracked in addition to the C++ version (needed by findMatchingSegments).
 *
 * Reference: "Winnowing: Local Algorithms for Document Fingerprinting" (Schleimer et al., 2003)
 */
@Service
public class WinnowingService {

    private static final Logger log = LoggerFactory.getLogger(WinnowingService.class);


    private static final int DEFAULT_K = 30;
    private static final int DEFAULT_W = 64;
    private static final long P = 31;

    private final int k;
    private final int w;
    private final JaccardSimilarityService jaccardService;

    public WinnowingService() {
        this(DEFAULT_K, DEFAULT_W, new JaccardSimilarityService());
    }

    public WinnowingService(int k, int w) {
        this(k, w, new JaccardSimilarityService());
    }

    public WinnowingService(JaccardSimilarityService jaccardService) {
        this(DEFAULT_K, DEFAULT_W, jaccardService);
    }

    public WinnowingService(int k, int w, JaccardSimilarityService jaccardService) {
        this.k = (k < 1) ? DEFAULT_K : k;
        this.w = (w < 1) ? DEFAULT_W : w;
        this.jaccardService = (jaccardService != null) ? jaccardService : new JaccardSimilarityService();
    }

    /**
     * Record to store fingerprint with line number
     */
    public record Fingerprint(long hash, int lineNumber, String kgram) {

        /** Backwards-compatible constructor (k-gram text unknown). */
        public Fingerprint(long hash, int lineNumber) {
            this(hash, lineNumber, null);
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            if (o == null || getClass() != o.getClass()) return false;
            Fingerprint that = (Fingerprint) o;
            return hash == that.hash;
        }

        @Override
        public int hashCode() {
            return Long.hashCode(hash);
        }
    }

    /**
     * Record to store matching segment information
     */
    public record MatchSegment(int line1, int line2, long hash) {}

    /**
     * Generate fingerprints from source code using Winnowing algorithm.
     *
     * Pipeline (ported from C++):
     *   1. preprocess : remove whitespace + lowercase (track line numbers)
     *   2. rolling hash (Rabin-Karp) over k-grams
     *   3. sliding-window minimum via monotonic deque
     *   4. consecutive-dedup selection of fingerprints (with line numbers)
     *
     * @param code Source code to fingerprint
     * @return List of fingerprints (hash + line number)
     */
    public List<Fingerprint> generateFingerprints(String code) {
        if (code == null || code.isEmpty()) {
            log.warn("Empty code provided for fingerprinting");
            return Collections.emptyList();
        }

        long startTime = System.currentTimeMillis();

        // 1. preprocess (C++ preprocess) + line tracking
        Preprocessed pp = preprocess(code);
        String text = pp.text;
        int[] lineOf = pp.lineOf;
        int n = text.length();

        if (n < k) {
            log.info("Generated 0 fingerprints from {} chars in {} ms", code.length(), (System.currentTimeMillis() - startTime));
            return Collections.emptyList();
        }

        // 2. rolling hash (Rabin-Karp) (C++ getFingerprintHashes)
        long highP = 1;
        for (int i = 0; i < k - 1; i++) {
            highP *= P;
        }

        List<Long> hashes = new ArrayList<>();
        long currentHash = 0;
        for (int i = 0; i < k; i++) {
            currentHash = currentHash * P + (text.charAt(i) & 0xFF);
        }
        hashes.add(currentHash);

        for (int i = 1; i <= n - k; i++) {
            currentHash = (currentHash - (text.charAt(i - 1) & 0xFF) * highP) * P
                    + (text.charAt(i + k - 1) & 0xFF);
            hashes.add(currentHash);
        }

        int numHashes = hashes.size();

        // 3. sliding-window minimum via monotonic deque (C++ getFingerprintHashes)
        List<Fingerprint> fingerprints = new ArrayList<>();
        Deque<Integer> dq = new ArrayDeque<>();
        boolean hasLast = false;
        long lastHash = 0;

        for (int i = 0; i < numHashes; i++) {
            // remove indices outside window [i-w+1, i]
            while (!dq.isEmpty() && dq.peekFirst() <= i - w) {
                dq.pollFirst();
            }
            // robust winnowing: pop back only while strictly greater, keeping equal
            // values so an already-selected hash is preferred (Definition 3).
            while (!dq.isEmpty() && hashes.get(dq.peekLast()) > hashes.get(i)) {
                dq.pollLast();
            }
            dq.addLast(i);

            // window full -> select minimum
            if (i >= w - 1) {
                long selected = hashes.get(dq.peekFirst());
                if (!hasLast || selected != lastHash) {
                    int pos = dq.peekFirst();
                    // line of the last char of the selected gram (matches old Java behavior)
                    int ln = 1;
                    int lastIdx = pos + k - 1;
                    if (lastIdx >= 0 && lastIdx < lineOf.length) {
                        ln = lineOf[lastIdx];
                    } else if (pos >= 0 && pos < lineOf.length) {
                        ln = lineOf[pos];
                    }
                    if (ln <= 0) ln = 1;
                    String kgramText = text.substring(pos, Math.min(pos + k, n));
                    fingerprints.add(new Fingerprint(selected, ln, kgramText));
                    lastHash = selected;
                    hasLast = true;
                }
            }
        }

        long endTime = System.currentTimeMillis();
        log.info("Generated {} fingerprints from {} chars in {} ms",
                fingerprints.size(), code.length(), (endTime - startTime));

        return fingerprints;
    }

    /**
     * Getters for algorithm parameters (useful for tuning/monitoring).
     */
    public int getK() { return k; }
    public int getW() { return w; }

    /**
     * Density statistics for a given input (per paper Section 3.1 & 5).
     * density = numFingerprints / numKgrams. Theoretical (standard winnowing) = 2/(w+1).
     * If actual density is much higher than theoretical, the input likely has low-entropy
     * regions; robust winnowing (Definition 3) mitigates this.
     */
    public record DensityStats(int k, int w, int numKgrams, int numFingerprints, double actualDensity,
                               double theoreticalDensity, int guaranteeThreshold) {
        @Override
        public String toString() {
            return String.format("k=%d w=%d | kgrams=%d fingerprints=%d | density=%.5f (theory=%.5f) | guarantee=%d chars",
                    k, w, numKgrams, numFingerprints, actualDensity, theoreticalDensity, guaranteeThreshold);
        }
    }

    /**
     * Compute density statistics for code. Useful to verify k/w effectiveness.
     * Does not mutate state; re-runs fingerprinting internally.
     */
    public DensityStats computeDensity(String code) {
        List<Fingerprint> fps = generateFingerprints(code);
        if (code == null || code.isEmpty()) {
            return new DensityStats(k, w, 0, 0, 0.0, theoreticalDensity(), k + w - 1);
        }
        Preprocessed pp = preprocess(code);
        int n = pp.text.length();
        int numKgrams = (n >= k) ? (n - k + 1) : 0;
        double actual = (numKgrams == 0) ? 0.0 : (double) fps.size() / numKgrams;
        double theory = theoreticalDensity();
        if (actual > theory * 1.5) {
            log.warn("Actual density ({}) >> theoretical ({}) for w={}: possible low-entropy input; robust winnowing applied.",
                    actual, theory, w);
        }
        return new DensityStats(k, w, numKgrams, fps.size(), actual, theory, k + w - 1);
    }

    /**
     * Theoretical density of standard winnowing: 2/(w+1).
     */
    public double theoreticalDensity() {
        return 2.0 / (w + 1);
    }

    /**
     * Calculate similarity between two lists of fingerprints using Jaccard similarity.
     * Delegated to JaccardSimilarityService (merge-style, O(n+m)).
     *
     * @param fingerprints1 First list of fingerprints
     * @param fingerprints2 Second list of fingerprints
     * @return Similarity score (0.0 to 1.0)
     */
    public BigDecimal calculateSimilarity(List<Fingerprint> fingerprints1, List<Fingerprint> fingerprints2) {
        if (fingerprints1 == null || fingerprints2 == null ||
                fingerprints1.isEmpty() || fingerprints2.isEmpty()) {
            return BigDecimal.ZERO;
        }
        // Delegate to JaccardSimilarityService (BigDecimal fraction convention)
        return jaccardService.calculateSimilarityBigDecimalFromFingerprints(fingerprints1, fingerprints2);
    }

    /**
     * Find matching segments between two code snippets.
     * Returns list of line number pairs where matches occur.
     */
    public List<MatchSegment> findMatchingSegments(List<Fingerprint> fingerprints1,
                                                   List<Fingerprint> fingerprints2) {
        List<MatchSegment> matches = new ArrayList<>();

        if (fingerprints1 == null || fingerprints2 == null) {
            return matches;
        }

        // Create hash -> line number mapping for fingerprints2
        Map<Long, Integer> hashMap2 = new HashMap<>();
        for (Fingerprint fp : fingerprints2) {
            hashMap2.put(fp.hash(), fp.lineNumber());
        }

        // Find matches
        for (Fingerprint fp1 : fingerprints1) {
            Integer line2 = hashMap2.get(fp1.hash());
            if (line2 != null) {
                matches.add(new MatchSegment(fp1.lineNumber(), line2, fp1.hash()));
            }
        }

        log.debug("Found {} matching segments between snippets", matches.size());
        return matches;
    }

    // ==================== Helper Methods ====================

    /**
     * Preprocess: remove all whitespace + lowercase (C++ preprocess).
     * Also track the original line number for each cleaned character (addition for Java).
     */
    private static class Preprocessed {
        final String text;
        final int[] lineOf;

        Preprocessed(String text, int[] lineOf) {
            this.text = text;
            this.lineOf = lineOf;
        }
    }

    private Preprocessed preprocess(String code) {
        StringBuilder sb = new StringBuilder();
        List<Integer> lines = new ArrayList<>();
        int line = 1;
        for (int i = 0; i < code.length(); i++) {
            char c = code.charAt(i);
            if (c == '\n') {
                line++;
                continue;
            }
            if (Character.isWhitespace(c)) {
                continue;
            }
            sb.append(Character.toLowerCase(c));
            lines.add(line);
        }
        int[] arr = new int[lines.size()];
        for (int i = 0; i < lines.size(); i++) {
            arr[i] = lines.get(i);
        }
        return new Preprocessed(sb.toString(), arr);
    }
}