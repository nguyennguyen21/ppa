package makko.dev.application.service.similarity;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.*;

/**
 * Jaccard Similarity Service for Winnowing fingerprints.
 *
 * Port of the C++ calculateSimilarity() (merge-style single pass):
 *   - Input : two sets of winnowing fingerprint hashes (uint64 in C++, Long in Java)
 *   - Output: Jaccard similarity in percent [0.0, 100.0]
 *             |A ∩ B| / |A ∪ B| * 100
 *
 * Complexity: O(|A| + |B|) time, O(1) extra space (no intermediate sets).
 *
 * Edge cases (kept identical to C++):
 *   - both empty  -> 100.0
 *   - one empty   -> 0.0
 */
@Service
public class JaccardSimilarityService {

    private static final Logger log = LoggerFactory.getLogger(JaccardSimilarityService.class);

    /**
     * Jaccard similarity between two sets of winnowing fingerprint hashes.
     * Merge-style single pass (no extra sets allocated).
     *
     * @param set1 first fingerprint set
     * @param set2 second fingerprint set
     * @return similarity in percent [0.0, 100.0]
     */
    public double calculateSimilarity(Set<Long> set1, Set<Long> set2) {
        // Null means "no data provided" -> 0.0 (matches WinnowingService convention for null fingerprints).
        // (C++ has no null sets; empty+empty -> 100.0 is handled below for actual empty sets.)
        if (set1 == null || set2 == null) {
            return 0.0;
        }

        // Edge cases (identical to C++): both empty -> 100.0
        if (set1.isEmpty() && set2.isEmpty()) {
            return 100.0;
        }
        if (set1.isEmpty() || set2.isEmpty()) {
            return 0.0;
        }

        // Ensure sorted iteration (C++ std::set is ordered).
        // Optimization: if input is already a SortedSet, avoid copying+sorting (O(n) instead of O(n log n)).
        List<Long> s1 = sortedList(set1);
        List<Long> s2 = sortedList(set2);

        // Merge-style single pass: O(|s1| + |s2|) time, O(1) extra space.
        long intersection = 0;
        int i1 = 0, i2 = 0;
        int n1 = s1.size(), n2 = s2.size();
        while (i1 < n1 && i2 < n2) {
            long v1 = s1.get(i1);
            long v2 = s2.get(i2);
            if (v1 < v2) {
                i1++;
            } else if (v2 < v1) {
                i2++;
            } else {
                intersection++;
                i1++;
                i2++;
            }
        }

        // |A ∪ B| = |A| + |B| - |A ∩ B|
        long unionSize = (long) n1 + (long) n2 - intersection;
        if (unionSize == 0) {
            return 0.0;
        }
        return (double) intersection / unionSize * 100.0;
    }

    /**
     * Overload: accept collections (converts to sorted sets internally).
     */
    public double calculateSimilarity(Collection<Long> c1, Collection<Long> c2) {
        if (c1 == null || c2 == null) return 0.0;
        return calculateSimilarity(new TreeSet<>(c1), new TreeSet<>(c2));
    }

    /**
     * Overload: accept two arrays of long (winnowing hash arrays).
     */
    public double calculateSimilarity(long[] a1, long[] a2) {
        if (a1 == null || a2 == null) return 0.0;
        Set<Long> s1 = new TreeSet<>();
        Set<Long> s2 = new TreeSet<>();
        for (long v : a1) s1.add(v);
        for (long v : a2) s2.add(v);
        return calculateSimilarity(s1, s2);
    }

    /**
     * Convenience: returns similarity as a fraction [0.0, 1.0] (Java convention),
     * derived from the percent value.
     */
    public double calculateSimilarityFraction(Set<Long> set1, Set<Long> set2) {
        return calculateSimilarity(set1, set2) / 100.0;
    }

    /**
     * Convenience: returns similarity as a fraction [0.0, 1.0] for collections.
     */
    public double calculateSimilarityFraction(Collection<Long> c1, Collection<Long> c2) {
        return calculateSimilarity(c1, c2) / 100.0;
    }

    /**
     * Detailed result including intersection/union counts (useful for debugging winnowing).
     */
    public static class Detail {
        public final long intersection;
        public final long unionSize;
        public final double percent;
        public Detail(long intersection, long unionSize, double percent) {
            this.intersection = intersection;
            this.unionSize = unionSize;
            this.percent = percent;
        }
        @Override
        public String toString() {
            return String.format("intersection=%d, union=%d, similarity=%.4f%%", intersection, unionSize, percent);
        }
    }

    /**
     * Detailed Jaccard (merge-style single pass) returning counts + percent.
     * Same algorithm as calculateSimilarity, but exposes intersection/union.
     */
    public Detail calculateSimilarityDetail(Set<Long> set1, Set<Long> set2) {
        if (set1 == null || set2 == null) {
            return new Detail(0, 0, 0.0);
        }
        if (set1.isEmpty() && set2.isEmpty()) {
            return new Detail(0, 0, 100.0);
        }
        if (set1.isEmpty() || set2.isEmpty()) {
            return new Detail(0, Math.max(set1.size(), set2.size()), 0.0);
        }

        List<Long> s1 = sortedList(set1);
        List<Long> s2 = sortedList(set2);

        long intersection = 0;
        int i1 = 0, i2 = 0;
        int n1 = s1.size(), n2 = s2.size();
        while (i1 < n1 && i2 < n2) {
            long v1 = s1.get(i1);
            long v2 = s2.get(i2);
            if (v1 < v2) {
                i1++;
            } else if (v2 < v1) {
                i2++;
            } else {
                intersection++;
                i1++;
                i2++;
            }
        }
        long unionSize = (long) n1 + (long) n2 - intersection;
        double percent = (unionSize == 0) ? 0.0 : (double) intersection / unionSize * 100.0;
        return new Detail(intersection, unionSize, percent);
    }

    /**
     * Detailed Jaccard for collections.
     */
    public Detail calculateSimilarityDetail(Collection<Long> c1, Collection<Long> c2) {
        if (c1 == null || c2 == null) return new Detail(0, 0, 0.0);
        return calculateSimilarityDetail(new TreeSet<>(c1), new TreeSet<>(c2));
    }

    /**
     * Optimization helper: returns a sorted list view of the collection.
     * - If input is already a SortedSet, copies in O(n) (no sort needed).
     * - Otherwise sorts in O(n log n).
     * - Null/empty -> empty list.
     */
    private static List<Long> sortedList(Collection<Long> c) {
        if (c == null || c.isEmpty()) {
            return Collections.emptyList();
        }
        if (c instanceof SortedSet) {
            return new ArrayList<>((SortedSet<Long>) c);
        }
        List<Long> list = new ArrayList<>(c);
        Collections.sort(list);
        return list;
    }

    /**
     * BigDecimal overload matching WinnowingService.calculateSimilarity convention (fraction 0.0-1.0).
     * Converts percent -> fraction with 4 decimal places.
     */
    public java.math.BigDecimal calculateSimilarityBigDecimal(Set<Long> set1, Set<Long> set2) {
        double percent = calculateSimilarity(set1, set2);
        return java.math.BigDecimal.valueOf(percent / 100.0)
                .setScale(4, java.math.RoundingMode.HALF_UP);
    }

    /**
     * BigDecimal overload for collections.
     */
    public java.math.BigDecimal calculateSimilarityBigDecimal(Collection<Long> c1, Collection<Long> c2) {
        if (c1 == null || c2 == null) return java.math.BigDecimal.ZERO;
        return calculateSimilarityBigDecimal(new TreeSet<>(c1), new TreeSet<>(c2));
    }

    /**
     * Convenience: compute Jaccard directly from two WinnowingService.Fingerprint lists.
     * Extracts the hash from each Fingerprint (dedup via Set).
     */
    public double calculateSimilarityFromFingerprints(List<makko.dev.application.service.similarity.WinnowingService.Fingerprint> fp1,
                                                     List<makko.dev.application.service.similarity.WinnowingService.Fingerprint> fp2) {
        Set<Long> s1 = new TreeSet<>();
        Set<Long> s2 = new TreeSet<>();
        if (fp1 != null) for (makko.dev.application.service.similarity.WinnowingService.Fingerprint f : fp1) s1.add(f.hash());
        if (fp2 != null) for (makko.dev.application.service.similarity.WinnowingService.Fingerprint f : fp2) s2.add(f.hash());
        return calculateSimilarity(s1, s2);
    }

    /**
     * BigDecimal version for Fingerprint lists (matches WinnowingService convention).
     */
    public java.math.BigDecimal calculateSimilarityBigDecimalFromFingerprints(
            List<makko.dev.application.service.similarity.WinnowingService.Fingerprint> fp1,
            List<makko.dev.application.service.similarity.WinnowingService.Fingerprint> fp2) {
        double percent = calculateSimilarityFromFingerprints(fp1, fp2);
        return java.math.BigDecimal.valueOf(percent / 100.0)
                .setScale(4, java.math.RoundingMode.HALF_UP);
    }
}