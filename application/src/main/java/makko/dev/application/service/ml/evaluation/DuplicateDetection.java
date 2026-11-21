package makko.dev.application.service.ml.evaluation;
import makko.dev.application.service.ml.evaluation.DuplicateDetection;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Phat hien trung lap ma nguon o ba muc (M1.2):
 * <ul>
 *   <li>Muc 1 - Trung tuyet doi: SHA-256 tren noi dung chuan hoa.</li>
 *   <li>Muc 2 - Trung sau chuan hoa ten bien: normalized token hash.</li>
 *   <li>Muc 3 - Ganh giong: Winnowing fingerprints + Jaccard similarity.</li>
 * </ul>
 *
 * <p>Khong truy cap database; chi lam viec voi chuoi ma nguon.</p>
 */
public final class DuplicateDetection {

    private static final Pattern IDENTIFIER = Pattern.compile("[A-Za-z_][A-Za-z0-9_]*");
    private static final Pattern TOKEN = Pattern.compile("[A-Za-z_][A-Za-z0-9_]*|\\d+|[+\\-*/%=&|<>!~^?:;,.()\\[\\]{}]");
    private static final Set<String> KEYWORDS = new HashSet<>(Arrays.asList(
            "int", "long", "short", "char", "float", "double", "void", "bool", "auto",
            "if", "else", "for", "while", "do", "switch", "case", "default", "break",
            "continue", "return", "class", "struct", "public", "private", "protected",
            "const", "static", "virtual", "template", "typename", "namespace", "using",
            "include", "define", "std", "cout", "cin", "endl", "new", "delete", "true",
            "false", "nullptr", "NULL", "main"));

    private DuplicateDetection() {}

    /** Muc 1: SHA-256 tren noi dung da chuan hoa (xuong dong, space cuoi dong). */
    public static String sha256Normalized(String code) {
        String normalized = (code == null) ? "" : code.replace("\r\n", "\n").replace("\r", "\n");
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] bytes = md.digest(normalized.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder(bytes.length * 2);
            for (byte b : bytes) sb.append(String.format("%02x", b));
            return sb.toString();
        } catch (Exception e) {
            return Integer.toHexString(normalized.hashCode());
        }
    }

    /** Chuan hoa ten bien: thay moi identifier khong phai keyword bang placeholder theo thu tu xuat hien. */
    public static String normalizeIdentifiers(String code) {
        if (code == null) return "";
        Map<String, String> mapping = new LinkedHashMap<>();
        int[] counter = new int[]{0};
        Matcher m = IDENTIFIER.matcher(code);
        StringBuilder sb = new StringBuilder();
        int last = 0;
        while (m.find()) {
            sb.append(code, last, m.start());
            String id = m.group();
            if (KEYWORDS.contains(id)) {
                sb.append(id);
            } else {
                String placeholder = mapping.computeIfAbsent(id, k -> "ID" + (counter[0]++));
                sb.append(placeholder);
            }
            last = m.end();
        }
        sb.append(code.substring(last));
        return sb.toString();
    }

    /** Muc 2: hash tren chuoi token sau khi chuan hoa ten bien. */
    public static String normalizedTokenHash(String code) {
        String normalized = normalizeIdentifiers(code == null ? "" : code);
        List<String> tokens = tokenize(normalized);
        String joined = String.join(" ", tokens);
        return sha256Normalized(joined);
    }

    /** Tokenize ma nguon thanh danh sach token. */
    public static List<String> tokenize(String code) {
        List<String> out = new ArrayList<>();
        if (code == null) return out;
        Matcher m = TOKEN.matcher(code);
        while (m.find()) out.add(m.group());
        return out;
    }

    /**
     * Muc 3a: Winnowing fingerprints. Tra ve tap cac hash (long) cua cac window k-gram.
     * Su dung window size = 4, k-gram size = 3 mac dinh.
     */
    public static Set<Long> winnowingFingerprints(String code, int k, int windowSize) {
        Set<Long> result = new LinkedHashSet<>();
        List<String> tokens = tokenize(code == null ? "" : code);
        if (tokens.size() < k) {
            // fallback: hash toan bo
            result.add(hashTokens(tokens));
            return result;
        }
        List<Long> hashes = new ArrayList<>();
        for (int i = 0; i + k <= tokens.size(); i++) {
            List<String> gram = tokens.subList(i, i + k);
            hashes.add(hashTokens(gram));
        }
        // sliding window, pick minimum in each window
        for (int i = 0; i + windowSize <= hashes.size(); i++) {
            long min = Long.MAX_VALUE;
            for (int j = i; j < i + windowSize; j++) {
                if (hashes.get(j) < min) min = hashes.get(j);
            }
            result.add(min);
        }
        if (result.isEmpty() && !hashes.isEmpty()) result.add(hashes.get(0));
        return result;
    }

    public static Set<Long> winnowingFingerprints(String code) {
        return winnowingFingerprints(code, 3, 4);
    }

    private static long hashTokens(List<String> tokens) {
        String joined = String.join(" ", tokens);
        return (long) joined.hashCode();
    }

    /** Muc 3b: Jaccard similarity giua hai tap fingerprint. */
    public static double jaccardSimilarity(Set<Long> a, Set<Long> b) {
        if (a == null || b == null || a.isEmpty() && b.isEmpty()) return 1.0;
        if (a.isEmpty() || b.isEmpty()) return 0.0;
        Set<Long> inter = new HashSet<>(a);
        inter.retainAll(b);
        Set<Long> union = new HashSet<>(a);
        union.addAll(b);
        return (double) inter.size() / union.size();
    }

    /** Jaccard tren token set (khong can winnowing). */
    public static double tokenJaccard(String codeA, String codeB) {
        Set<String> a = new HashSet<>(tokenize(codeA));
        Set<String> b = new HashSet<>(tokenize(codeB));
        return jaccardString(a, b);
    }

    private static double jaccardString(Set<String> a, Set<String> b) {
        if (a.isEmpty() && b.isEmpty()) return 1.0;
        if (a.isEmpty() || b.isEmpty()) return 0.0;
        Set<String> inter = new HashSet<>(a);
        inter.retainAll(b);
        Set<String> union = new HashSet<>(a);
        union.addAll(b);
        return (double) inter.size() / union.size();
    }

    /** Kiem tra ganh giong dua tren nguong Jaccard. */
    public static boolean isNearDuplicate(String codeA, String codeB, double threshold) {
        double sim = jaccardSimilarity(winnowingFingerprints(codeA), winnowingFingerprints(codeB));
        return sim >= threshold;
    }

    /** Phan loai muc trung lap giua hai mau code. */
    public enum DuplicateLevel { NONE, EXACT, NORMALIZED, NEAR }

    public static DuplicateLevel classify(String codeA, String codeB) {
        if (codeA == null || codeB == null) return DuplicateLevel.NONE;
        if (sha256Normalized(codeA).equals(sha256Normalized(codeB))) return DuplicateLevel.EXACT;
        if (normalizedTokenHash(codeA).equals(normalizedTokenHash(codeB))) return DuplicateLevel.NORMALIZED;
        if (isNearDuplicate(codeA, codeB, 0.8)) return DuplicateLevel.NEAR;
        return DuplicateLevel.NONE;
    }
}
