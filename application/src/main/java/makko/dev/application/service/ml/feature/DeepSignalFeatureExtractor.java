package makko.dev.application.service.ml.feature;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 6 dac trung NGHIEN CUU (de xuất trong báo cáo), trích xuất on-the-fly tu ma nguon C/C++.
 *
 * <p><b>Khong</b> nam trong {@code MlFeatureVectorBuilder.FEATURE_NAMES} (78 chieu),
 * khong ghi database, khong doi entity/schema, khong anh huong model hien tai.
 * Day la ung vien can dam giá bang ablation/train rieng truoc khi dua vao san pham.</p>
 *
 * <p>Toi uu: tat ca Pattern duoc bien dich san; mot luot quet cho comment/blocks;
 * gioi han kich thuoc code va so block tranh O(n^2) qua lon; moi gia tri deu finite [0,1].</p>
 */
public final class DeepSignalFeatureExtractor {

    public static final String[] FEATURE_NAMES = new String[] {
        "commentCodeRedundancy",
        "commentSemanticConsistency",
        "edgeCaseHandlingScore",
        "redundantExpressionRatio",
        "functionResponsibilityScore",
        "algorithmPatternConsistency"
    };

    public static final String[] FEATURE_DESCRIPTIONS = new String[] {
        "Ty le comment chi lap lai noi dung cau lenh ngay ben duoi (nguy co hoc nhầm dau hieu hinh thuc).",
        "Do tuong dong tu vua giua comment va cac dong code ke tiep (proxy tu vung, KHONG phai phan tich ngu nghia that).",
        "Diem xu ly truong hop bien: kiem tra dau vao, mang rong, NULL, chi so vuot gioi han tren moi ham.",
        "Ty le bieu thuc/cau lenh du thua (return ? true:false, == true, +0, *1, if-else return thanh vong).",
        "Muc do tap trung trach nhiem cua moi ham (it loai cong viec khac nhau trong mot ham thi cao hon).",
        "Do giong nhau cua cac pattern(token-shape) giua cac ham; cao khi cach trien khai lap lai on dinh."
    };

    private static final int MAX_CODE_CHARS = 100_000;
    private static final int MAX_BLOCKS = 80;

    private static final Pattern IDENT = Pattern.compile("[A-Za-z_][A-Za-z0-9_]*");
    private static final Pattern NUMBER = Pattern.compile("\\d+(?:\\.\\d+)?");

    private static final Set<String> STOPWORDS = Collections.unmodifiableSet(Set.of(
        "int", "long", "short", "float", "double", "char", "bool", "void", "auto", "const",
        "static", "return", "if", "else", "for", "while", "do", "switch", "case", "break",
        "continue", "class", "struct", "public", "private", "protected", "namespace", "using",
        "std", "vector", "map", "sort", "size_t", "null", "nullptr", "true", "false",
        "the", "and", "with", "this", "that", "from", "into", "each", "all", "not"
    ));

    private static final Pattern LOOP = Pattern.compile("\\b(?:for|while|do)\\s*\\(");
    private static final Pattern COND = Pattern.compile("\\b(?:if|else|switch|case)\\b");
    private static final Pattern IO = Pattern.compile("\\b(?:cin|cout|scanf|printf|getline|endl)\\b");
    private static final Pattern ALLOC = Pattern.compile("\\b(?:new|delete|malloc|calloc|free)\\b");
    private static final Pattern RET = Pattern.compile("\\breturn\\b");
    private static final Pattern STL = Pattern.compile("\\bstd::\\w+|\\b(?:push_back|size|begin|end)\\s*\\(");

    private static final Pattern[] EDGE_PATTERNS = new Pattern[] {
        Pattern.compile("\\b(?:n|size|len|count|length)\\s*(?:==|<=|<)\\s*0\\b"),
        Pattern.compile("\\.empty\\s*\\(\\s*\\)"),
        Pattern.compile("\\b(?:nullptr|NULL)\\b"),
        Pattern.compile("\\bif\\s*\\(\\s*!"),
        Pattern.compile("\\b(?:out.of.range|edge.case|boundary)\\b", Pattern.CASE_INSENSITIVE)
    };

    private static final Pattern[] REDUNDANT_PATTERNS = new Pattern[] {
        Pattern.compile("\\breturn\\s+[A-Za-z_]\\w*\\s*\\?\\s*(?:true|1)\\s*:\\s*(?:false|0)\\b"),
        Pattern.compile("==\\s*(?:true|false)\\b"),
        Pattern.compile("(?:\\+\\s*0|\\*\\s*1)\\b"),
        Pattern.compile("\\bif\\s*\\([^)]*\\)\\s*return\\s+true\\s*;\\s*else\\s+return\\s+false\\s*;")
    };

    private DeepSignalFeatureExtractor() {}

    /** Ket qua 6 dac trung, thu tu dung voi FEATURE_NAMES. */
    public static final class DeepSignals {
        public double commentCodeRedundancy;
        public double commentSemanticConsistency;
        public double edgeCaseHandlingScore;
        public double redundantExpressionRatio;
        public double functionResponsibilityScore;
        public double algorithmPatternConsistency;

        public double[] toArray() {
            return new double[] {
                commentCodeRedundancy, commentSemanticConsistency, edgeCaseHandlingScore,
                redundantExpressionRatio, functionResponsibilityScore, algorithmPatternConsistency
            };
        }

        public Map<String, Double> toMap() {
            Map<String, Double> m = new LinkedHashMap<>();
            double[] a = toArray();
            for (int i = 0; i < FEATURE_NAMES.length; i++) m.put(FEATURE_NAMES[i], a[i]);
            return m;
        }
    }

    /** Trich xuat 6 dac trung tu ma nguon; tra ve gia tri 0 neu code rong. */
    public static DeepSignals extract(String code) {
        DeepSignals out = new DeepSignals();
        if (code == null || code.isBlank()) return out;
        String src = code.length() > MAX_CODE_CHARS ? code.substring(0, MAX_CODE_CHARS) : code;

        String[] lines = src.split("\\r?\\n", -1);
        commentSignals(lines, out);
        List<String> blocks = functionBlocks(src);
        out.edgeCaseHandlingScore = edgeCaseScore(src, blocks.size());
        out.redundantExpressionRatio = redundancyScore(src);
        out.functionResponsibilityScore = responsibilityScore(blocks);
        out.algorithmPatternConsistency = patternConsistency(blocks);
        return out;
    }

    // ---- 1 & 2: comment ----

    private static void commentSignals(String[] lines, DeepSignals out) {
        double redundancySum = 0.0;
        double consistencySum = 0.0;
        int used = 0;
        for (int i = 0; i < lines.length; i++) {
            String line = lines[i];
            int marker = commentMarker(line);
            if (marker < 0) continue;
            String text = stripComment(line, marker);
            Set<String> c = tokens(text);
            if (c.isEmpty()) continue;

            StringBuilder followed = new StringBuilder();
            int taken = 0;
            for (int j = i + 1; j < lines.length && taken < 3; j++) {
                String next = lines[j];
                if (commentMarker(next) >= 0 && next.trim().startsWith("//")) continue;
                followed.append(next).append('\n');
                taken++;
            }
            Set<String> k = tokens(followed.toString());
            if (k.isEmpty()) continue;

            Set<String> inter = new HashSet<>(c);
            inter.retainAll(k);
            redundancySum += inter.size() / (double) c.size();
            Set<String> union = new HashSet<>(c);
            union.addAll(k);
            consistencySum += inter.size() / (double) union.size();
            used++;
        }
        if (used > 0) {
            out.commentCodeRedundancy = clip(redundancySum / used);
            out.commentSemanticConsistency = clip(consistencySum / used);
        }
    }

    private static int commentMarker(String line) {
        int slash = line.indexOf("//");
        int block = line.indexOf("/*");
        if (slash < 0) return block;
        if (block < 0) return slash;
        return Math.min(slash, block);
    }

    private static String stripComment(String line, int marker) {
        String s = line.substring(marker);
        s = s.replace("//", " ").replace("/*", " ").replace("*/", " ").replace("*", " ");
        return s;
    }

    // ---- 3: edge cases ----

    private static double edgeCaseScore(String src, int blockCount) {
        int hits = 0;
        for (Pattern p : EDGE_PATTERNS) hits += count(p, src);
        return clip(hits / (double) Math.max(1, blockCount));
    }

    // ---- 4: redundant expressions ----

    private static double redundancyScore(String src) {
        int redundant = 0;
        for (Pattern p : REDUNDANT_PATTERNS) redundant += count(p, src);
        long statements = 0;
        for (int i = 0; i < src.length(); i++) if (src.charAt(i) == ';') statements++;
        return clip(redundant / (double) Math.max(1, statements));
    }

    // ---- 5 & 6: functions ----

    private static List<String> functionBlocks(String src) {
        List<String> blocks = new ArrayList<>();
        int depth = 0;
        int start = -1;
        for (int i = 0; i < src.length(); i++) {
            char c = src.charAt(i);
            if (c == '{') {
                if (depth == 0) start = i;
                depth++;
            } else if (c == '}') {
                if (depth > 0) {
                    depth--;
                    if (depth == 0 && start >= 0 && blocks.size() < MAX_BLOCKS) {
                        blocks.add(src.substring(start, Math.min(i + 1, src.length())));
                        start = -1;
                    }
                }
            }
            if (blocks.size() >= MAX_BLOCKS) break;
        }
        return blocks;
    }

    private static double responsibilityScore(List<String> blocks) {
        if (blocks.isEmpty()) return 0.0;
        double sum = 0.0;
        for (String b : blocks) {
            int kinds = 0;
            if (LOOP.matcher(b).find()) kinds++;
            if (COND.matcher(b).find()) kinds++;
            if (IO.matcher(b).find()) kinds++;
            if (ALLOC.matcher(b).find()) kinds++;
            if (RET.matcher(b).find()) kinds++;
            if (STL.matcher(b).find()) kinds++;
            sum += 1.0 - (Math.max(1, kinds) - 1) / 5.0;
        }
        return clip(sum / blocks.size());
    }

    private static double patternConsistency(List<String> blocks) {
        if (blocks.size() < 2) return 0.0;
        List<Set<String>> shapes = new ArrayList<>(blocks.size());
        for (String b : blocks) shapes.add(shingles(shapeTokens(b), 3));
        double sum = 0.0;
        int pairs = 0;
        for (int i = 0; i < shapes.size() && pairs < 5_000; i++) {
            for (int j = i + 1; j < shapes.size() && pairs < 5_000; j++) {
                Set<String> inter = new HashSet<>(shapes.get(i));
                inter.retainAll(shapes.get(j));
                Set<String> union = new HashSet<>(shapes.get(i));
                union.addAll(shapes.get(j));
                if (!union.isEmpty()) sum += inter.size() / (double) union.size();
                pairs++;
            }
        }
        return pairs == 0 ? 0.0 : clip(sum / pairs);
    }

    /** Thay identifier bang V, so bang N, giu toan tu/tu khoa de so sanh pattern. */
    private static List<String> shapeTokens(String block) {
        List<String> out = new ArrayList<>();
        Matcher m = Pattern.compile("[A-Za-z_]\\w*|\\d+(?:\\.\\d+)?|[^\\s]").matcher(block);
        while (m.find()) {
            String t = m.group();
            if (Character.isLetter(t.charAt(0)) || t.charAt(0) == '_') {
                out.add(STOPWORDS.contains(t.toLowerCase()) ? t.toLowerCase() : "V");
            } else if (Character.isDigit(t.charAt(0))) {
                out.add("N");
            } else {
                out.add(t);
            }
        }
        return out;
    }

    private static Set<String> shingles(List<String> tokens, int k) {
        Set<String> out = new HashSet<>();
        for (int i = 0; i + k <= tokens.size(); i++) {
            StringBuilder sb = new StringBuilder();
            for (int j = 0; j < k; j++) sb.append(tokens.get(i + j)).append('\u0001');
            out.add(sb.toString());
        }
        if (out.isEmpty() && !tokens.isEmpty()) out.add(String.join("", tokens));
        return out;
    }

    // ---- helpers ----

    private static Set<String> tokens(String text) {
        Set<String> out = new HashSet<>();
        Matcher m = IDENT.matcher(text.toLowerCase());
        while (m.find()) {
            String t = m.group();
            if (t.length() > 2 && !STOPWORDS.contains(t)) out.add(t);
        }
        if (out.isEmpty()) {
            Matcher n = NUMBER.matcher(text);
            while (n.find()) out.add(n.group());
        }
        return out;
    }

    private static int count(Pattern p, String text) {
        int n = 0;
        Matcher m = p.matcher(text);
        while (m.find()) n++;
        return n;
    }

    private static double clip(double v) {
        if (Double.isNaN(v) || Double.isInfinite(v)) return 0.0;
        return Math.max(0.0, Math.min(1.0, v));
    }
}
