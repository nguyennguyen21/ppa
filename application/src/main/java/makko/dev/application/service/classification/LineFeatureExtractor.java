package makko.dev.application.service.classification;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Trich xuat dac trung cho tung dong code (line-level).
 *
 * <p>Khong dung tree-sitter. Cac dac trung tap trung vao phong cach trinh bay
 * va token: do dai dong, thut le, mat do comment, kieu ten, toan tu, magic
 * number, cau truc mo/dong ngoac. Vector nay duoc dung cho ca train va predict
 * nen thu tu feature phai on dinh.</p>
 */
public final class LineFeatureExtractor {

    public static final String[] FEATURE_NAMES = new String[] {
            "lineLengthNorm",
            "indentNorm",
            "indentMultipleOf4",
            "tokenCountNorm",
            "uniqueTokenRatio",
            "avgIdentifierLength",
            "camelCaseRatio",
            "snakeCaseRatio",
            "hasComment",
            "hasInlineComment",
            "hasTypeKeyword",
            "magicNumberCountNorm",
            "operatorDensity",
            "keywordDensity",
            "endsWithSemicolon",
            "endsWithBrace",
            "hasParentheses",
            "isCommentOnly",
            "isBlank",
            "relativePosition",
            "nestingDepthNorm",
            "returnOrControlKeyword",
            "hasStringLiteral",
            "hasFunctionCallLike",
            "identifierCountNorm",
            // context features (appended, backward compatible)
            "prevLineLengthNorm",
            "nextLineLengthNorm",
            "prevIndentNorm",
            "nextIndentNorm",
            "fileAiProbability"
    };

    private static final Pattern TOKEN_PATTERN = Pattern.compile(
            "\\b[A-Za-z_]\\w*\\b|\\b\\d+(?:\\.\\d+)?\\b|[+\\-*/%=<>!&|^~?:;,.(){}\\[\\]]");
    private static final Pattern IDENTIFIER_PATTERN = Pattern.compile("\\b[A-Za-z_]\\w*\\b");
    private static final Pattern CAMEL_PATTERN = Pattern.compile("^[a-z][a-zA-Z0-9]*$");
    private static final Pattern SNAKE_PATTERN = Pattern.compile("^[a-z][a-z0-9_]*$");
    private static final Pattern TYPE_PATTERN = Pattern.compile(
            "\\b(int|long|short|float|double|char|bool|boolean|String|string|auto|var|let|void|"
                    + "size_t|std::\\w+)\\b");
    private static final Pattern KEYWORD_PATTERN = Pattern.compile(
            "\\b(if|else|for|while|do|switch|case|break|continue|return|try|catch|throw|new|delete|"
                    + "class|struct|public|private|protected|static|const|final|def|import|from|"
                    + "namespace|using|template|typename)\\b");
    private static final Pattern MAGIC_NUMBER_PATTERN = Pattern.compile("(?<![\\w.])\\d+(?:\\.\\d+)?");
    private static final Pattern OPERATOR_PATTERN = Pattern.compile(
            "[+\\-*/%=<>!&|^~?:]");
    private static final Pattern STRING_LITERAL_PATTERN = Pattern.compile(
            "\"(?:\\\\.|[^\\\\\"])*\"|'(?:\\\\.|[^\\\\'])*'");
    private static final Pattern FUNCTION_CALL_PATTERN = Pattern.compile(
            "\\b[A-Za-z_]\\w*\\s*\\(");

    private static final Set<String> KEYWORDS = Set.of(
            "if", "else", "for", "while", "do", "switch", "case", "break", "continue",
            "return", "int", "long", "short", "float", "double", "char", "bool", "boolean",
            "string", "void", "auto", "var", "let", "class", "struct", "public", "private",
            "protected", "static", "const", "final", "def", "import", "from", "new", "delete",
            "namespace", "using", "template", "typename", "std", "true", "false", "null",
            "nullptr", "this", "super", "try", "catch", "throw");

    private LineFeatureExtractor() {}

    /** Trich xuat feature cho mot dong; {@code relativeIndex} nam trong [0,1]. */
    public static double[] extract(String line, double relativeIndex, int nestingDepth) {
        return extract(line, relativeIndex, nestingDepth, null, null, 0.0);
    }

    /** Trich xuat feature cho mot dong kem context dong truoc/sau. */
    public static double[] extract(String line, double relativeIndex, int nestingDepth,
                                  String prevLine, String nextLine) {
        return extract(line, relativeIndex, nestingDepth, prevLine, nextLine, 0.0);
    }

    /** Trich xuat feature day du, kem xac suat AI cua ca file (file-level prior). */
    public static double[] extract(String line, double relativeIndex, int nestingDepth,
                                  String prevLine, String nextLine, double fileAiProbability) {
        double[] f = new double[FEATURE_NAMES.length];
        if (line == null) {
            line = "";
        }
        String trimmed = line.trim();
        int rawLength = line.length();
        int indent = countIndent(line);

        f[0] = Math.log1p(rawLength);
        f[1] = Math.min(1.0, indent / 40.0);
        f[2] = (indent > 0 && indent % 4 == 0) ? 1.0 : 0.0;
        f[18] = trimmed.isEmpty() ? 1.0 : 0.0;

        if (trimmed.isEmpty()) {
            f[19] = relativeIndex;
            f[20] = Math.min(1.0, nestingDepth / 10.0);
            applyContextFeatures(f, prevLine, nextLine);
            f[29] = Math.max(0.0, Math.min(1.0, fileAiProbability));
            return f;
        }

        List<String> tokens = new ArrayList<>();
        Matcher tm = TOKEN_PATTERN.matcher(trimmed);
        while (tm.find()) tokens.add(tm.group());

        List<String> identifiers = new ArrayList<>();
        Matcher im = IDENTIFIER_PATTERN.matcher(trimmed);
        while (im.find()) {
            String id = im.group();
            if (!KEYWORDS.contains(id.toLowerCase())) identifiers.add(id);
        }

        int wordTokenCount = Math.max(1, tokens.size());
        Set<String> unique = new HashSet<>(tokens);

        f[3] = Math.log1p(tokens.size());
        f[4] = (double) unique.size() / wordTokenCount;
        f[5] = identifiers.isEmpty() ? 0.0
                : identifiers.stream().mapToInt(String::length).average().orElse(0.0) / 20.0;
        f[6] = identifiers.isEmpty() ? 0.0
                : (double) identifiers.stream().filter(s -> CAMEL_PATTERN.matcher(s).matches()).count()
                / identifiers.size();
        f[7] = identifiers.isEmpty() ? 0.0
                : (double) identifiers.stream()
                .filter(s -> s.indexOf('_') > 0 && SNAKE_PATTERN.matcher(s).matches()).count()
                / identifiers.size();
        f[8] = (trimmed.startsWith("//") || trimmed.startsWith("/*") || trimmed.startsWith("*")
                || trimmed.startsWith("#")) ? 1.0 : 0.0;
        f[9] = (!fEquals(f[8], 1.0) && (trimmed.contains("//") || trimmed.contains("/*"))) ? 1.0 : 0.0;
        f[10] = TYPE_PATTERN.matcher(trimmed).find() ? 1.0 : 0.0;

        int numeric = 0;
        int magic = 0;
        Matcher nm = MAGIC_NUMBER_PATTERN.matcher(trimmed);
        while (nm.find()) {
            numeric++;
            String v = nm.group();
            if (!v.equals("0") && !v.equals("1") && !v.equals("2")) magic++;
        }
        f[11] = Math.log1p(magic);
        f[12] = (double) countMatches(OPERATOR_PATTERN.matcher(trimmed)) / wordTokenCount;
        f[13] = (double) countMatches(KEYWORD_PATTERN.matcher(trimmed)) / wordTokenCount;
        f[14] = trimmed.endsWith(";") ? 1.0 : 0.0;
        f[15] = (trimmed.endsWith("{") || trimmed.endsWith("}")) ? 1.0 : 0.0;
        f[16] = (trimmed.contains("(") && trimmed.contains(")")) ? 1.0 : 0.0;
        f[17] = (trimmed.startsWith("//") || trimmed.startsWith("/*") || trimmed.startsWith("*")
                || trimmed.startsWith("#") || trimmed.startsWith("\"\"\"")) ? 1.0 : 0.0;
        f[19] = relativeIndex;
        f[20] = Math.min(1.0, nestingDepth / 10.0);
        f[21] = KEYWORD_PATTERN.matcher(trimmed).find() ? 1.0 : 0.0;
        f[22] = STRING_LITERAL_PATTERN.matcher(trimmed).find() ? 1.0 : 0.0;
        f[23] = FUNCTION_CALL_PATTERN.matcher(trimmed).find() ? 1.0 : 0.0;
        f[24] = Math.log1p(identifiers.size());

        applyContextFeatures(f, prevLine, nextLine);
        f[29] = Math.max(0.0, Math.min(1.0, fileAiProbability));
        return f;
    }

    /** Bo sung feature context (chi them, khong xoa logic cu). */
    private static void applyContextFeatures(double[] f, String prevLine, String nextLine) {
        int idx = 25;
        if (idx + 3 >= f.length) return;
        String p = prevLine == null ? "" : prevLine.trim();
        String n = nextLine == null ? "" : nextLine.trim();
        f[idx] = Math.log1p(p.length());
        f[idx + 1] = Math.log1p(n.length());
        f[idx + 2] = prevLine == null ? 0.0 : Math.min(1.0, countIndent(prevLine) / 40.0);
        f[idx + 3] = nextLine == null ? 0.0 : Math.min(1.0, countIndent(nextLine) / 40.0);
    }

    /** Tien xu ly ca file: tra ve feature cua tung dong (bo qua dong trong). */
    public static List<double[]> extractFile(String code) {
        return extractFile(code, 0.0);
    }

    /** Tien xu ly ca file kem xac suat AI cua ca file (file-level prior). */
    public static List<double[]> extractFile(String code, double fileAiProbability) {
        List<double[]> out = new ArrayList<>();
        if (code == null || code.isBlank()) {
            return out;
        }
        String[] lines = code.split("\\r?\\n", -1);
        int depth = 0;
        for (int i = 0; i < lines.length; i++) {
            String line = lines[i];
            String prev = i > 0 ? lines[i - 1] : null;
            String next = i + 1 < lines.length ? lines[i + 1] : null;
            double relative = lines.length <= 1 ? 0.0 : (double) i / (lines.length - 1);
            out.add(extract(line, relative, depth, prev, next, fileAiProbability));
            for (int c = 0; c < line.length(); c++) {
                char ch = line.charAt(c);
                if (ch == '{') depth++;
                else if (ch == '}') depth = Math.max(0, depth - 1);
            }
        }
        return out;
    }

    /** Tien xu ly kem so dong goc (1-based) de map ket qua du doan. */
    public static List<LabelledLine> extractFileWithNumbers(String code) {
        return extractFileWithNumbers(code, 0.0);
    }

    /** Tien xu ly kem so dong goc va xac suat AI cua ca file. */
    public static List<LabelledLine> extractFileWithNumbers(String code, double fileAiProbability) {
        List<LabelledLine> out = new ArrayList<>();
        if (code == null || code.isBlank()) {
            return out;
        }
        String[] lines = code.split("\\r?\\n", -1);
        int depth = 0;
        for (int i = 0; i < lines.length; i++) {
            double relative = lines.length <= 1 ? 0.0 : (double) i / (lines.length - 1);
            String line = lines[i];
            String prev = i > 0 ? lines[i - 1] : null;
            String next = i + 1 < lines.length ? lines[i + 1] : null;
            double[] features = extract(line, relative, depth, prev, next, fileAiProbability);
            out.add(new LabelledLine(i + 1, line, features, line.trim().isEmpty()));
            for (int c = 0; c < line.length(); c++) {
                char ch = line.charAt(c);
                if (ch == '{') depth++;
                else if (ch == '}') depth = Math.max(0, depth - 1);
            }
        }
        return out;
    }

    public record LabelledLine(int lineNumber, String text, double[] features, boolean blank) {}

    private static boolean fEquals(double a, double b) {
        return Math.abs(a - b) < 1e-9;
    }

    private static int countIndent(String line) {
        int count = 0;
        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (c == ' ') count++;
            else if (c == '\t') count += 4;
            else break;
        }
        return count;
    }

    private static int countMatches(Matcher matcher) {
        int count = 0;
        while (matcher.find()) count++;
        return count;
    }
}
