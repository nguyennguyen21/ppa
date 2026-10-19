package makko.dev.application.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;
import java.util.zip.CRC32;

/**
 * Winnowing Algorithm Implementation for Code Plagiarism Detection
 *
 * Based on the SCANOSS Winnowing algorithm:
 * - Creates k-gram fingerprints from source code
 * - Uses sliding window to select minimum hashes
 * - Robust against variable renaming and formatting changes
 *
 * Reference: "Winnowing: Local Algorithms for Document Fingerprinting" (Schleimer et al., 2003)
 */
@Service
public class WinnowingService {

    private static final Logger log = LoggerFactory.getLogger(WinnowingService.class);

    // Algorithm parameters (matching C implementation)
    private static final int GRAM_SIZE = 30;      // K-gram size in bytes
    private static final int WINDOW_SIZE = 64;    // Window size for winnowing
    private static final long MAX_UINT32 = 4294967295L;

    /**
     * Record to store fingerprint with line number
     */
    public record Fingerprint(long hash, int lineNumber) {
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
     * Generate fingerprints from source code using Winnowing algorithm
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
        List<Fingerprint> fingerprints = new ArrayList<>();

        int line = 1;
        long lastHash = 0;

        // Buffers for gram and window
        byte[] gramBuffer = new byte[GRAM_SIZE * 4];
        int[] gram = new int[GRAM_SIZE];
        int gramPtr = 0;

        long[] windowBuffer = new long[WINDOW_SIZE * 4];
        int[] window = new int[WINDOW_SIZE];
        int windowPtr = 0;

        // Track position of smallest hash in window (optimization from C code)
        int lastSmallestPtr = 0;

        // Process one byte at a time
        for (int i = 0; i < code.length(); i++) {
            char c = code.charAt(i);

            if (c == '\n') {
                line++;
            }

            // Normalize byte (lowercase, ignore non-alphanumeric)
            int normalizedByte = normalize(c);
            if (normalizedByte == 0) {
                continue;
            }

            // Add byte to gram
            gram[gramPtr++] = normalizedByte;

            // Got a full gram?
            if (gramPtr >= GRAM_SIZE) {
                // Calculate CRC32 of gram
                long gramHash = calcCrc32(gram, GRAM_SIZE);

                // Add to window
                window[windowPtr++] = (int) gramHash;

                // Got a full window?
                if (windowPtr >= WINDOW_SIZE) {
                    // Find smallest hash in window (with optimization)
                    long smallestHash = findSmallestHash(window, lastSmallestPtr);
                    lastSmallestPtr = updateSmallestPtr(window, lastSmallestPtr);

                    // Add fingerprint if different from last
                    if (smallestHash != lastHash) {
                        // Hash the hash for better distribution
                        long finalHash = calcCrc32Long(smallestHash);
                        fingerprints.add(new Fingerprint(finalHash, line));
                        lastHash = smallestHash;
                    }

                    // Shift window
                    shiftWindow(window);
                    windowPtr = WINDOW_SIZE - 1;
                }

                // Shift gram
                shiftGram(gram);
                gramPtr = GRAM_SIZE - 1;
            }
        }

        long endTime = System.currentTimeMillis();
        log.info("Generated {} fingerprints from {} chars in {} ms",
                fingerprints.size(), code.length(), (endTime - startTime));

        return fingerprints;
    }

    /**
     * Calculate similarity between two sets of fingerprints using Jaccard similarity
     *
     * @param fingerprints1 First set of fingerprints
     * @param fingerprints2 Second set of fingerprints
     * @return Similarity score (0.0 to 1.0)
     */
    public BigDecimal calculateSimilarity(List<Fingerprint> fingerprints1, List<Fingerprint> fingerprints2) {
        if (fingerprints1 == null || fingerprints2 == null ||
                fingerprints1.isEmpty() || fingerprints2.isEmpty()) {
            return BigDecimal.ZERO;
        }

        // Extract unique hashes
        Set<Long> set1 = new HashSet<>();
        for (Fingerprint fp : fingerprints1) {
            set1.add(fp.hash());
        }

        Set<Long> set2 = new HashSet<>();
        for (Fingerprint fp : fingerprints2) {
            set2.add(fp.hash());
        }

        // Jaccard Similarity: |A ∩ B| / |A ∪ B|
        Set<Long> intersection = new HashSet<>(set1);
        intersection.retainAll(set2);

        Set<Long> union = new HashSet<>(set1);
        union.addAll(set2);

        if (union.isEmpty()) {
            return BigDecimal.ZERO;
        }

        double similarity = (double) intersection.size() / union.size();
        return BigDecimal.valueOf(similarity).setScale(4, RoundingMode.HALF_UP);
    }

    /**
     * Find matching segments between two code snippets
     * Returns list of line number pairs where matches occur
     */
    public List<MatchSegment> findMatchingSegments(List<Fingerprint> fingerprints1,
                                                   List<Fingerprint> fingerprints2) {
        List<MatchSegment> matches = new ArrayList<>();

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

    /**
     * Record to store matching segment information
     */
    public record MatchSegment(int line1, int line2, long hash) {}

    // ==================== Helper Methods ====================

    /**
     * Normalize character: lowercase, return 0 if not alphanumeric
     * Matches C implementation's normalize function
     */
    private int normalize(char c) {
        if (c < '0') return 0;
        if (c > 'z') return 0;
        if (c <= '9') return c;
        if (c >= 'a') return c;
        if (c >= 'A' && c <= 'Z') return c + 32; // Convert to lowercase
        return 0;
    }

    /**
     * Calculate CRC32 of byte array (gram)
     */
    private long calcCrc32(int[] data, int length) {
        CRC32 crc32 = new CRC32();
        byte[] bytes = new byte[length];
        for (int i = 0; i < length; i++) {
            bytes[i] = (byte) data[i];
        }
        crc32.update(bytes);
        return crc32.getValue();
    }

    /**
     * Calculate CRC32 of a long value (for re-hashing)
     */
    private long calcCrc32Long(long value) {
        CRC32 crc32 = new CRC32();
        byte[] bytes = new byte[8];
        for (int i = 0; i < 8; i++) {
            bytes[i] = (byte) ((value >> (i * 8)) & 0xFF);
        }
        crc32.update(bytes);
        return crc32.getValue();
    }

    /**
     * Find smallest hash in window (optimized version from C code)
     */
    private long findSmallestHash(int[] window, int lastSmallestPtr) {
        lastSmallestPtr--; // Window shifted left by 1

        if (lastSmallestPtr < 0) {
            // Last smallest was shifted out, scan entire window
            long smallest = window[0] & 0xFFFFFFFFL;
            for (int i = 1; i < WINDOW_SIZE; i++) {
                long current = window[i] & 0xFFFFFFFFL;
                if (current < smallest) {
                    smallest = current;
                }
            }
            return smallest;
        } else {
            // Last smallest still in window, compare with new element
            long smallest = window[lastSmallestPtr] & 0xFFFFFFFFL;
            long newElement = window[WINDOW_SIZE - 1] & 0xFFFFFFFFL;
            return Math.min(smallest, newElement);
        }
    }

    /**
     * Update position of smallest hash
     */
    private int updateSmallestPtr(int[] window, int lastSmallestPtr) {
        lastSmallestPtr--;

        if (lastSmallestPtr < 0) {
            // Scan to find new position
            long smallest = window[0] & 0xFFFFFFFFL;
            int smallestIdx = 0;
            for (int i = 1; i < WINDOW_SIZE; i++) {
                long current = window[i] & 0xFFFFFFFFL;
                if (current < smallest) {
                    smallest = current;
                    smallestIdx = i;
                }
            }
            return smallestIdx;
        } else {
            // Compare with new element
            long smallest = window[lastSmallestPtr] & 0xFFFFFFFFL;
            long newElement = window[WINDOW_SIZE - 1] & 0xFFFFFFFFL;
            if (newElement < smallest) {
                return WINDOW_SIZE - 1;
            }
            return lastSmallestPtr;
        }
    }

    /**
     * Shift window left by 1 position
     */
    private void shiftWindow(int[] window) {
        for (int i = 0; i < WINDOW_SIZE - 1; i++) {
            window[i] = window[i + 1];
        }
    }

    /**
     * Shift gram left by 1 position
     */
    private void shiftGram(int[] gram) {
        for (int i = 0; i < GRAM_SIZE - 1; i++) {
            gram[i] = gram[i + 1];
        }
    }
}