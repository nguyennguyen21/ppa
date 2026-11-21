package makko.dev.application.service.snippet.analysis;

import makko.dev.domain.entity.CodeSnippet;
import makko.dev.domain.enums.SnippetStatus;
import makko.dev.domain.repository.CodeSnippetRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.List;

/**
 * Truy van snippet theo trang thai trong transaction rieng.
 *
 * <p>Duoc tach tu SnippetMetricsService de tach trach nhiem truy van khoi tinh toan
 * metrics va backfill. Logic khong doi.</p>
 */
@Service
public class SnippetMetricsQueryService {

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(SnippetMetricsQueryService.class);

    private final makko.dev.domain.repository.CodeSnippetRepository snippetRepo;
    private final org.springframework.transaction.support.TransactionTemplate transactionTemplate;

    public SnippetMetricsQueryService(makko.dev.domain.repository.CodeSnippetRepository snippetRepo,
                                     org.springframework.transaction.support.TransactionTemplate transactionTemplate) {
        this.snippetRepo = snippetRepo;
        this.transactionTemplate = transactionTemplate;
    }

    public List<CodeSnippet> findByStatusInTransaction(SnippetStatus status) {
        List<CodeSnippet> snippets = transactionTemplate.execute(tx -> snippetRepo.findByStatus(status));
        return snippets == null ? List.of() : snippets;
    }

    public List<CodeSnippet> findByStatusInTransaction(SnippetStatus status, int limit, int offset) {
        List<CodeSnippet> snippets = transactionTemplate.execute(
                tx -> snippetRepo.findByStatus(status, limit, offset));
        return snippets == null ? List.of() : snippets;
    }
}
