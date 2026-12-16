package makko.dev.application.service.classification;

import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Cổng "đủ bằng chứng" trước khi gọi model phân loại AI/human.
 *
 * <p>Lý do: model cấp file được train trên chương trình hoàn chỉnh (có hàm
 * {@code main}). Với một mảnh hàm rời (không {@code main}), model chỉ còn suy
 * đoán theo độ dài/văn phong và thực nghiệm cho thấy nó gắn nhãn "human" cho
 * ~70% mảnh do AI viết. Trả {@code unknown} trung thực hơn là kết luận sai.</p>
 *
 * <p>Số liệu đo bằng chính lớp này trên dữ liệu thật (xem
 * {@code ppa/ml/codenet_cpp/course/README.md} §7b–7c): chặn 0% PPA, 3,6% AI
 * thật HF, 2,8% CodeNet — nhưng 100% mảnh hàm LeetCode/Gemini. Vì vậy cổng
 * <b>mặc định bật</b>; tắt bằng {@code -Dppa.classify.require-complete-program=false}.</p>
 */
public final class CodeEvidenceGate {

    public static final String ENABLE_PROPERTY = "ppa.classify.require-complete-program";

    private static final Pattern C_MAIN =
            Pattern.compile("\\b(?:int|void|signed|auto)\\s+main\\s*\\(");
    private static final Pattern JAVA_MAIN =
            Pattern.compile("\\bstatic\\s+(?:void|int)\\s+main\\s*\\(");
    private static final Pattern CS_MAIN =
            Pattern.compile("\\bstatic\\s+(?:void|int|async|Task)[^;{}]*\\bMain\\s*\\(");
    private static final Pattern GO_MAIN = Pattern.compile("\\bfunc\\s+main\\s*\\(");
    private static final Pattern RUST_MAIN = Pattern.compile("\\bfn\\s+main\\s*\\(");

    private CodeEvidenceGate() {
    }

    /** Cổng có đang bật không (mặc định bật). */
    public static boolean isEnabled() {
        return Boolean.parseBoolean(System.getProperty(ENABLE_PROPERTY, "true"));
    }

    /**
     * Có nên bỏ qua kết luận vì code chưa đủ bằng chứng (mảnh hàm) không.
     *
     * <p>Không có nội dung code ({@code null}/rỗng) thì <b>không</b> chặn: thiếu
     * dữ liệu khác với "đã có code nhưng thiếu điểm vào", và chặn trong trường
     * hợp đó sẽ đổi hành vi của mọi đường đi không nạp raw content.</p>
     */
    public static boolean shouldAbstain(String code, String language) {
        if (code == null || code.isBlank()) {
            return false;
        }
        return !isCompleteProgram(code, language);
    }

    /**
     * {@code true} nếu code có điểm vào chương trình, hoặc ngôn ngữ không áp
     * dụng quy tắc này. {@code false} = mảnh hàm.
     */
    public static boolean isCompleteProgram(String code, String language) {
        if (code == null || code.isBlank()) {
            return false;
        }
        String lang = language == null ? "" : language.toLowerCase(Locale.ROOT);
        if (lang.contains("c++") || lang.contains("cpp") || lang.equals("c")
                || lang.contains("objective")) {
            return C_MAIN.matcher(code).find();
        }
        if (lang.contains("java") && !lang.contains("script")) {
            return JAVA_MAIN.matcher(code).find();
        }
        if (lang.contains("c#") || lang.contains("csharp") || lang.equals("cs")) {
            return CS_MAIN.matcher(code).find();
        }
        if (lang.contains("go") || lang.contains("golang")) {
            return GO_MAIN.matcher(code).find();
        }
        if (lang.contains("rust")) {
            return RUST_MAIN.matcher(code).find();
        }
        // Python/JS/... có thể là script không cần hàm main -> không chặn.
        return true;
    }
}
