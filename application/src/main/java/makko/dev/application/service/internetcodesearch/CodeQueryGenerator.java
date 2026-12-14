package makko.dev.application.service.internetcodesearch;

import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Sinh cac truy van tim kiem tu ma nguon sinh vien.
 * - exact: mot dong code dac trung (khong boc ngoac kep)
 * - token-based: cac identifier dai, de nhan dien
 * - semantic: ten thuat toan/cau truc
 *
 * <p>Code search cua GitHub/GitLab/StackExchange deu AND cac tu trong query,
 * nen query cang nhieu tu thi cang de tra ve rong. Vi vay chi gui it tu nhung
 * dac trung.</p>
 */
@Service
public class CodeQueryGenerator {

    private static final Pattern IDENT = Pattern.compile("[A-Za-z_][A-Za-z_0-9]{2,}");

    private static final Set<String> STOP = Set.of(
            "int", "void", "char", "float", "double", "bool", "auto", "return", "if", "else", "for", "while",
            "do", "switch", "case", "default", "break", "continue", "goto", "sizeof", "unsigned", "signed",
            "long", "short", "const", "static", "class", "struct", "union", "enum", "template", "typename",
            "public", "private", "protected", "virtual", "override", "final", "new", "delete", "this",
            "true", "false", "null", "nullptr", "include", "define", "ifdef", "endif", "pragma", "using",
            "namespace", "std", "main", "printf", "scanf", "cout", "cin", "endl", "string", "system",
            "println", "out", "vector", "queue", "stack", "node", "arr", "tmp", "len", "size", "idx",
            "index", "count", "value", "val", "result", "res", "temp"
    );

    public List<String> generate(String source, String language, String algorithmName, int maxQueries) {
        LinkedHashSet<String> out = new LinkedHashSet<>();
        String code = source == null ? "" : source;
        String lang = language == null ? "" : language.toLowerCase(Locale.ROOT);

        String exact = exactSnippet(code);
        if (exact != null) {
            out.add(exact);
        }

        String tokenQuery = tokenQuery(code, lang);
        if (tokenQuery != null) {
            out.add(tokenQuery);
        }

        String semantic = semanticQuery(code, algorithmName, lang);
        if (semantic != null) {
            out.add(semantic);
        }

        List<String> list = new ArrayList<>(out);
        if (maxQueries > 0 && list.size() > maxQueries) {
            return list.subList(0, maxQueries);
        }
        return list;
    }

    /**
     * Lay mot dong code dac trung nhat. Khong boc ngoac kep: GitHub code search
     * khong ho tro phrase search nen ngoac kep chi lam query sai.
     */
    private String exactSnippet(String code) {
        String best = null;
        int bestScore = 0;
        for (String raw : code.split("\\R")) {
            String line = raw.trim();
            if (line.length() < 20) continue;
            // comment khong giup tim code
            if (line.startsWith("//") || line.startsWith("/*") || line.startsWith("*") || line.startsWith("#")) continue;
            int score = line.length() + (line.matches(".*[=+\\-*/%<>&|(){}\\[\\]].*") ? 20 : 0);
            if (score > bestScore) {
                bestScore = score;
                best = line;
            }
        }
        if (best == null || bestScore < 45) return null;
        if (best.length() > 120) best = best.substring(0, 120);
        return best.replaceAll("\\s+", " ").trim();
    }

    private String tokenQuery(String code, String lang) {
        String ids = topIdentifiers(code, 4);
        if (ids == null) return null;
        StringBuilder q = new StringBuilder(ids);
        String lt = langToken(lang);
        if (!lt.isBlank()) q.append(" language:").append(lt);
        return q.toString();
    }

    private String semanticQuery(String code, String algorithmName, String lang) {
        List<String> parts = new ArrayList<>();
        if (algorithmName != null && !algorithmName.isBlank() && !"unknown".equalsIgnoreCase(algorithmName)) {
            parts.add(algorithmName.replace('_', ' '));
        }
        if (has(code, "sort")) parts.add("sort");
        if (has(code, "bfs") || has(code, "queue")) parts.add("bfs graph");
        if (has(code, "dfs") || has(code, "recurs")) parts.add("dfs recursion");
        if (has(code, "binary") && has(code, "search")) parts.add("binary search");
        if (has(code, "dijkstra") || has(code, "priority_queue")) parts.add("dijkstra");
        if (has(code, "dynamic") || has(code, "dp")) parts.add("dynamic programming");
        if (parts.isEmpty()) return null;
        StringBuilder q = new StringBuilder();
        for (int i = 0; i < parts.size() && i < 3; i++) {
            if (q.length() > 0) q.append(' ');
            q.append(parts.get(i));
        }
        String lt = langToken(lang);
        if (!lt.isBlank()) q.append(" language:").append(lt);
        return q.toString().trim();
    }

    /**
     * Identifier dai la dau hieu dac trung nhat khi khong biet do hiem cua ten;
     * tan suat chi dung de pha hoa.
     */
    private String topIdentifiers(String code, int n) {
        Matcher m = IDENT.matcher(code);
        Map<String, Integer> freq = new LinkedHashMap<>();
        while (m.find()) {
            String id = m.group();
            String low = id.toLowerCase(Locale.ROOT);
            if (STOP.contains(low)) continue;
            if (id.length() < 4 || id.length() > 24) continue;
            freq.put(id, freq.getOrDefault(id, 0) + 1);
        }
        if (freq.isEmpty()) return null;
        List<String> ids = new ArrayList<>(freq.keySet());
        ids.sort((a, b) -> a.length() != b.length()
                ? Integer.compare(b.length(), a.length())
                : Integer.compare(freq.get(b), freq.get(a)));
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < ids.size() && i < n; i++) {
            if (sb.length() > 0) sb.append(' ');
            sb.append(ids.get(i));
        }
        return sb.toString();
    }

    /** Khop theo tien to de bat ca sort/sorted/sorting, recurs/recursion. */
    private static boolean has(String code, String word) {
        return Pattern.compile("\\b" + Pattern.quote(word), Pattern.CASE_INSENSITIVE).matcher(code).find();
    }

    private String langToken(String lang) {
        if (lang == null) return "";
        String l = lang.toLowerCase(Locale.ROOT);
        if (l.contains("cpp") || l.contains("c++")) return "C++";
        if (l.equals("c")) return "C";
        if (l.contains("java")) return "Java";
        if (l.contains("python")) return "Python";
        return "";
    }
}
