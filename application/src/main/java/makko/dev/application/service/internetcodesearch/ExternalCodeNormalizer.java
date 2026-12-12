package makko.dev.application.service.internetcodesearch;

import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Locale;

/**
 * Chuan hoa ma nguon ben ngoai de so sanh va tinh hash.
 * Khong lam mat noi dung goc; chi tao ban normalized.
 */
@Service
public class ExternalCodeNormalizer {

    public String normalize(String raw) {
        if (raw == null) return "";
        String s = raw.replace("\r\n", "\n").replace("\r", "\n");
        // bo comment don gian (// và /* */) va khoang trang thua
        s = s.replaceAll("(?s)/\\*.*?\\*/", " ");
        s = s.replaceAll("(?m)//.*$", " ");
        // chuan hoa chuoi/so de giam nhieu do doi ten bien/literal nhe
        s = s.replaceAll("\"([^\\\\\"\\n]|\\\\.)*\"", "\"STR\"");
        s = s.replaceAll("'([^\\\\'\\n]|\\\\.)*'", "'C'");
        s = s.replaceAll("\\b\\d+(?:\\.\\d+)?\\b", "0");
        // gom khoang trang
        s = s.replaceAll("[\\t ]+", " ");
        s = s.replaceAll("\\n{3,}", "\n\n");
        return s.trim();
    }

    public String sha256(String content) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] dig = md.digest((content == null ? "" : content).getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder(dig.length * 2);
            for (byte b : dig) sb.append(String.format(Locale.ROOT, "%02x", b));
            return sb.toString();
        } catch (NoSuchAlgorithmException e) {
            // fallback: hashCode hex (khong ly tuong nhung khong pha luong)
            return Integer.toHexString((content == null ? "" : content).hashCode());
        }
    }

    public String excerpt(String raw, int maxChars) {
        if (raw == null) return "";
        String s = raw.replaceAll("\\s+", " ").trim();
        if (s.length() <= maxChars) return s;
        return s.substring(0, Math.max(0, maxChars - 3)) + "...";
    }
}
