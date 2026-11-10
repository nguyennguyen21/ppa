package makko.dev.application.service.detection;

import makko.dev.application.service.lexer.CodeLexerService;
import makko.dev.application.service.lexer.CodeTokenService;
import makko.dev.domain.entity.CodeSnippet;
import makko.dev.domain.entity.CodeSnippetToken;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

@Service
public class TokenCloneDetectionService {
    private final CodeLexerService cLexerParse;
    private static final Logger log = LoggerFactory.getLogger(TokenCloneDetectionService.class);

    /**
     * Ngưỡng tối thiểu số token giống nhau liên tiếp để được coi là clone.
     * Giá trị 20 tương đương với ngưỡng trong SimpleCC (C++ reference).
     */
    private static final int MIN_TOKENS = 20;

    /**
     * Danh sách các loại token cần được chuẩn hóa thành "$p" để phát hiện Type-2 clones.
     * - IDENTIFIER: biến, tên hàm (myVar, calculateSum)
     * - NUMBER: số nguyên, số thực (42, 3.14)
     * - STRING_LITERAL, CHAR_LITERAL: chuỗi ("hello", 'a')
     */
    // ✅ SỬA 1: Đổi từ Set<TokenType> sang Set<String> vì tokenType trong Entity đang là String
    private static final Set<String> NORMALIZABLE_TYPES = Set.of(
            "IDENTIFIER",
            "NUMBER",
            "STRING_LITERAL",
            "CHAR_LITERAL"
    );



    public TokenCloneDetectionService(
            @Qualifier("defaultCodeLexerService") CodeLexerService codeLexer,
            @Qualifier("CLexerParse") CodeLexerService cLexerParse) {
        this.cLexerParse = cLexerParse;
    }

    /**
     * Record lưu trữ thông tin một đoạn clone được phát hiện
     */
    public record CloneMatch(
            int startLine1, int endLine1,
            int startLine2, int endLine2,
            int tokenLength,
            String snippetId1,
            String snippetId2,
            String previewCode1,  // Xem trước đoạn code clone (tối đa 100 ký tự)
            String previewCode2
    ) {}

    /**
     * Phát hiện các đoạn code clone giữa 2 snippet C/C++
     *
     * @param snippet1 Snippet đầu tiên (có thể là "original")
     * @param snippet2 Snippet thứ hai (có thể là "suspected")
     * @return Danh sách các đoạn clone được phát hiện
     */
    public List<CloneMatch> detectClones(CodeSnippet snippet1, CodeSnippet snippet2) {
        // Tokenize cả 2 snippets
        // ✅ SỬA 2: Truyền thêm snippetId vào method tokenizeForClone
        List<CodeTokenService> tokens1 = tokenizeForClone(snippet1.getNormalizedContent(), String.valueOf(snippet1.getCodeId()));
        List<CodeTokenService> tokens2 = tokenizeForClone(snippet2.getNormalizedContent(), String.valueOf(snippet2.getCodeId()));

        if (tokens1.isEmpty() || tokens2.isEmpty()) {
            log.warn("Empty token list for snippet {} or {}", snippet1.getCodeId(), snippet2.getCodeId());
            return List.of();
        }

        List<CloneMatch> clones = new ArrayList<>();

        // Ma trận đánh dấu các cặp token đã được xét để tránh trùng lặp
        boolean[][] checked = new boolean[tokens1.size()][tokens2.size()];

        long startTime = System.currentTimeMillis();

        // ✅ OPTIMIZED: Hash-based candidate filtering để giảm từ O(N*M) xuống O(N+M) trung bình.
        // CodeTokenService lưu hash (tính từ normalized text). Dùng hash làm key cho index.
        // Xây dựng index: hash -> danh sách vị trí trong tokens2.
        java.util.Map<Long, List<Integer>> posInTokens2 = new java.util.HashMap<>();
        for (int j = 0; j < tokens2.size(); j++) {
            long key = tokens2.get(j).getHash();
            posInTokens2.computeIfAbsent(key, k -> new ArrayList<>()).add(j);
        }

        for (int i = 0; i < tokens1.size(); i++) {
            long key1 = tokens1.get(i).getHash();
            List<Integer> candidates = posInTokens2.get(key1);
            if (candidates == null) continue;

            for (int j : candidates) {
                if (j >= tokens2.size()) continue;
                if (checked[i][j]) continue;

                if (tokens1.get(i).isSameToken(tokens2.get(j))) {
                    // Mở rộng match theo chiều dài
                    int match = 0;
                    while (i + match < tokens1.size()
                            && j + match < tokens2.size()
                            && tokens1.get(i + match).isSameToken(tokens2.get(j + match))) {
                        match++;
                        if (i + match < tokens1.size() && j + match < tokens2.size()) {
                            checked[i + match][j + match] = true;
                        }
                    }

                    // Nếu độ dài match >= ngưỡng, ghi nhận là clone
                    if (match >= MIN_TOKENS) {
                        CodeTokenService start1 = tokens1.get(i);
                        CodeTokenService end1 = tokens1.get(i + match - 1);
                        CodeTokenService start2 = tokens2.get(j);
                        CodeTokenService end2 = tokens2.get(j + match - 1);

                        clones.add(new CloneMatch(
                                start1.getLine(), end1.getLine(),
                                start2.getLine(), end2.getLine(),
                                match,
                                String.valueOf(snippet1.getCodeId()),
                                String.valueOf(snippet2.getCodeId()),
                                buildPreview(tokens1, i, match),
                                buildPreview(tokens2, j, match)
                        ));
                    }
                }
            }
        }

        long endTime = System.currentTimeMillis();

        if (!clones.isEmpty()) {
            log.info("Found {} clone matches between snippet {} and {} in {} ms",
                    clones.size(), snippet1.getCodeId(), snippet2.getCodeId(), (endTime - startTime));
        }

        return clones;
    }

    /**
     * Tokenize mã nguồn C/C++ bằng CLexerParse (Moore Machine).
     * Trả về danh sách CodeTokenService với normalizedText đã được chuẩn hóa.
     */
    // ✅ SỬA 3: Thêm tham số snippetId vào signature của method
    private List<CodeTokenService> tokenizeForClone(String content, String snippetId) {
        List<CodeTokenService> result = new ArrayList<>();
        if (content == null || content.isBlank()) {
            return result;
        }

        try {
            // CLexerParse trả về List<CodeSnippetToken> với TokenType enum đầy đủ
            List<CodeSnippetToken> rawTokens = cLexerParse.tokenize(content);

            for (CodeSnippetToken raw : rawTokens) {
                // ✅ SỬA 4: Dùng .equals() để so sánh String, không dùng == với Enum
                if ("TOKEN_EOF".equals(raw.getTokenType())) continue;

                // ✅ SỬA 5: Dùng .equals() để so sánh String, không dùng == với Enum
                if ("PREPROCESSOR".equals(raw.getTokenType())) continue;

                // Chuẩn hóa token để phát hiện Type-2 clones
                String normalized = normalizeToken(raw);

                // ✅ SỬA 6: Truyền đủ 5 tham số cho constructor (thêm snippetId vào vị trí thứ 3)
                result.add(new CodeTokenService(
                        raw.getTokenData(),
                        normalized,
                        snippetId, // <-- Tham số mới được thêm vào
                        raw.getLineNumber() != null ? raw.getLineNumber() : 0,
                        raw.getColumnNumber() != null ? raw.getColumnNumber() : 0
                ));
            }
        } catch (Exception e) {
            log.error("Error tokenizing content for clone detection: {}", e.getMessage());
        }

        return result;
    }

    /**
     * Chuẩn hóa token:
     * - Identifier, Number, String, Char → "$p" (Type-2 clone: đổi tên biến, đổi giá trị)
     * - Các token khác (keyword, operator, delimiter) giữ nguyên
     *
     * Logic này giống hệt với SimpleCC reference C++ code bạn cung cấp.
     */
    private String normalizeToken(CodeSnippetToken token) {
        if (token.getTokenType() == null) {
            return token.getTokenData();
        }

        // Nếu là identifier/number/string/char → normalize thành "$p"
        // (Bây giờ hoạt động hoàn hảo vì NORMALIZABLE_TYPES là Set<String>)
        if (NORMALIZABLE_TYPES.contains(token.getTokenType())) {
            return "$p";
        }

        // Các keyword, operator, delimiter giữ nguyên giá trị
        return token.getTokenData();
    }

    /**
     * Tạo preview của đoạn code clone để hiển thị trên UI (tối đa 100 ký tự)
     */
    private String buildPreview(List<CodeTokenService> tokens, int start, int length) {
        StringBuilder preview = new StringBuilder();
        int limit = Math.min(length, 20); // Lấy tối đa 20 token đầu
        for (int k = 0; k < limit; k++) {
            String text = tokens.get(start + k).getText();
            if (preview.length() + text.length() > 100) {
                preview.append("...");
                break;
            }
            preview.append(text).append(" ");
        }
        return preview.toString().trim();
    }
}