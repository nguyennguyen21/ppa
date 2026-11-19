package makko.dev.application.service.ast;

import makko.dev.application.dto.result.ParseResult;

/**
 * Controlled C/C++ parser service used by the AST processing pipeline.
 * Implementations may combine the lexer and parser dispatcher without exposing
 * infrastructure classes to the application layer.
 */
public interface AstParserService {

    /**
     * Parse source code into the PPA AST model.
     *
     * <p>@return một {@link ParseResult} chứa cây AST, lỗi lexer, lỗi parser và trạng thái
     * parse của chính lần gọi này. Không dùng biến trạng thái dùng chung giữa các request.</p>
     */
    ParseResult parse(String code, String language);
}
