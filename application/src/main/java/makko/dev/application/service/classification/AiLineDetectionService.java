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
 *       dac trung token/format cua {@link LineFeatureExtractor}. LUU Y: model
 *       hien co duoc train tu nhan cap FILE (moi dong cua file AI = 1), khong
 *       phai nhan cap dong. Vi vay ket qua chi la <b>dau hieu phong cach dang
 *       chu y</b>, khong phai bang chung xac dinh mot dong do AI viet. Mac dinh
 *       model bi tat ({@code ppa.ml.line-model-enabled=false}) va chi bat khi
 *       co bo du lieu nhan cap dong dang tin cay.</li>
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

    /**
     * Mac dinh TAT: model line-level hien tai duoc train tu nhan cap FILE
     * (moi dong cua file AI = 1), khong phai nhan cap dong. Vi vay no khong du
     * co so de ket luan mot dong cu the do AI viet. Chi bat khi da co bo du
     * lieu nhan cap dong dang tin cay (xem LineLevelLabelPolicy).
     */
    @org.springframework.beans.factory.annotation.Value("${ppa.ml.line-model-enabled:false}")
    private boolean lineModelEnabled = false;

    /**
     * Nguon nguong duy nhat cho diem dong. Duoc inject khi chay trong Spring;
     * test/constructor truc tiep co the de null va se dung
     * {@link #DEFAULT_THRESHOLD}.
     */
    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private ClassificationPolicy classificationPolicy;

    public AiLineDetectionService(LineLevelClassifierService lineModel) {
        this.lineModel = lineModel;
    }

    /** Nguong hien hanh (theo ClassificationPolicy neu co, nguoc lai 0.5). */
    public double getThreshold() {
        return classificationPolicy != null
                ? classificationPolicy.getAiThreshold()
                : DEFAULT_THRESHOLD;
    }

    public record LineSuspicion(int lineNumber, double score, String reason, String lineText,
                               String scoreSource) {
        public LineSuspicion(int lineNumber, double score, String reason, String lineText) {
            this(lineNumber, score, reason, lineText, "heuristic");
        }
    }

    private record ScoredLine(int lineNumber, double score, String reason,
                              String lineText, boolean blank, String source) {}

    private static final Pattern IDENT_PATTERN = Pattern.compile("\\b[a-zA-Z_]\\w*\\b");
    private static final Pattern CAMEL_PATTERN = Pattern.compile("[a-z][a-zA-Z0-9]*");
    private static final Pattern SNAKE_PATTERN = Pattern.compile("[a-z][a-z0-9_]*");
    private static final Pattern TYPE_PATTERN = Pattern.compile("\\b(int|double|float|char|boolean|long|short|byte|String|void|auto|var|let|const)\\b");
    private static final Pattern COMMENT_PATTERN = Pattern.compile("//.*|/\\*.*?\\*/|#.*", Pattern.DOTALL);
    private static final Pattern NUMBER_PATTERN = Pattern.compile("\\b\\d+(?:\\.\\d+)?\\b");
    private static final Pattern FUNCTION_SIGNATURE_PATTERN =
            Pattern.compile("\\b[a-zA-Z_]\\w*\\s+([a-zA-Z_]\\w*)\\s*\\(");

    /** Tap tu khoa duoc tao mot lan thay vi moi lan phan tich identifier. */
    private static final Set<String> KEYWORDS = Set.of(
            "if", "else", "for", "while", "do", "switch", "case", "break",
            "continue", "return", "int", "double", "float", "char", "boolean",
            "long", "short", "byte", "void", "class", "struct", "public",
            "private", "protected", "static", "final", "new", "null", "true",
            "false", "const", "auto", "var", "let");

    /**
     * Score each line of code for AI suspicion.
     */
    public List<LineSuspicion> detectSuspiciousLines(String code, String language) {
        return detectSuspiciousLines(code, language, getThreshold());
    }

    public List<LineSuspicion> detectSuspiciousLines(String code, String language, double threshold) {
        return detectSuspiciousLines(code, language, threshold, 0.0);
    }

    /** Phien ban co them xac suat AI cua ca file (file-level prior). */
    public List<LineSuspicion> detectSuspiciousLines(String code, String language, double threshold,
                                                     double fileAiProbability) {
        List<LineSuspicion> result = new ArrayList<>();
        if (code == null || code.isBlank()) return result;

        // Nguong do nguoi dung gui len co the nam ngoai [0,1]; clamp de tranh
        // truong hop threshold > 1 (khong bao gio co dong) hoac < 0 (moi dong).
        double safeThreshold = Double.isFinite(threshold)
                ? Math.max(0.0, Math.min(1.0, threshold))
                : DEFAULT_THRESHOLD;

        for (ScoredLine line : scoreAllLines(code, fileAiProbability)) {
            if (line.blank()) continue;
            if (line.score() >= safeThreshold) {
                result.add(new LineSuspicion(line.lineNumber(), round(line.score()),
                        line.reason(), line.lineText(), line.source()));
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
        // Xac suat cap file co the den tu DB/API; khong de NaN/Infinity hoac gia
        // tri ngoai [0,1] lan vao feature vector hay lam diem dong vuot nguong.
        double safeFileAiProbability = Double.isFinite(fileAiProbability)
                ? Math.max(0.0, Math.min(1.0, fileAiProbability)) : 0.0;
        List<LineFeatureExtractor.LabelledLine> lines =
                LineFeatureExtractor.extractFileWithNumbers(code, safeFileAiProbability);
        // Line-level model chi bat khi cau hinh bat va model da duoc train/kiem chung.
        boolean useModel = lineModelEnabled && lineModel != null && lineModel.isTrained();

        for (LineFeatureExtractor.LabelledLine line : lines) {
            String trimmed = line.text() == null ? "" : line.text().trim();
            if (line.blank()) {
                scored.add(new ScoredLine(line.lineNumber(), 0.0, "blank", trimmed, true, "blank"));
                continue;
            }

            HeuristicScore heuristic = heuristicScore(trimmed, line.text());
            double modelProbability = useModel
                    ? lineModel.predictAiProbability(modelFeatures(line)) : -1.0;

            double score;
            String reason;
            String source;
            if (modelProbability >= 0.0) {
                score = 0.7 * modelProbability + 0.3 * heuristic.score();
                reason = heuristic.reason().isEmpty()
                        ? String.format("ml=%.2f", modelProbability)
                        : String.format("ml=%.2f; %s", modelProbability, heuristic.reason());
                source = "model";
            } else {
                if (safeFileAiProbability > 0.0) {
                    score = 0.3 * safeFileAiProbability + 0.7 * heuristic.score();
                    reason = heuristic.reason().isEmpty()
                            ? String.format("file=%.2f", safeFileAiProbability)
                            : String.format("file=%.2f; %s", safeFileAiProbability, heuristic.reason());
                    source = "file+heuristic";
                } else {
                    score = heuristic.score();
                    reason = heuristic.reason().isEmpty() ? "heuristic" : heuristic.reason();
                    source = "heuristic";
                }
            }

            scored.add(new ScoredLine(line.lineNumber(), Math.min(1.0, score), reason, trimmed, false, source));
        }
        return scored;
    }

    /**
     * Vector dua vao line model.
     *
     * <p>Model line-level duoc train voi {@code fileAiProbability = 0} (nhan
     * theo ca file), nen khi predict cung phai dat feature nay ve 0 de tranh
     * train/serve skew. File prior van duoc dung trong nhanh heuristic.</p>
     */
    private double[] modelFeatures(LineFeatureExtractor.LabelledLine line) {
        double[] features = line.features();
        int filePriorIndex = LineFeatureExtractor.FEATURE_NAMES.length - 1;
        if (features != null && features.length > filePriorIndex) {
            // Mang feature duoc tao moi cho tung dong trong extractFileWithNumbers,
            // nen sua tai cho an toan va khong cap phat them.
            features[filePriorIndex] = 0.0;
        }
        return features;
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
        return lineModelEnabled && lineModel != null && lineModel.isTrained();
    }

    /** Nguon diem dong hien tai: "model" neu dung model, nguoc lai "heuristic". */
    public String scoreSource() {
        return isModelBased() ? "model" : "heuristic";
    }

    public String getScoreSource() {
        return scoreSource();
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

        // 8. Comment giai thich tung buoc (step-by-step)
        if (COMMENT_PATTERN.matcher(trimmed).find()) {
            if (trimmed.toLowerCase().matches(".*//\\s*(step\\s*\\d+|check if|initialize|increment|iterate|handle edge).*")) {
                score += 0.15;
                reasons.append("step-comment; ");
            }
            // 9. Comment dung ngu phap hoan hao (viet hoa dau cau + dau cham cuoi)
            if (trimmed.matches(".*//\\s*[A-Z][^.]*\\.\\s*")) {
                score += 0.10;
                reasons.append("grammar-comment; ");
            }
            // 10. Comment dang tieu de phan khu (=== / ---)
            if (trimmed.matches(".*//\\s*[=\\-]{3,}.*")) {
                score += 0.15;
                reasons.append("section-header; ");
            }
            // 11. Placeholder TODO
            if (trimmed.toLowerCase().contains("todo")) {
                score += 0.10;
                reasons.append("todo-placeholder; ");
            }
        }

        // 12. std::endl (AI thuong dung thay vi \\n)
        if (trimmed.contains("std::endl")) {
            score += 0.10;
            reasons.append("endl; ");
        }

        // 13. STL algorithm "sach giao khoa"
        if (trimmed.contains("std::find_if") || trimmed.contains("std::accumulate")
                || trimmed.contains("std::transform") || trimmed.contains("std::sort")
                || trimmed.contains("std::count_if")) {
            score += 0.10;
            reasons.append("stl-algo; ");
        }

        // 14. Kiem tra edge case ngay dau (empty/nullptr)
        if (trimmed.contains(".empty()") || trimmed.contains("== nullptr")
                || trimmed.contains("== NULL") || trimmed.contains("== null")) {
            score += 0.10;
            reasons.append("edge-check; ");
        }

        // 15. Ten bien/ham dai va mo ta (>= 15 ky tu identifier)
        Matcher longId = Pattern.compile("\\b[a-zA-Z_]\\w{14,}\\b").matcher(trimmed);
        if (longId.find()) {
            score += 0.10;
            reasons.append("long-identifier; ");
        }

        // 16. Lam dung unordered_map/unordered_set (tradeoff bo nho-lay-thoi gian)
        if (trimmed.contains("std::unordered_map") || trimmed.contains("std::unordered_set")) {
            score += 0.10;
            reasons.append("unordered-hash; ");
        }

        // 17. std::map (Big-O dep nhung constant factor cao)
        if (trimmed.contains("std::map")) {
            score += 0.05;
            reasons.append("std-map; ");
        }

        // 18. Comment phan tich do phuc tap (Time/Space Complexity)
        if (COMMENT_PATTERN.matcher(trimmed).find()) {
            String lower = trimmed.toLowerCase();
            if (lower.contains("time complexity") || lower.contains("space complexity")) {
                score += 0.15;
                reasons.append("complexity-comment; ");
            }
            if (lower.contains("auxiliary space") || lower.contains("recursion stack")) {
                score += 0.10;
                reasons.append("aux-space; ");
            }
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
        return KEYWORDS.contains(id.toLowerCase());
    }

    private double round(double v) {
        return Math.round(v * 100.0) / 100.0;
    }
}
