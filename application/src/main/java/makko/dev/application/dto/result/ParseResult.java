package makko.dev.application.dto.result;

import makko.dev.domain.entity.AstNode;

import java.util.ArrayList;
import java.util.List;

/**
 * Kết quả trả về sau khi parse một lần mã nguồn.
 *
 * <p>Đóng gói đồng thời AST, lỗi lexer, lỗi parser và trạng thái parse cho đúng một
 * lần gọi {@code parse}. Không lưu kết quả của lần parse gần nhất ở tầng service,
 * để đảm bảo an toàn khi nhiều request phân tích chạy song song.</p>
 */
public class ParseResult {

    private AstNode ast;
    private List<String> errors;
    private String parserUsed;
    private long parseTimeMs;

    public ParseResult() {
    }

    public ParseResult(AstNode ast, List<String> errors, String parserUsed, long parseTimeMs) {
        this.ast = ast;
        this.errors = (errors != null) ? new ArrayList<>(errors) : new ArrayList<>();
        this.parserUsed = parserUsed;
        this.parseTimeMs = parseTimeMs;
    }

    public AstNode getAst() {
        return ast;
    }

    public void setAst(AstNode ast) {
        this.ast = ast;
    }

    public List<String> getErrors() {
        return (errors != null) ? new ArrayList<>(errors) : new ArrayList<>();
    }

    public void setErrors(List<String> errors) {
        this.errors = (errors != null) ? new ArrayList<>(errors) : new ArrayList<>();
    }

    public String getParserUsed() {
        return parserUsed;
    }

    public void setParserUsed(String parserUsed) {
        this.parserUsed = parserUsed;
    }

    public long getParseTimeMs() {
        return parseTimeMs;
    }

    public void setParseTimeMs(long parseTimeMs) {
        this.parseTimeMs = parseTimeMs;
    }

    /**
     * Parse thành công khi có cây AST và không có lỗi lexer/parser.
     */
    public boolean isValid() {
        return ast != null && (errors == null || errors.isEmpty());
    }
}
