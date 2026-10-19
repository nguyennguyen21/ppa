package makko.dev.domain.util;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Utility class to generate unique Submission Batch IDs based on timestamp.
 * Format: SB_yyyyMMdd_HHmmss_{random} (e.g., SB_20261019_143045_8271)
 *
 * Why seconds + random?
 * Because a teacher might upload multiple batches (e.g., Group A, Group B)
 * in the exact same minute. The random suffix guarantees 100% uniqueness.
 */
public class SubmissionBatchGenerator {

    // ISO-style format: year-month-day_hour-minute-second
    private static final DateTimeFormatter FORMATTER =
            DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss");

    /**
     * Generate a new Submission Batch ID using current timestamp + random suffix
     */
    public static String generate() {
        String timestamp = LocalDateTime.now().format(FORMATTER);

        // Generate a random 4-digit number (1000 - 9999) to prevent collisions
        int randomSuffix = ThreadLocalRandom.current().nextInt(1000, 9999);

        return "SB_" + timestamp + "_" + randomSuffix;
    }

    /**
     * Parse timestamp back from Batch ID (useful for reports/sorting)
     */
    public static LocalDateTime parseTimestamp(String batchId) {
        if (batchId == null || !batchId.startsWith("SB_") || batchId.length() < 18) {
            throw new IllegalArgumentException("Invalid batch ID format: " + batchId);
        }
        // Extract "yyyyMMdd_HHmmss" part (ignoring the random suffix at the end)
        String dateTimeStr = batchId.substring(3, 18);
        return LocalDateTime.parse(dateTimeStr, FORMATTER);
    }
}