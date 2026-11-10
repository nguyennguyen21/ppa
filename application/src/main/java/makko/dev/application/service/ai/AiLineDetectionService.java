package makko.dev.application.service.ai;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Line-level AI suspicion scoring.
 *
 * Heuristic (feature-based, aligned with MlFeatureVectorBuilder features):
 *   - Long descriptive identifiers (avg length > 4)          -> AI-like
 *   - Consistent camelCase / snake_case naming               -> AI-like
 *   - Presence of comments / docstrings                      -> AI-like
 *   - Proper indentation (multiple of 4 spaces)               -> AI-like
 *   - Type annotations (int, double, String, ...)            -> AI-like
 *   - No magic numbers (only 0/1 or named constants)         -> AI-like
 *   - Descriptive function names (length > 8)                -> AI-like
 *   - Long structured lines                                  -> AI-like
 *
 * Score in [0.0, 1.0]: 0.0 = likely human, 1.0 = likely AI.
 * Lines with score >= threshold (default 0.5) are flagged as suspicious.
 */
@Service
public class AiLineDetectionService {

    private static final Logger log = LoggerFactory.getLogger(AiLineDetectionService.class);

    public static final double DEFAULT_THRESHOLD = 0.5;

    public record LineSuspicion(int lineNumber, double score, String reason, String lineText) {}

    private static final Pattern IDENT_PATTERN = Pattern.compile("\\b[a-zA-Z_]\\w*\\b");
    private static final Pattern CAMEL_PATTERN = Pattern.compile("[a-z][a-zA-Z0-9]*");
    private static final Pattern SNAKE_PATTERN = Pattern.compile("[a-z][a-z0-9_]*");
    private static final Pattern TYPE_PATTERN = Pattern.compile("\\b(int|double|float|char|boolean|long|short|byte|String|void|auto|var|let|const)\\b");
    private static final Pattern COMMENT_PATTERN = Pattern.compile("//.*|/\\*.*?\\*/|#.*", Pattern.DOTALL);
    private static final Pattern NUMBER_PATTERN = Pattern.compile("\\b\\d+(?:\\.\\d+)?\\b");

    /**
     * Score each line of code for AI suspicion.
     *
     * @param code      source code
     * @param language  programming language (hint, optional)
     * @return list of LineSuspicion for lines with score >= DEFAULT_THRESHOLD, sorted by lineNumber
     */
    public List<LineSuspicion> detectSuspiciousLines(String code, String language) {
        return detectSuspiciousLines(code, language, DEFAULT_THRESHOLD);
    }

    public List<LineSuspicion> detectSuspiciousLines(String code, String language, double threshold) {
        List<LineSuspicion> result = new ArrayList<>();
        if (code == null || code.isBlank()) return result;

        String[] lines = code.split("\\r?\\n", -1);
        for (int i = 0; i < lines.length; i++) {
            String line = lines[i];
            String trimmed = line.trim();
            if (trimmed.isEmpty()) continue;

            double score = 0.0;
            StringBuilder reasons = new StringBuilder();

            // 1. Comment presence
            if (COMMENT_PATTERN.matcher(trimmed).find()) {
                score += 0.15;
                reasons.append("comment; ");
            }

            // 2. Type annotations
            Matcher typeM = TYPE_PATTERN.matcher(trimmed);
            int typeCount = 0;
            while (typeM.find()) typeCount++;
            if (typeCount > 0) {
                score += Math.min(0.15, 0.05 * typeCount);
                reasons.append("typed; ");
            }

            // 3. Identifier analysis
            Matcher idM = IDENT_PATTERN.matcher(trimmed);
            List<String> ids = new ArrayList<>();
            while (idM.find()) {
                String id = idM.group();
                if (!isKeyword(id)) ids.add(id);
            }
            if (!ids.isEmpty()) {
                double avgLen = ids.stream().mapToInt(String::length).average().orElse(0);
                if (avgLen >= 5) {
                    score += 0.20;
                    reasons.append("long-ids; ");
                } else if (avgLen >= 3) {
                    score += 0.08;
                }
                // naming consistency
                boolean allCamel = ids.stream().allMatch(s -> s.matches("[a-z][a-zA-Z0-9]*"));
                boolean allSnake = ids.stream().allMatch(s -> s.matches("[a-z][a-z0-9_]*"));
                if (ids.size() >= 2 && (allCamel || allSnake)) {
                    score += 0.15;
                    reasons.append("consistent-naming; ");
                }
            }

            // 4. Indentation (multiple of 4)
            int indent = countLeadingSpaces(line);
            if (indent > 0 && indent % 4 == 0) {
                score += 0.10;
                reasons.append("indent-4; ");
            }

            // 5. Descriptive function name
            Matcher funcM = Pattern.compile("\\b[a-zA-Z_]\\w*\\s+([a-zA-Z_]\\w*)\\s*\\(").matcher(trimmed);
            if (funcM.find()) {
                String fn = funcM.group(1);
                if (fn.length() >= 8) {
                    score += 0.10;
                    reasons.append("descriptive-fn; ");
                }
            }

            // 6. Magic numbers check
            Matcher numM = NUMBER_PATTERN.matcher(trimmed);
            boolean hasMagic = false;
            while (numM.find()) {
                String num = numM.group();
                if (!num.equals("0") && !num.equals("1") && !num.equals("2")) {
                    hasMagic = true;
                }
            }
            if (!hasMagic && NUMBER_PATTERN.matcher(trimmed).find()) {
                score += 0.10;
                reasons.append("no-magic; ");
            }

            // 7. Long structured line
            if (trimmed.length() >= 40) {
                score += 0.05;
            }

            score = Math.min(1.0, score);

            if (score >= threshold) {
                String reason = reasons.length() > 0 ? reasons.toString().trim() : "heuristic";
                result.add(new LineSuspicion(i + 1, round(score), reason, trimmed));
            }
        }

        log.debug("Detected {} suspicious lines out of {}", result.size(), lines.length);
        return result;
    }

    /**
     * Score the whole snippet for AI suspicion (average of line scores).
     */
    public double scoreSnippet(String code) {
        List<LineSuspicion> susp = detectSuspiciousLines(code, null, 0.0);
        if (susp.isEmpty()) return 0.0;
        double sum = 0;
        int totalLines = code.split("\\r?\\n", -1).length;
        // count non-empty lines
        int nonEmpty = 0;
        for (String l : code.split("\\r?\\n", -1)) if (!l.trim().isEmpty()) nonEmpty++;
        if (nonEmpty == 0) return 0.0;
        // average score over all non-empty lines (suspicious ones scored, others 0)
        for (LineSuspicion ls : susp) sum += ls.score();
        return Math.min(1.0, sum / nonEmpty);
    }

    private int countLeadingSpaces(String line) {
        int c = 0;
        for (char ch : line.toCharArray()) {
            if (ch == ' ') c++;
            else if (ch == '\t') c += 4;
            else break;
        }
        return c;
    }

    private boolean isKeyword(String id) {
        return Set.of("if", "else", "for", "while", "do", "switch", "case", "break",
                "continue", "return", "int", "double", "float", "char", "boolean",
                "long", "short", "byte", "void", "class", "struct", "public",
                "private", "protected", "static", "final", "new", "null", "true",
                "false", "const", "auto", "var", "let").contains(id.toLowerCase());
    }

    private double round(double v) {
        return Math.round(v * 100.0) / 100.0;
    }
}