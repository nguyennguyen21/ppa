package makko.dev.application.service.classification;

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
 * <p>Hai nguon tin hieu duoc ket hop:</p>
 * <ol>
 *   <li><b>Model line-level</b> ({@link LineLevelClassifierService}) tren cac
 *       dac trung token/format cua {@link LineFeatureExtractor}. Model duoc
 *       train tu nhan file (dong cua file AI = 1, file human = 0), nen day la
 *       "attribution" don gian thay cho tree-sitter.</li>
 *   <li><b>Heuristic da hieu chinh</b> (giu nguyen tu ban cu): ten dai, naming
 *       nhat quan, comment, thut le 4, type annotation, magic number...</li>
 * </ol>
 *
 * <p>Khi model chua train, chi dung heuristic. Khi model da train, diem dong =
 * {@code 0.7 * P(AI) + 0.3 * heuristic}. Diem snippet khong con la trung binh
 * cong don gian (von luon &lt; 0.5), ma la trung binh co trong so voi phan vi
 * 90 de phan anh ca dong "rat giong AI".</p>
 */
@Service
public class AiLineDetectionService {

    private static final Logger log = LoggerFactory.getLogger(AiLineDetectionService.class);

    public static final double DEFAULT_THRESHOLD = 0.5;

    private final LineLevelClassifierService lineModel;

    @org.springframework.beans.factory.annotation.Value("${ppa.ml.line-model-enabled:false}")
    private boolean lineModelEnabled = false;

    public AiLineDetectionService(LineLevelClassifierService lineModel) {
        this.lineModel = lineModel;
    }

    public record LineSuspicion(int lineNumber, double score, String reason, String lineText) {}

    private record ScoredLine(int lineNumber, double score, String reason,
                              String lineText, boolean blank) {}

    private static final Pattern IDENT_PATTERN = Pattern.compile("\\b[a-zA-Z_]\\w*\\b");
    private static final Pattern CAMEL_PATTERN = Pattern.compile("[a-z][a-zA-Z0-9]*");
    private static final Pattern SNAKE_PATTERN = Pattern.compile("[a-z][a-z0-9_]*");
    private static final Pattern TYPE_PATTERN = Pattern.compile("\\b(int|double|float|char|boolean|long|short|byte|String|void|auto|var|let|const)\\b");
    private static final Pattern COMMENT_PATTERN = Pattern.compile("//.*|/\\*.*?\\*/|#.*", Pattern.DOTALL);
    private static final Pattern NUMBER_PATTERN = Pattern.compile("\\b\\d+(?:\\.\\d+)?\\b");
    private static final Pattern FUNCTION_SIGNATURE_PATTERN =
            Pattern.compile("\\b[a-zA-Z_]\\w*\\s+([a-zA-Z_]\\w*)\\s*\\(");

    /**
     * Score each line of code for AI suspicion.
     */
    public List<LineSuspicion> detectSuspiciousLines(String code, String language) {
        return detectSuspiciousLines(code, language, DEFAULT_THRESHOLD);
    }

    public List<LineSuspicion> detectSuspiciousLines(String code, String language, double threshold) {
        return detectSuspiciousLines(code, language, threshold, 0.0);
    }

    /** Phien ban co them xac suat AI cua ca file (file-level prior). */
    public List<LineSuspicion> detectSuspiciousLines(String code, String language, double threshold,
                                                     double fileAiProbability) {
        List<LineSuspicion> result = new ArrayList<>();
        if (code == null || code.isBlank()) return result;

        for (ScoredLine line : scoreAllLines(code, fileAiProbability)) {
            if (line.blank()) continue;
            if (line.score() >= threshold) {
                result.add(new LineSuspicion(line.lineNumber(), round(line.score()),
                        line.reason(), line.lineText()));
            }
        }
        log.debug("Detected {} suspicious lines out of {} (modelEnabled={})",
                result.size(), code.split("\\r?\\n", -1).length, isModelBased());
        return result;
    }

    /**
     * Cham diem toan bo dong, ke ca dong duoi nguong, de tinh diem snippet.
     */
    private List<ScoredLine> scoreAllLines(String code) {
        return scoreAllLines(code, 0.0);
    }

    private List<ScoredLine> scoreAllLines(String code, double fileAiProbability) {
        List<ScoredLine> scored = new ArrayList<>();
        List<LineFeatureExtractor.LabelledLine> lines =
                LineFeatureExtractor.extractFileWithNumbers(code, fileAiProbability);
        // Line-level model chi bat khi co du lieu nhan cap dong dang tin cay (cau hinh).
        boolean useModel = lineModelEnabled && lineModel != null;

        for (LineFeatureExtractor.LabelledLine line : lines) {
            String trimmed = line.text() == null ? "" : line.text().trim();
            if (line.blank()) {
                scored.add(new ScoredLine(line.lineNumber(), 0.0, "blank", trimmed, true));
                continue;
            }

            HeuristicScore heuristic = heuristicScore(trimmed, line.text());
            double modelProbability = useModel
                    ? lineModel.predictAiProbability(line.features()) : -1.0;

            double score;
            String reason;
            if (modelProbability >= 0.0) {
                score = 0.7 * modelProbability + 0.3 * heuristic.score();
                reason = heuristic.reason().isEmpty()
                        ? String.format("ml=%.2f", modelProbability)
                        : String.format("ml=%.2f; %s", modelProbability, heuristic.reason());
            } else {
                if (fileAiProbability > 0.0) {
                    score = 0.3 * fileAiProbability + 0.7 * heuristic.score();
                    reason = heuristic.reason().isEmpty()
                            ? String.format("file=%.2f", fileAiProbability)
                            : String.format("file=%.2f; %s", fileAiProbability, heuristic.reason());
                } else {
                    score = heuristic.score();
                    reason = heuristic.reason().isEmpty() ? "heuristic" : heuristic.reason();
                }
            }

            scored.add(new ScoredLine(line.lineNumber(), Math.min(1.0, score), reason, trimmed, false));
        }
        return scored;
    }

    /**
     * Diem AI cho ca snippet.
     *
     * <p>Voi model da train: {@code 0.5 * mean + 0.5 * p90} de mot vai dong
     * rat giong AI keo diem snippet len tren nguong 0.5. Voi heuristic thuan,
     * giu cach tinh trung binh tren cac dong khong trong.</p>
     */
    public double scoreSnippet(String code) {
        return scoreSnippet(code, 0.0);
    }

    public double scoreSnippet(String code, double fileAiProbability) {
        if (code == null || code.isBlank()) return 0.0;
        List<ScoredLine> lines = scoreAllLines(code, fileAiProbability);
        List<Double> values = new ArrayList<>();
        for (ScoredLine line : lines) {
            if (!line.blank()) {
                values.add(line.score());
            }
        }
        if (values.isEmpty()) return 0.0;

        double mean = values.stream().mapToDouble(Double::doubleValue).average().orElse(0.0);
        // Line-level ML dang bi vo hieu hoa (isModelBased() == false), nen khong de
        // model cu anh huong cach tong hop diem. Chi dung trung binh don gian.
        if (!isModelBased()) {
            return Math.min(1.0, mean);
        }
        List<Double> sorted = new ArrayList<>(values);
        sorted.sort(Double::compareTo);
        int index = (int) Math.ceil(0.9 * sorted.size()) - 1;
        index = Math.max(0, Math.min(sorted.size() - 1, index));
        double p90 = sorted.get(index);
        return Math.max(0.0, Math.min(1.0, 0.5 * mean + 0.5 * p90));
    }

    public double scoreSnippet(String code, String language) {
        return scoreSnippet(code);
    }

    public double scoreSnippet(String code, String language, double fileAiProbability) {
        return scoreSnippet(code, fileAiProbability);
    }

    /** True neu line detection dang dung model (khong chi heuristic). */
    public boolean isModelBased() {
        return lineModelEnabled && lineModel != null;
    }

    // =====================================================================
    // HEURISTIC (giu nguyen cac tin hieu cu, tach ra de tai su dung)
    // =====================================================================

    private record HeuristicScore(double score, String reason) {}

    private HeuristicScore heuristicScore(String trimmed, String line) {
        // Bo qua cac dong preprocessor va dong chi co dau ngoac/cham phay.
        if (trimmed.startsWith("#")) {
            return new HeuristicScore(0.0, "preprocessor");
        }
        if (trimmed.matches("[{};]+")) {
            return new HeuristicScore(0.0, "syntax-only");
        }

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
            boolean allCamel = ids.stream().allMatch(s -> CAMEL_PATTERN.matcher(s).matches());
            boolean allSnake = ids.stream().allMatch(s -> SNAKE_PATTERN.matcher(s).matches());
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
        Matcher funcM = FUNCTION_SIGNATURE_PATTERN.matcher(trimmed);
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

        return new HeuristicScore(Math.min(1.0, score), reasons.toString().trim());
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
