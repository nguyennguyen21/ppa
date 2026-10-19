package makko.dev.application.service; // 💡 Gợi ý: Nên chuyển sang package makko.dev.domain.model hoặc dto

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Objects;

/**
 * Đại diện cho một Token trong mã nguồn, phục vụ cho thuật toán SimpleCC (Type-2 Clone Detection).
 */
public class CodeTokenService {

    private final String text;
    private final String snippetId;
    private final int line;
    private final int charPositionInLine;
    private final long hash;

    // ❌ ĐÃ XÓA: Không dùng static MessageDigest để tránh xung đột đa luồng (Race Condition)

    public CodeTokenService(String text, String normalized, String snippetId, int line, int charPositionInLine) {
        this.text = text;
        this.snippetId = snippetId;
        this.line = line;
        this.charPositionInLine = charPositionInLine;
        this.hash = (normalized != null) ? getHash(normalized) : 0L;
    }

    public static CodeTokenService getTerminalToken(String snippetId) {
        return new CodeTokenService(null, null, snippetId, 0, 0);
    }

    /**
     * Tạo hash an toàn cho từng luồng (Thread-safe)
     */
    private long getHash(String s) {
        try {
            // ✅ TẠO MỚI instance cho mỗi lần gọi: SHA-1 rất nhanh, việc tạo mới đảm bảo 100% thread-safe
            MessageDigest digest = MessageDigest.getInstance("SHA-1");
            byte[] b = digest.digest(s.getBytes());

            long hash = 0;
            for (int i = 0; i < 8; i++) {
                // Sử dụng & 0xFFL để tránh lỗi mở rộng dấu (sign extension) khi cast byte sang long
                hash = (hash << 8) + (b[i] & 0xFFL);
            }
            return hash;
        } catch (NoSuchAlgorithmException e) {
            throw new RuntimeException("SHA-1 algorithm not found", e);
        }
    }

    /**
     * So sánh 2 token có giống nhau về mặt ngữ nghĩa (Type-2 Clone) hay không
     */
    public boolean isSameToken(CodeTokenService another) {
        if (this.text == null || another == null || another.text == null) {
            return false;
        }
        // Chỉ cần so sánh hash là đủ, vì hash được sinh ra từ normalized text
        return this.hash == another.hash;
    }

    // --- Getters ---
    public String getText() { return text; }
    public String getSnippetId() { return snippetId; }
    public int getLine() { return line; }
    public int getCharPositionInLine() { return charPositionInLine; }

    public int getEndCharPositionInLine() {
        return charPositionInLine + (text != null ? text.length() : 0);
    }

    // --- Overrides (Rất hữu ích nếu bạn cần đưa Token vào Set/Map để tối ưu hiệu năng) ---
    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        CodeTokenService codeToken = (CodeTokenService) o;
        return hash == codeToken.hash;
    }

    @Override
    public int hashCode() {
        return Long.hashCode(hash);
    }
}