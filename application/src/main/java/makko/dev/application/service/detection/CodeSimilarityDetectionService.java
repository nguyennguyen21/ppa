package makko.dev.application.service.detection;

import makko.dev.application.service.lexer.CodeLexerService;
import makko.dev.domain.entity.CodeSnippet;
import makko.dev.domain.entity.CodeSnippetToken;
import makko.dev.domain.entity.TfidfVector; // THÊM
import makko.dev.domain.repository.TfidfVectorRepository; // THÊM
import org.springframework.stereotype.Service;

import java.math.BigDecimal; // THÊM
import java.math.RoundingMode; // THÊM
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDateTime; // THÊM
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class CodeSimilarityDetectionService {

    private final CodeLexerService codeLexerService;
    private final TfidfVectorRepository tfidfVectorRepository; // THÊM

    @org.springframework.beans.factory.annotation.Value("${plagiarism.stopwords.default:}")
    private String defaultStopWords;
    @org.springframework.beans.factory.annotation.Value("${plagiarism.stopwords.c:}")
    private String cStopWords;
    @org.springframework.beans.factory.annotation.Value("${plagiarism.stopwords.cpp:}")
    private String cppStopWords;
    @org.springframework.beans.factory.annotation.Value("${plagiarism.stopwords.java:}")
    private String javaStopWords;
    @org.springframework.beans.factory.annotation.Value("${plagiarism.stopwords.python:}")
    private String pythonStopWords;

    // Injection dependency để sử dụng CLexerParse đã có trong dự án
    public CodeSimilarityDetectionService(CodeLexerService codeLexerService, TfidfVectorRepository tfidfVectorRepository) { // THÊM
        this.codeLexerService = codeLexerService;
        this.tfidfVectorRepository = tfidfVectorRepository; // THÊM
    }

    /**
     * Load stop words theo language từ config (plagiarism.stopwords.*).
     * Fallback về STOP_WORDS hardcoded nếu config trống.
     */
    private Set<String> getStopWords(String language) {
        String raw = null;
        if (language != null) {
            String lang = language.toLowerCase();
            if (lang.contains("java")) raw = javaStopWords;
            else if (lang.contains("python") || lang.contains("py")) raw = pythonStopWords;
            else if (lang.contains("cpp") || lang.contains("c++")) raw = cppStopWords;
            else if (lang.contains("c")) raw = cStopWords;
        }
        if (raw == null || raw.isBlank()) raw = defaultStopWords;
        if (raw == null || raw.isBlank()) return STOP_WORDS;
        Set<String> result = new HashSet<>();
        for (String w : raw.split(",")) {
            String t = w.trim().toLowerCase();
            if (!t.isEmpty()) result.add(t);
        }
        return result.isEmpty() ? STOP_WORDS : result;
    }

    private static final Set<String> STOP_WORDS = Set.of(
            "int", "void", "char", "float", "double", "bool", "auto",
            "include", "define", "pragma", "using", "namespace", "std"
    );

    /**
     * Đối tượng trung gian lưu trữ dữ liệu đã được token hóa.
     * Giúp loại bỏ hoàn toàn việc phụ thuộc vào hashCode()/equals() của CodeSnippet.
     */
    private record SnippetData(String id, List<String> tokens) {}

    /**
     * Record lưu trữ điểm thô (raw score).
     * LƯU Ý: aggregatedScore là trung bình cộng heuristic của 6 chỉ số.
     * Ngưỡng 0.05 hiện tại chỉ dùng để lọc nhiễu cơ bản, chưa được chứng minh bằng thực nghiệm.
     * Cần hiệu chỉnh trọng số (weighted average) và ngưỡng dựa trên tập dữ liệu có nhãn (Precision, Recall, F1).
     */
    public record PlagiarismResult(
            String snippetId,
            Double ngramCosineScore,
            Double bigramCosineScore,
            Double diceScore,
            Double osaScore,
            Double tfidfScore,
            Double wordFrequencyScore,
            Double aggregatedScore,
            String description
    ) {}

    public List<PlagiarismResult> detectPlagiarism(String targetCode, List<CodeSnippet> referenceSnippets) {
        if (targetCode == null || targetCode.isBlank() || referenceSnippets == null) {
            return new ArrayList<>();
        }

        // BƯỚC 1 & 2: Chuẩn hóa định danh và xử lý đầu vào an toàn
        List<SnippetData> validSnippets = new ArrayList<>();
        Set<String> seenIds = new HashSet<>();
        Map<String, CodeSnippet> snippetEntityMap = new HashMap<>(); // THÊM: Lưu lại entity gốc để map khi save DB

        for (CodeSnippet snippet : referenceSnippets) {
            if (snippet == null) continue;

            String id = getStableId(snippet);

            // Ngăn chặn ghi đè do trùng ID ngay từ đầu
            if (!seenIds.add(id)) {
                throw new IllegalArgumentException("Duplicate snippet ID detected: '" + id +
                        "'. Reference list must contain uniquely identifiable snippets.");
            }

            snippetEntityMap.put(id, snippet); // THÊM

            // Sử dụng CLexer để trích xuất token chính xác
            List<String> tokens = extractTokens(snippet.getRawContent());

            // Bỏ qua mã nguồn rỗng sau khi tiền xử lý/token hóa
            if (tokens.isEmpty()) {
                continue;
            }

            validSnippets.add(new SnippetData(id, tokens));
        }

        if (validSnippets.isEmpty()) {
            return new ArrayList<>();
        }

        List<String> targetTokens = extractTokens(targetCode);

        // Bỏ qua nếu mã nguồn đích rỗng sau khi xử lý
        if (targetTokens.isEmpty()) {
            return new ArrayList<>();
        }

        // Tính toán TF-IDF corpus
        int totalDocs = validSnippets.size() + 1;
        Map<String, Integer> documentFrequency = new HashMap<>();
        List<Set<String>> allUniqueTerms = new ArrayList<>();

        // SỬA LỖI: Đếm documentFrequency theo số tài liệu chứa token (sử dụng Set)
        for (SnippetData snippet : validSnippets) {
            Set<String> uniqueTermsInDoc = new HashSet<>(snippet.tokens());
            allUniqueTerms.add(uniqueTermsInDoc);
            for (String term : uniqueTermsInDoc) {
                documentFrequency.put(term, documentFrequency.getOrDefault(term, 0) + 1);
            }
        }

        Set<String> targetUniqueTerms = new HashSet<>(targetTokens);
        allUniqueTerms.add(targetUniqueTerms);
        for (String term : targetUniqueTerms) {
            documentFrequency.put(term, documentFrequency.getOrDefault(term, 0) + 1);
        }

        // Tối ưu: Truyền trực tiếp List<String> tokens thay vì nối chuỗi rồi split
        Map<String, Double> targetTfIdf = calculateTfIdfVector(targetTokens, targetUniqueTerms, documentFrequency, totalDocs);

        Map<String, Map<String, Double>> precomputedRefTfIdf = new HashMap<>();
        for (int i = 0; i < validSnippets.size(); i++) {
            SnippetData snippet = validSnippets.get(i);
            precomputedRefTfIdf.put(snippet.id(), calculateTfIdfVector(snippet.tokens(), allUniqueTerms.get(i), documentFrequency, totalDocs));
        }

        // === THÊM: LƯU TF-IDF VÀO DATABASE ===
        List<TfidfVector> vectorsToSave = new ArrayList<>();
        LocalDateTime now = LocalDateTime.now();
        for (int i = 0; i < validSnippets.size(); i++) {
            SnippetData snippetData = validSnippets.get(i);
            CodeSnippet originalSnippet = snippetEntityMap.get(snippetData.id());

            // Xóa dữ liệu cũ của snippet này để tránh trùng lặp (Idempotency)
            if (originalSnippet != null && originalSnippet.getCodeId() != null) {
                tfidfVectorRepository.deleteByCodeSnippetId(originalSnippet.getCodeId());
            }

            if (originalSnippet != null) {
                Map<String, Double> tfIdfMap = precomputedRefTfIdf.get(snippetData.id());
                Map<String, Integer> tfMap = getTermFrequency(snippetData.tokens());

                for (Map.Entry<String, Double> entry : tfIdfMap.entrySet()) {
                    String term = entry.getKey();
                    double tfidfScore = entry.getValue();
                    int termFreq = tfMap.getOrDefault(term, 0);
                    int docFreq = documentFrequency.getOrDefault(term, 1);

                    double tfValue = (termFreq == 0) ? 0.0 : 1.0 + Math.log(termFreq);
                    double idfValue = Math.log((double) (totalDocs + 1) / (docFreq + 1)) + 1.0;

                    TfidfVector vector = new TfidfVector();
                    vector.setCodeSnippet(originalSnippet);
                    vector.setTerm(term);
                    vector.setTf(BigDecimal.valueOf(tfValue).setScale(4, RoundingMode.HALF_UP));
                    vector.setIdf(BigDecimal.valueOf(idfValue).setScale(4, RoundingMode.HALF_UP));
                    vector.setTfidfScore(BigDecimal.valueOf(tfidfScore).setScale(4, RoundingMode.HALF_UP));
                    vector.setDocumentFrequency(docFreq);
                    vector.setTotalDocuments(totalDocs);
                    vector.setTermType("TOKEN");
                    vector.setCreatedAt(now);

                    vectorsToSave.add(vector);
                }
            }
        }
        // Batch Insert vào Database
        if (!vectorsToSave.isEmpty()) {
            tfidfVectorRepository.saveAll(vectorsToSave);
        }
        // === KẾT THÚC PHẦN THÊM ===

        // Bộ lọc ứng viên
        // Determine language for stop-word selection
        String language = null;
        for (CodeSnippet s : referenceSnippets) {
            if (s != null && s.getLanguage() != null && !s.getLanguage().isBlank()) {
                language = s.getLanguage();
                break;
            }
        }
        Set<String> stopWords = getStopWords(language);
        Set<String> candidateIds = getInitialNgramCandidates(targetTokens, validSnippets, stopWords);

        Map<String, Map<String, Double>> snippetMetrics = new HashMap<>();
        for (SnippetData ref : validSnippets) {
            if (!candidateIds.contains(ref.id())) {
                continue;
            }

            Map<String, Double> metrics = new HashMap<>();
            metrics.putAll(calculateNgramSimilarities(targetTokens, ref.tokens()));
            metrics.putAll(calculateOsaSimilarity(targetTokens, ref.tokens()));

            Map<String, Double> refTfIdf = precomputedRefTfIdf.get(ref.id());
            if (refTfIdf != null) {
                double tfidfCosineSim = calculateVectorCosineSimilarity(targetTfIdf, refTfIdf);
                metrics.put("TfIdfCosineSim", tfidfCosineSim);
            } else {
                metrics.put("TfIdfCosineSim", 0.0);
            }

            metrics.putAll(calculateWordFrequencySimilarity(targetTokens, ref.tokens()));
            snippetMetrics.put(ref.id(), metrics);
        }

        List<PlagiarismResult> finalResults = new ArrayList<>();
        for (Map.Entry<String, Map<String, Double>> entry : snippetMetrics.entrySet()) {
            String refId = entry.getKey();
            Map<String, Double> metrics = entry.getValue();

            double ngramCos = metrics.getOrDefault("NgramCosineSim", 0.0);
            double bigramCos = metrics.getOrDefault("BigramCosineSim", 0.0);
            double dice = metrics.getOrDefault("NgramDiceSim", 0.0);
            double osa = metrics.getOrDefault("OsaSimilarity", 0.0);
            double tfidf = metrics.getOrDefault("TfIdfCosineSim", 0.0);
            double wf = metrics.getOrDefault("WordFrequencyHistogram", 0.0);

            double aggregatedScore = (ngramCos + bigramCos + dice + osa + tfidf + wf) / 6.0;

            if (aggregatedScore > 0.05) {
                finalResults.add(new PlagiarismResult(
                        refId, ngramCos, bigramCos, dice, osa, tfidf, wf, aggregatedScore,
                        "Composite Similarity Score (Heuristic unweighted average. Requires empirical tuning)."
                ));
            }
        }

        finalResults.sort((a, b) -> Double.compare(b.aggregatedScore(), a.aggregatedScore()));
        return finalResults;
    }

    /**
     * Sử dụng CLexerParse để trích xuất token một cách chính xác và an toàn.
     * - Lexer tự động bỏ qua comment (đơn dòng, đa dòng) và preprocessor directive.
     * - Các token được trả về rời rạc, đảm bảo không bị dính vào nhau (thay thế hoàn toàn việc dùng Regex thủ công).
     * - Chuẩn hóa nội dung string/char literal thành token đại diện để tránh nhiễu.
     */
    private List<String> extractTokens(String code) {
        List<String> tokens = new ArrayList<>();
        if (code == null || code.isBlank()) return tokens;

        List<CodeSnippetToken> lexerTokens = codeLexerService.tokenize(code);
        for (CodeSnippetToken token : lexerTokens) {
            String type = token.getTokenType();

            // Bỏ qua token kết thúc file
            if ("TOKEN_EOF".equals(type)) {
                continue;
            }

            // Chuẩn hóa literal để tránh nhiễu từ nội dung chuỗi
            if ("STRING_LITERAL".equals(type) || "CHAR_LITERAL".equals(type)) {
                tokens.add(type);
            } else {
                // Giữ nguyên dữ liệu gốc cho identifier, số, và toán tử
                tokens.add(token.getTokenData());
            }
        }
        return tokens;
    }

    /**
     * Tạo ID ổn định và duy nhất cho mỗi lần chạy.
     * Ưu tiên codeId. Nếu không có, kết hợp SHA-256 nội dung và System.identityHashCode
     * để đảm bảo ID ổn định cho instance object đó trong suốt quá trình chạy,
     * ngăn chặn ghi đè nhưng vẫn phân biệt được các object khác nhau có cùng nội dung.
     */
    private String getStableId(CodeSnippet snippet) {
        if (snippet.getCodeId() != null && !snippet.getCodeId().toString().isBlank()) {
            return snippet.getCodeId().toString();
        }

        String content = snippet.getRawContent();
        if (content == null) content = "";

        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] hash = md.digest(content.getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder();
            for (byte b : hash) {
                String h = Integer.toHexString(0xff & b);
                if (h.length() == 1) hex.append('0');
                hex.append(h);
            }
            return "REF_NOID_" + hex.substring(0, 12) + "_" + System.identityHashCode(snippet);
        } catch (NoSuchAlgorithmException e) {
            return "REF_ERR_" + System.identityHashCode(snippet);
        }
    }

    private Set<String> getInitialNgramCandidates(List<String> targetTokens, List<SnippetData> references, Set<String> stopWordsParam) {
        final Set<String> stopWords = (stopWordsParam == null) ? STOP_WORDS : stopWordsParam;
        Set<String> candidates = new HashSet<>();

        Set<String> structuralTargetTokens = targetTokens.stream()
                .filter(t -> t.matches("[{}();,]"))
                .collect(Collectors.toSet());

        Set<String> significantTargetTokens = targetTokens.stream()
                .filter(t -> !stopWords.contains(t.toLowerCase()))
                .filter(t -> !t.matches("[{}();,]"))
                .collect(Collectors.toSet());

        if (significantTargetTokens.isEmpty() && structuralTargetTokens.isEmpty()) {
            return references.stream().map(SnippetData::id).collect(Collectors.toSet());
        }

        for (SnippetData ref : references) {
            Set<String> structuralRefTokens = ref.tokens().stream()
                    .filter(t -> t.matches("[{}();,]"))
                    .collect(Collectors.toSet());

            Set<String> significantRefTokens = ref.tokens().stream()
                    .filter(t -> !stopWords.contains(t.toLowerCase()))
                    .filter(t -> !t.matches("[{}();,]"))
                    .collect(Collectors.toSet());

            Set<String> sigIntersection = new HashSet<>(significantTargetTokens);
            sigIntersection.retainAll(significantRefTokens);

            Set<String> structIntersection = new HashSet<>(structuralTargetTokens);
            structIntersection.retainAll(structuralRefTokens);

            int sigUnionSize = significantTargetTokens.size() + significantRefTokens.size() - sigIntersection.size();
            double sigJaccard = sigUnionSize == 0 ? 0.0 : (double) sigIntersection.size() / sigUnionSize;

            int structUnionSize = structuralTargetTokens.size() + structuralRefTokens.size() - structIntersection.size();
            double structJaccard = structUnionSize == 0 ? 0.0 : (double) structIntersection.size() / structUnionSize;

            if (sigIntersection.size() >= 1 || sigJaccard >= 0.10 || structJaccard >= 0.30) {
                candidates.add(ref.id());
            }
        }
        return candidates;
    }

    private Map<String, Double> calculateNgramSimilarities(List<String> targetTokens, List<String> refTokens) {
        Map<String, Double> results = new HashMap<>();

        double cosineSim = calculateCosineSimilarity(getTermFrequency(targetTokens), getTermFrequency(refTokens));
        results.put("NgramCosineSim", cosineSim);

        double diceSim = calculateDiceSimilarity(new HashSet<>(targetTokens), new HashSet<>(refTokens));
        results.put("NgramDiceSim", diceSim);

        List<String> targetBigrams = getBigramTokens(targetTokens);
        List<String> refBigrams = getBigramTokens(refTokens);
        double bigramCosineSim = calculateCosineSimilarity(getTermFrequency(targetBigrams), getTermFrequency(refBigrams));
        results.put("BigramCosineSim", bigramCosineSim);

        return results;
    }

    private List<String> getBigramTokens(List<String> tokens) {
        List<String> bigrams = new ArrayList<>();
        for (int i = 0; i < tokens.size() - 1; i++) {
            bigrams.add(tokens.get(i) + " " + tokens.get(i + 1));
        }
        return bigrams;
    }

    private Map<String, Integer> getTermFrequency(List<String> tokens) {
        Map<String, Integer> tf = new HashMap<>();
        for (String token : tokens) {
            tf.put(token, tf.getOrDefault(token, 0) + 1);
        }
        return tf;
    }

    private double calculateCosineSimilarity(Map<String, Integer> vec1, Map<String, Integer> vec2) {
        Set<String> allWords = new HashSet<>();
        allWords.addAll(vec1.keySet());
        allWords.addAll(vec2.keySet());

        double dotProduct = 0.0, norm1 = 0.0, norm2 = 0.0;
        for (String word : allWords) {
            int v1 = vec1.getOrDefault(word, 0);
            int v2 = vec2.getOrDefault(word, 0);
            // cast to double before multiply to avoid int overflow on large token counts
            dotProduct += ((double) v1 * v2);
            norm1 += ((double) v1 * v1);
            norm2 += ((double) v2 * v2);
        }

        if (norm1 == 0.0 || norm2 == 0.0) return 0.0;
        return dotProduct / (Math.sqrt(norm1) * Math.sqrt(norm2));
    }

    private double calculateDiceSimilarity(Set<String> set1, Set<String> set2) {
        boolean empty1 = set1 == null || set1.isEmpty();
        boolean empty2 = set2 == null || set2.isEmpty();

        if (empty1 && empty2) return 0.0;
        if (empty1 || empty2) return 0.0;

        Set<String> intersection = new HashSet<>(set1);
        intersection.retainAll(set2);
        return (2.0 * intersection.size()) / (set1.size() + set2.size());
    }

    /**
     * Optimal String Alignment (OSA) Distance trên chuỗi token.
     * ĐÃ TỐI ƯU BỘ NHỚ: Sử dụng 3 mảng 1 chiều, giảm độ phức tạp không gian từ O(N*M) xuống O(min(N,M)).
     */
    private Map<String, Double> calculateOsaSimilarity(List<String> s1, List<String> s2) {
        Map<String, Double> results = new HashMap<>();

        if (s1.isEmpty() && s2.isEmpty()) {
            results.put("OsaSimilarity", 1.0);
            return results;
        }
        if (s1.isEmpty() || s2.isEmpty()) {
            results.put("OsaSimilarity", 0.0);
            return results;
        }

        if (s1.size() > s2.size()) {
            List<String> temp = s1; s1 = s2; s2 = temp;
        }

        int n = s1.size();
        int m = s2.size();

        int[] d0 = new int[n + 1];
        int[] d1 = new int[n + 1];
        int[] d2 = new int[n + 1];

        for (int i = 0; i <= n; i++) d0[i] = i;

        for (int j = 1; j <= m; j++) {
            int[] temp = d2;
            d2 = d1;
            d1 = d0;
            d0 = temp;

            d0[0] = j;
            for (int i = 1; i <= n; i++) {
                int cost = s1.get(i - 1).equals(s2.get(j - 1)) ? 0 : 1;
                d0[i] = Math.min(Math.min(d1[i] + 1, d0[i - 1] + 1), d1[i - 1] + cost);

                if (i > 1 && j > 1 && s1.get(i - 1).equals(s2.get(j - 2)) && s1.get(i - 2).equals(s2.get(j - 1))) {
                    d0[i] = Math.min(d0[i], d2[i - 2] + 1);
                }
            }
        }

        int distance = d0[n];
        int maxLength = Math.max(n, m);
        double similarityScore = 1.0 - ((double) distance / maxLength);

        results.put("OsaSimilarity", Math.max(0.0, Math.min(1.0, similarityScore)));
        return results;
    }

    private double calculateVectorCosineSimilarity(Map<String, Double> vec1, Map<String, Double> vec2) {
        Set<String> allTerms = new HashSet<>();
        allTerms.addAll(vec1.keySet());
        allTerms.addAll(vec2.keySet());

        double dotProduct = 0.0, norm1 = 0.0, norm2 = 0.0;
        for (String term : allTerms) {
            double v1 = vec1.getOrDefault(term, 0.0);
            double v2 = vec2.getOrDefault(term, 0.0);
            dotProduct += (v1 * v2);
            norm1 += (v1 * v1);
            norm2 += (v2 * v2);
        }
        if (norm1 == 0.0 || norm2 == 0.0) return 0.0;
        return dotProduct / (Math.sqrt(norm1) * Math.sqrt(norm2));
    }

    /**
     * TỐI ƯU: Nhận trực tiếp List<String> tokens để tránh việc nối chuỗi rồi split lại bằng Regex.
     */
    private Map<String, Double> calculateTfIdfVector(List<String> tokens, Set<String> uniqueTerms, Map<String, Integer> df, int totalDocs) {
        if (tokens == null || tokens.isEmpty()) return new HashMap<>();

        Map<String, Integer> tf = getTermFrequency(tokens);
        Map<String, Double> tfIdf = new HashMap<>();

        for (String term : uniqueTerms) {
            int termFreq = tf.getOrDefault(term, 0);
            if (termFreq == 0) continue;

            int docFreq = df.getOrDefault(term, 1);
            double sublinearTf = 1.0 + Math.log(termFreq);
            double idf = Math.log((double) (totalDocs + 1) / (docFreq + 1)) + 1.0;
            tfIdf.put(term, sublinearTf * idf);
        }
        return tfIdf;
    }

    private Map<String, Double> calculateWordFrequencySimilarity(List<String> targetTokens, List<String> refTokens) {
        Map<String, Double> results = new HashMap<>();

        if (targetTokens.isEmpty() || refTokens.isEmpty()) {
            results.put("WordFrequencyHistogram", 0.0);
            return results;
        }

        List<String> filteredTarget = targetTokens.stream()
                .filter(w -> w.length() >= 3 && w.length() <= 15)
                .collect(Collectors.toList());

        List<String> filteredRef = refTokens.stream()
                .filter(w -> w.length() >= 3 && w.length() <= 15)
                .collect(Collectors.toList());

        Map<String, Integer> targetFreq = getTermFrequency(filteredTarget);
        Map<String, Integer> refFreq = getTermFrequency(filteredRef);

        int intersectionSum = 0;
        for (Map.Entry<String, Integer> entry : targetFreq.entrySet()) {
            int refCount = refFreq.getOrDefault(entry.getKey(), 0);
            intersectionSum += Math.min(entry.getValue(), refCount);
        }

        int totalTokens = filteredTarget.size() + filteredRef.size();
        double similarityScore = totalTokens == 0 ? 0.0 : (2.0 * intersectionSum) / totalTokens;

        results.put("WordFrequencyHistogram", similarityScore);
        return results;
    }
}