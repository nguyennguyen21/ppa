package makko.dev.application.service.ml.feature;
import makko.dev.application.service.ml.feature.CodeTransformer;

import java.util.*;
import java.util.regex.*;

/**
 * Bien doi ma nguon (M4.2) de danh gia tinh ben vung cua nhan dien AI.
 * Cung cap cac bien doi L1 (hinh thuc), L2 (bieu dien), L3 (cau truc).
 */
public final class CodeTransformer {

    private CodeTransformer() {}

    public enum Level { L1_FORMAL, L2_REPRESENTATION, L3_STRUCTURE }

    /** L1: doi ten bien theo thu tu xuat hien (a, b, c...). */
    public static String renameVariables(String code) {
        if (code == null) return null;
        Set<String> keywords = new HashSet<>(Arrays.asList(
                "int","long","double","float","char","void","if","else","for","while",
                "return","class","struct","public","private","const","static","std"));
        Map<String, String> map = new LinkedHashMap<>();
        int counter = 0;
        Matcher m = Pattern.compile("[A-Za-z_][A-Za-z0-9_]*").matcher(code);
        StringBuilder sb = new StringBuilder();
        int last = 0;
        while (m.find()) {
            sb.append(code, last, m.start());
            String id = m.group();
            if (keywords.contains(id)) {
                sb.append(id);
            } else {
                if (!map.containsKey(id)) map.put(id, "v" + (counter++));
                sb.append(map.get(id));
            }
            last = m.end();
        }
        sb.append(code.substring(last));
        return sb.toString();
    }

    /** L1: xoa comment. */
    public static String removeComments(String code) {
        if (code == null) return null;
        String s = code.replaceAll("//.*", "");
        s = s.replaceAll("/\\*.*?\\*/", "");
        return s;
    }

    /** L1: chuan hoa dinh dang (indent 4 spaces, xoa space cuoi dong). */
    public static String normalizeFormatting(String code) {
        if (code == null) return null;
        String[] lines = code.split("\n", -1);
        StringBuilder sb = new StringBuilder();
        for (String line : lines) {
            String trimmed = line.stripTrailing();
            sb.append(trimmed).append("\n");
        }
        return sb.toString().stripTrailing();
    }

    /** L2: thay for bang while (don gian). */
    public static String forToWhile(String code) {
        if (code == null) return null;
        // Heuristic: for (init; cond; incr) { body } -> init; while (cond) { body; incr; }
        return code; // placeholder: khong tu dong bien doi phuc tap
    }

    /** L1: thay doi ten ham (main -> run). */
    public static String renameFunction(String code, String oldName, String newName) {
        if (code == null) return null;
        return code.replaceAll("\\b" + Pattern.quote(oldName) + "\\b", newName);
    }

    /** Ap dung mot tap bien doi theo muc. */
    public static String transform(String code, Level level) {
        if (code == null) return null;
        String out = code;
        switch (level) {
            case L1_FORMAL -> {
                out = removeComments(out);
                out = renameVariables(out);
                out = normalizeFormatting(out);
            }
            case L2_REPRESENTATION -> {
                out = forToWhile(out);
            }
            case L3_STRUCTURE -> {
                // placeholder
            }
        }
        return out;
    }

    /** Tinh ty le mau giu nguyen nhan sau bien doi (stability). */
    public static double stability(List<String> originalLabels, List<String> transformedLabels) {
        if (originalLabels == null || transformedLabels == null
                || originalLabels.size() != transformedLabels.size() || originalLabels.isEmpty()) {
            return 0.0;
        }
        int same = 0;
        for (int i = 0; i < originalLabels.size(); i++) {
            if (Objects.equals(originalLabels.get(i), transformedLabels.get(i))) same++;
        }
        return (double) same / originalLabels.size();
    }
}
