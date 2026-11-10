package makko.dev.application.service.lexer;

import makko.dev.domain.entity.CodeSnippetToken;
import java.util.List;

/**
 * Interface định nghĩa hợp đồng cho việc tokenize mã nguồn.
 * Tầng Application chỉ làm việc với interface này, không quan tâm implementation.
 */
public interface CodeLexerService {
    List<CodeSnippetToken> tokenize(String content);
}