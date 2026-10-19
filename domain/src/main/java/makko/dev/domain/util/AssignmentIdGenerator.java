package makko.dev.domain.util;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * Utility class to generate unique Assignment IDs based on timestamp.
 * Format: AS_yyyyMMdd_HHmm (e.g., AS_20261019_1430)
 */
public class AssignmentIdGenerator {

    // ISO-style format: year-month-day_hour-minute
    private static final DateTimeFormatter FORMATTER =
            DateTimeFormatter.ofPattern("yyyyMMdd_HHmm");

    /**
     * Generate a new Assignment ID using current timestamp
     */
    public static String generate() {
        return generate(LocalDateTime.now());
    }

    /**
     * Generate Assignment ID from a specific timestamp (for testing/flexibility)
     */
    public static String generate(LocalDateTime timestamp) {
        if (timestamp == null) {
            timestamp = LocalDateTime.now();
        }
        return "AS_" + timestamp.format(FORMATTER);
    }

    /**
     * Parse timestamp back from Assignment ID (for reporting/sorting)
     */
    public static LocalDateTime parseTimestamp(String assignmentId) {
        if (assignmentId == null || !assignmentId.startsWith("AS_")) {
            throw new IllegalArgumentException("Invalid assignment ID format: " + assignmentId);
        }
        String dateTimeStr = assignmentId.substring(3); // Remove "AS_"
        return LocalDateTime.parse(dateTimeStr, FORMATTER);
    }
}