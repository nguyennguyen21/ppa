package makko.dev.application.service.internetcodesearch;

import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Sinh cac truy van tim kiem tu ma nguon sinh vien.
 * - exact: doan ma dac trung (quoted)
 * - token-based: chuoi token/identifier da chuan hoa
 * - semantic: ten thuat toan/cau truc
 */
@Service
public class CodeQueryGenerator {

    private static final Pattern IDENT = Pattern.compile("[A-Za-z_][A-Za-z_0-9]{2,}");
    private static final Set<String> STOP = Set.of(
            "int","void","char","float","double","bool","auto","return","if","else","for","while","do","switch","case","break","continue",
            "class","struct","public","private","protected","static","const","include","stdio","iostream","std","main","printf","scanf",
            "cout","cin","using","namespace","new","delete","true","false","null","String","System","out","println"
    );

    public List<String> generate(String source, String language, String algorithmName, int maxQueries) {
        LinkedHashSet<String> out = new LinkedHashSet<>();
        String code = source == null ? "" : source;
        String lang = language == null ? "" : language.toLowerCase(Locale.ROOT);

        String exact = exactSnippet(code);
        if (exact != null) {
            out.add("\"" + exact + "\"");
        }

        String tokenQuery = tokenQuery(code, lang);
        if (tokenQuery != null) {
            out.add(tokenQuery);
        }

        String semantic = semanticQuery(code, algorithmName, lang);
        if (semantic != null) {
            out.add(semantic);
        }

        // fallback: top identifiers
        String ids = topIdentifiers(code, 6);
        if (ids != null) {
            out.add(ids + (lang.isBlank() ? "" : " language:" + langToken(lang)));
        }

        List<String> list = new ArrayList<>(out);
        if (maxQueries > 0 && list.size() > maxQueries) {
            return list.subList(0, maxQueries);
        }
        return list;
    }

    private String exactSnippet(String code) {
        String[] lines = code.split("\\R");
        StringBuilder best = new StringBuilder();
        int bestScore = 0;
        StringBuilder cur = new StringBuilder();
        int curScore = 0;
        for (String raw : lines) {
            String line = raw.trim();
            if (line.isEmpty() || line.startsWith("//") || line.startsWith("/*") || line.startsWith("*")) {
                if (curScore > bestScore) { bestScore = curScore; best = new StringBuilder(cur); }
                cur.setLength(0); curScore = 0;
                continue;
            }
            int score = line.length() + (line.matches(".*[=+\\-*/%<>&|(){}\\[\\]].*") ? 20 : 0);
            if (cur.length() > 0) cur.append(' ');
            cur.append(line.replaceAll("\\s+", " "));
            curScore += score;
            if (cur.length() > 160) {
                if (curScore > bestScore) { bestScore = curScore; best = new StringBuilder(cur); }
                cur.setLength(0); curScore = 0;
            }
        }
        if (curScore > bestScore) { best = cur; bestScore = curScore; }
        String s = best.toString().trim();
        if (bestScore < 60 || s.length() < 40) return null;
        if (s.length() > 180) s = s.substring(0, 180);
        // escape quotes for search query
        return s.replace("\"", "\\\"");
    }

    private String tokenQuery(String code, String lang) {
        String ids = topIdentifiers(code, 8);
        if (ids == null) return null;
        StringBuilder q = new StringBuilder(ids);
        if (lang.contains("cpp") || lang.contains("c++")) q.append(" language:C++");
        else if (lang.equals("c")) q.append(" language:C");
        else if (lang.contains("java")) q.append(" language:Java");
        return q.toString();
    }

    private String semanticQuery(String code, String algorithmName, String lang) {
        List<String> parts = new ArrayList<>();
        if (algorithmName != null && !algorithmName.isBlank() && !"unknown".equalsIgnoreCase(algorithmName)) {
            parts.add(algorithmName.replace('_', ' '));
        }
        String lower = code.toLowerCase(Locale.ROOT);
        if (lower.contains("sort")) parts.add("sort");
        if (lower.contains("bfs") || lower.contains("queue")) parts.add("bfs graph");
        if (lower.contains("dfs") || lower.contains("recurs")) parts.add("dfs recursion");
        if (lower.contains("binary") && lower.contains("search")) parts.add("binary search");
        if (lower.contains("dijkstra") || lower.contains("priority_queue")) parts.add("dijkstra");
        if (lower.contains("dynamic") || lower.contains("dp[")) parts.add("dynamic programming");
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

    private String topIdentifiers(String code, int n) {
        Matcher m = IDENT.matcher(code);
        java.util.Map<String, Integer> freq = new java.util.LinkedHashMap<>();
        while (m.find()) {
            String id = m.group();
            String low = id.toLowerCase(Locale.ROOT);
            if (STOP.contains(low)) continue;
            if (low.length() > 24) continue;
            freq.put(id, freq.getOrDefault(id, 0) + 1);
        }
        List<String> ids = new ArrayList<>(freq.keySet());
        ids.sort((a, b) -> Integer.compare(freq.get(b), freq.get(a)));
        if (ids.isEmpty()) return null;
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < ids.size() && i < n; i++) {
            if (sb.length() > 0) sb.append(' ');
            sb.append(ids.get(i));
        }
        return sb.toString();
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
