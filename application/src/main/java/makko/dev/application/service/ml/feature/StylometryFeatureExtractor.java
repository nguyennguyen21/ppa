package makko.dev.application.service.ml.feature;
import makko.dev.application.service.ml.evaluation.DuplicateDetection;
import makko.dev.application.service.ml.feature.StylometryFeatureExtractor;

import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Trich xuat dac trung Stylometry (M2.3) tu ma nguon C/C++.
 * Khong truy cap database; chi lam viec voi chuoi ma nguon.
 */
public final class StylometryFeatureExtractor {

    private static final Pattern IDENT = Pattern.compile("[A-Za-z_][A-Za-z0-9_]*");
    private static final Pattern OPERATOR = Pattern.compile("[+\\-*/%=&|<>!~^]");
    private static final Pattern COMMENT_LINE = Pattern.compile("//.*", Pattern.MULTILINE);
    private static final Pattern COMMENT_BLOCK = Pattern.compile("/\\*.*?\\*/", Pattern.DOTALL);

    public static final String[] FEATURE_NAMES = new String[] {
            "identifierEntropy", "namingPatternScore", "identifierLengthVariance",
            "commentLanguageScore", "tokenEntropy", "operatorDistributionEntropy",
            "statementDistributionScore", "formattingConsistency"
    };

    private StylometryFeatureExtractor() {}

    public static class StylometryFeatures {
        public double identifierEntropy = 0.0;
        public double namingPatternScore = 0.0;
        public double identifierLengthVariance = 0.0;
        public double commentLanguageScore = 0.0;
        public double tokenEntropy = 0.0;
        public double operatorDistributionEntropy = 0.0;
        public double statementDistributionScore = 0.0;
        public double formattingConsistency = 0.0;

        public double[] toArray() {
            return new double[] { identifierEntropy, namingPatternScore, identifierLengthVariance,
                    commentLanguageScore, tokenEntropy, operatorDistributionEntropy,
                    statementDistributionScore, formattingConsistency };
        }
    }

    public static StylometryFeatures extract(String code) {
        StylometryFeatures f = new StylometryFeatures();
        if (code == null || code.isEmpty()) return f;

        List<String> identifiers = new ArrayList<>();
        Matcher m = IDENT.matcher(code);
        while (m.find()) identifiers.add(m.group());

        // Identifier entropy (Shannon over identifier frequencies)
        f.identifierEntropy = shannonEntropy(countFrequencies(identifiers));

        // Naming pattern: ty le camelCase / snake_case / PascalCase
        int camel = 0, snake = 0, pascal = 0, total = 0;
        Set<String> uniqueIds = new LinkedHashSet<>(identifiers);
        for (String id : uniqueIds) {
            if (id.length() < 2) continue;
            total++;
            if (id.contains("_")) snake++;
            else if (Character.isUpperCase(id.charAt(0))) pascal++;
            else camel++;
        }
        f.namingPatternScore = total == 0 ? 0.0 : (double) (camel + pascal) / total;

        // Identifier length variance
        List<Integer> lengths = new ArrayList<>();
        for (String id : uniqueIds) lengths.add(id.length());
        f.identifierLengthVariance = variance(lengths);

        // Comment language score: ty le comment co ky tu non-ascii (tieng Viet) 
        String comments = extractComments(code);
        int nonAscii = 0;
        for (char c : comments.toCharArray()) if (c > 127) nonAscii++;
        f.commentLanguageScore = comments.isEmpty() ? 0.0 : (double) nonAscii / comments.length();

        // Token entropy
        List<String> tokens = DuplicateDetection.tokenize(code);
        f.tokenEntropy = shannonEntropy(countFrequencies(tokens));

        // Operator distribution entropy
        List<String> ops = new ArrayList<>();
        Matcher om = OPERATOR.matcher(code);
        while (om.find()) ops.add(om.group());
        f.operatorDistributionEntropy = shannonEntropy(countFrequencies(ops));

        // Statement distribution score: do bien thien so luong statement moi dong
        String[] lines = code.split("\n");
        List<Integer> stmtsPerLine = new ArrayList<>();
        for (String line : lines) {
            int c = countOccurrences(line, ";") + countOccurrences(line, "{") + countOccurrences(line, "}");
            stmtsPerLine.add(c);
        }
        f.statementDistributionScore = variance(stmtsPerLine);

        // Formatting consistency: do lech chuan cua indentation
        List<Integer> indents = new ArrayList<>();
        for (String line : lines) {
            if (line.trim().isEmpty()) continue;
            int sp = 0;
            while (sp < line.length() && (line.charAt(sp) == ' ' || line.charAt(sp) == '\t')) sp++;
            indents.add(sp);
        }
        f.formattingConsistency = variance(indents);

        return f;
    }

    private static String extractComments(String code) {
        StringBuilder sb = new StringBuilder();
        Matcher m = COMMENT_LINE.matcher(code);
        while (m.find()) sb.append(m.group()).append("\n");
        Matcher m2 = COMMENT_BLOCK.matcher(code);
        while (m2.find()) sb.append(m2.group()).append("\n");
        return sb.toString();
    }

    private static Map<String, Integer> countFrequencies(List<String> items) {
        Map<String, Integer> map = new HashMap<>();
        for (String s : items) map.merge(s, 1, Integer::sum);
        return map;
    }

    private static double shannonEntropy(Map<String, Integer> freq) {
        if (freq.isEmpty()) return 0.0;
        int total = 0;
        for (int v : freq.values()) total += v;
        if (total == 0) return 0.0;
        double entropy = 0.0;
        for (int v : freq.values()) {
            double p = (double) v / total;
            if (p > 0) entropy -= p * (Math.log(p) / Math.log(2));
        }
        return entropy;
    }

    private static double variance(List<Integer> values) {
        if (values.isEmpty()) return 0.0;
        double mean = 0.0;
        for (int v : values) mean += v;
        mean /= values.size();
        double sum = 0.0;
        for (int v : values) sum += (v - mean) * (v - mean);
        return sum / values.size();
    }

    private static int countOccurrences(String s, String sub) {
        int count = 0, idx = 0;
        while ((idx = s.indexOf(sub, idx)) != -1) { count++; idx += sub.length(); }
        return count;
    }
}
