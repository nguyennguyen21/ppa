package makko.dev.application.service.snippet;

import makko.dev.application.service.snippet.analysis.SnippetMetricsQueryService;
import makko.dev.domain.entity.CodeSnippet;
import makko.dev.domain.enums.SnippetStatus;
import makko.dev.domain.repository.CodeSnippetRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Truy van snippet {@code pending} cho scheduler.
 *
 * <p>Tach khoi {@code SnippetProcessingOrchestrator} de phan dieu phoi chi con
 * nhiem vu chay pipeline; viec chon lo snippet va kiem tra con hang cho nam o day.
 * Logic khong doi so voi ban goc trong orchestrator.</p>
 */
@Service
public class SnippetPendingQueryService {

    /** Cache in-memory TTL ngan cho ket qua kiem tra con snippet pending (khong doi logic). */
    private static final long PENDING_CACHE_TTL_MS = 2000L;

    private final CodeSnippetRepository snippetRepo;
    private final TransactionTemplate transactionTemplate;
    private final SnippetMetricsQueryService snippetMetricsQueryService;

    /** So snippet toi da xu ly moi chu ky scheduler de assignment moi khong phai doi lau. */
    @Value("${ppa.pipeline.pending-batch-size:20}")
    private int pendingBatchSize = 20;

    private final ConcurrentHashMap<String, CachedPending> pendingCache = new ConcurrentHashMap<>();

    /**
     * Lease ngan han theo codeId de hai vong quet (hoac hai instance) khong
     * cung nhat mot snippet. Khong can doi schema DB: lease chi nam trong bo
     * nho va tu het sau {@code ppa.pipeline.snippet-lease-ms}; snippet van duoc
     * danh dau processed/failed trong DB nhu cu.
     */
    private final ConcurrentHashMap<Integer, Long> leases = new ConcurrentHashMap<>();

    @Value("${ppa.pipeline.snippet-lease-ms:120000}")
    private long leaseMs = 120_000L;

    private record CachedPending(boolean value, long expiresAt) {}

    public SnippetPendingQueryService(CodeSnippetRepository snippetRepo,
                                      TransactionTemplate transactionTemplate,
                                      SnippetMetricsQueryService snippetMetricsQueryService) {
        this.snippetRepo = snippetRepo;
        this.transactionTemplate = transactionTemplate;
        this.snippetMetricsQueryService = snippetMetricsQueryService;
    }

    /**
     * Lay lo snippet pending tiep theo de xu ly.
     *
     * <p>Uu tien assignment moi nhat (upload vua xong) de nguoi dung thay ket qua
     * ngay, nhung van giu thu tu tang dan trong tung assignment (thu tu nay anh
     * huong den tap candidate so sanh). Moi chu ky chi lay toi da
     * {@code pendingBatchSize} snippet, nho vay mot hang doi cu lon khong chan
     * assignment vua upload qua lau.</p>
     */
    public List<CodeSnippet> nextPendingBatch() {
        List<CodeSnippet> all = snippetMetricsQueryService.findByStatusInTransaction(SnippetStatus.pending);
        if (all.isEmpty()) {
            return all;
        }

        // Bo qua snippet dang duoc mot vong quet khac giu lease.
        List<CodeSnippet> available = new ArrayList<>();
        for (CodeSnippet snippet : all) {
            if (snippet.getCodeId() != null && isLeased(snippet.getCodeId())) {
                continue;
            }
            available.add(snippet);
        }
        if (available.isEmpty()) {
            return available;
        }

        // Rank assignment theo codeId lon nhat (upload moi => id lon hon).
        Map<String, Integer> assignmentRank = new HashMap<>();
        for (CodeSnippet snippet : available) {
            String assignmentId = snippet.getAssignmentId();
            if (assignmentId == null || snippet.getCodeId() == null) {
                continue;
            }
            assignmentRank.merge(assignmentId, snippet.getCodeId(), Math::max);
        }

        List<CodeSnippet> ordered = new ArrayList<>(available);
        ordered.sort(Comparator
                .comparingInt((CodeSnippet snippet) ->
                        assignmentRank.getOrDefault(snippet.getAssignmentId(), 0)).reversed()
                .thenComparingInt(snippet ->
                        snippet.getCodeId() == null ? 0 : snippet.getCodeId()));

        int limit = Math.max(1, pendingBatchSize);
        List<CodeSnippet> batch = ordered.size() > limit
                ? new ArrayList<>(ordered.subList(0, limit))
                : ordered;
        for (CodeSnippet snippet : batch) {
            lease(snippet.getCodeId());
        }
        return batch;
    }

    private boolean isLeased(Integer codeId) {
        if (codeId == null) {
            return false;
        }
        Long until = leases.get(codeId);
        if (until == null) {
            return false;
        }
        if (until <= System.currentTimeMillis()) {
            leases.remove(codeId, until);
            return false;
        }
        return true;
    }

    private void lease(Integer codeId) {
        if (codeId == null) {
            return;
        }
        long duration = Math.max(1_000L, leaseMs);
        leases.put(codeId, System.currentTimeMillis() + duration);
    }

    /** Nha lease sau khi snippet da xu ly xong (thanh cong hay loi). */
    public void release(Integer codeId) {
        if (codeId != null) {
            leases.remove(codeId);
        }
    }

    /** Xoa cache "con pending" de vong doan assignment dung du lieu DB moi. */
    public void invalidatePendingCache(String assignmentId) {
        if (assignmentId != null) {
            pendingCache.remove(assignmentId);
        }
    }

    /**
     * Kiem tra assignment con snippet nao o trang thai {@code pending} khong.
     * Dung de quyet dinh co chay cac buoc toan assignment (token clone, TF-IDF)
     * hay chua.
     */
    public boolean hasPendingSnippets(String assignmentId) {
        if (assignmentId == null || assignmentId.isBlank()) {
            return false;
        }
        CachedPending cached = pendingCache.get(assignmentId);
        if (cached != null && cached.expiresAt() > System.currentTimeMillis()) {
            return cached.value();
        }
        List<CodeSnippet> pending = transactionTemplate.execute(
                tx -> snippetRepo.findByAssignmentIdAndStatus(assignmentId, SnippetStatus.pending));
        boolean value = pending != null && !pending.isEmpty();
        pendingCache.put(assignmentId,
                new CachedPending(value, System.currentTimeMillis() + PENDING_CACHE_TTL_MS));
        return value;
    }
}
