package makko.dev.application.service.similarity;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.*;

import static org.assertj.core.api.Assertions.*;

/**
 * Unit tests for JaccardSimilarityService (merge-style single pass).
 */
class JaccardSimilarityServiceTest {

    private JaccardSimilarityService service;

    @BeforeEach
    void setUp() {
        service = new JaccardSimilarityService();
    }

    // ---------- Edge cases ----------

    @Test
    @DisplayName("both empty -> 100.0")
    void bothEmpty_returns100() {
        assertThat(service.calculateSimilarity(Collections.emptySet(), Collections.emptySet()))
                .isEqualTo(100.0);
    }

    @Test
    @DisplayName("both empty (Detail) -> 100.0")
    void bothEmpty_detail_returns100() {
        JaccardSimilarityService.Detail d = service.calculateSimilarityDetail(
                Collections.emptySet(), Collections.emptySet());
        assertThat(d.percent).isEqualTo(100.0);
        assertThat(d.intersection).isEqualTo(0);
        assertThat(d.unionSize).isEqualTo(0);
    }

    @Test
    @DisplayName("first empty -> 0.0")
    void firstEmpty_returns0() {
        Set<Long> s2 = new TreeSet<>(Set.of(1L, 2L, 3L));
        assertThat(service.calculateSimilarity(Collections.emptySet(), s2)).isEqualTo(0.0);
    }

    @Test
    @DisplayName("second empty -> 0.0")
    void secondEmpty_returns0() {
        Set<Long> s1 = new TreeSet<>(Set.of(1L, 2L, 3L));
        assertThat(service.calculateSimilarity(s1, Collections.emptySet())).isEqualTo(0.0);
    }

    @Test
    @DisplayName("null inputs -> 0.0 (no NPE)")
    void nullInputs_noNPE() {
        assertThat(service.calculateSimilarity((Set<Long>) null, null)).isEqualTo(0.0);
        assertThat(service.calculateSimilarity((Collection<Long>) null, null)).isEqualTo(0.0);
        assertThat(service.calculateSimilarity((long[]) null, null)).isEqualTo(0.0);
    }

    // ---------- Basic cases ----------

    @Test
    @DisplayName("identical sets -> 100.0")
    void identical_returns100() {
        Set<Long> s = new TreeSet<>(Set.of(1L, 2L, 3L, 4L));
        assertThat(service.calculateSimilarity(s, new TreeSet<>(s))).isEqualTo(100.0);
    }

    @Test
    @DisplayName("disjoint sets -> 0.0")
    void disjoint_returns0() {
        Set<Long> s1 = new TreeSet<>(Set.of(1L, 2L, 3L));
        Set<Long> s2 = new TreeSet<>(Set.of(4L, 5L, 6L));
        assertThat(service.calculateSimilarity(s1, s2)).isEqualTo(0.0);
    }

    @Test
    @DisplayName("partial overlap")
    void partialOverlap() {
        // A={1,2,3}, B={2,3,4} -> intersection=2, union=4 -> 50%
        Set<Long> s1 = new TreeSet<>(Set.of(1L, 2L, 3L));
        Set<Long> s2 = new TreeSet<>(Set.of(2L, 3L, 4L));
        assertThat(service.calculateSimilarity(s1, s2)).isEqualTo(50.0);
    }

    @Test
    @DisplayName("subset -> intersection/union")
    void subset() {
        // A={1,2}, B={1,2,3,4} -> intersection=2, union=4 -> 50%
        Set<Long> s1 = new TreeSet<>(Set.of(1L, 2L));
        Set<Long> s2 = new TreeSet<>(Set.of(1L, 2L, 3L, 4L));
        assertThat(service.calculateSimilarity(s1, s2)).isEqualTo(50.0);
    }

    // ---------- Merge pass correctness (order independence) ----------

    @Test
    @DisplayName("unsorted input (HashSet) gives same result as sorted")
    void unsortedInput_sameResult() {
        Set<Long> s1 = new HashSet<>(Set.of(5L, 1L, 9L, 3L));
        Set<Long> s2 = new HashSet<>(Set.of(2L, 9L, 7L, 1L));
        // intersection={1,9}=2, union={1,2,3,5,7,9}=6 -> 33.333...%
        double r = service.calculateSimilarity(s1, s2);
        assertThat(r).isCloseTo(33.3333, within(0.001));
    }

    @Test
    @DisplayName("duplicates in Collection are deduped")
    void duplicates_deduped() {
        List<Long> c1 = Arrays.asList(1L, 1L, 2L, 2L);
        List<Long> c2 = Arrays.asList(1L, 2L, 3L);
        // sets: {1,2} vs {1,2,3} -> 2/3 = 66.666%
        double r = service.calculateSimilarity(c1, c2);
        assertThat(r).isCloseTo(66.6667, within(0.001));
    }

    // ---------- Overloads ----------

    @Test
    @DisplayName("long[] overload")
    void longArrayOverload() {
        long[] a1 = {1, 2, 3};
        long[] a2 = {2, 3, 4};
        assertThat(service.calculateSimilarity(a1, a2)).isEqualTo(50.0);
    }

    @Test
    @DisplayName("Collection overload")
    void collectionOverload() {
        List<Long> c1 = Arrays.asList(10L, 20L);
        List<Long> c2 = Arrays.asList(10L, 20L, 30L);
        assertThat(service.calculateSimilarity(c1, c2)).isCloseTo(66.6667, within(0.001));
    }

    // ---------- Fraction / BigDecimal ----------

    @Test
    @DisplayName("fraction returns 0-1")
    void fraction_returns0to1() {
        Set<Long> s1 = new TreeSet<>(Set.of(1L, 2L));
        Set<Long> s2 = new TreeSet<>(Set.of(1L, 2L, 3L, 4L));
        assertThat(service.calculateSimilarityFraction(s1, s2)).isEqualTo(0.5);
    }

    @Test
    @DisplayName("BigDecimal matches WinnowingService convention")
    void bigDecimal_matchesConvention() {
        Set<Long> s1 = new TreeSet<>(Set.of(1L, 2L));
        Set<Long> s2 = new TreeSet<>(Set.of(1L, 2L, 3L, 4L));
        BigDecimal bd = service.calculateSimilarityBigDecimal(s1, s2);
        assertThat(bd).isEqualByComparingTo(new BigDecimal("0.5000"));
    }

    // ---------- Detail ----------

    @Test
    @DisplayName("Detail exposes intersection/union")
    void detail_exposesCounts() {
        Set<Long> s1 = new TreeSet<>(Set.of(1L, 2L, 3L));
        Set<Long> s2 = new TreeSet<>(Set.of(2L, 3L, 4L));
        JaccardSimilarityService.Detail d = service.calculateSimilarityDetail(s1, s2);
        assertThat(d.intersection).isEqualTo(2);
        assertThat(d.unionSize).isEqualTo(4);
        assertThat(d.percent).isEqualTo(50.0);
    }

    @Test
    @DisplayName("Detail one empty")
    void detail_oneEmpty() {
        Set<Long> s1 = new TreeSet<>(Set.of(1L, 2L, 3L));
        JaccardSimilarityService.Detail d = service.calculateSimilarityDetail(s1, Collections.emptySet());
        assertThat(d.intersection).isEqualTo(0);
        assertThat(d.unionSize).isEqualTo(3);
        assertThat(d.percent).isEqualTo(0.0);
    }

    // ---------- Fingerprint lists ----------

    @Test
    @DisplayName("Fingerprint list overload dedups by hash")
    void fingerprintListOverload() {
        List<WinnowingService.Fingerprint> fp1 = List.of(
                new WinnowingService.Fingerprint(10L, 1),
                new WinnowingService.Fingerprint(10L, 5), // duplicate hash
                new WinnowingService.Fingerprint(20L, 2));
        List<WinnowingService.Fingerprint> fp2 = List.of(
                new WinnowingService.Fingerprint(10L, 3),
                new WinnowingService.Fingerprint(30L, 4));
        // sets: {10,20} vs {10,30} -> 1/3 = 33.333%
        double r = service.calculateSimilarityFromFingerprints(fp1, fp2);
        assertThat(r).isCloseTo(33.3333, within(0.001));
    }

    @Test
    @DisplayName("BigDecimal from Fingerprint lists")
    void bigDecimalFromFingerprints() {
        List<WinnowingService.Fingerprint> fp1 = List.of(new WinnowingService.Fingerprint(1L, 1));
        List<WinnowingService.Fingerprint> fp2 = List.of(new WinnowingService.Fingerprint(1L, 1));
        BigDecimal bd = service.calculateSimilarityBigDecimalFromFingerprints(fp1, fp2);
        assertThat(bd).isEqualByComparingTo(BigDecimal.ONE);
    }
}