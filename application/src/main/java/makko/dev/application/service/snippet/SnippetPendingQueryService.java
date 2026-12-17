package makko.dev.application.service.snippet;

import makko.dev.application.service.snippet.analysis.SnippetMetricsQueryService;
import makko.dev.domain.entity.CodeSnippet;
import makko.dev.domain.enums.SnippetStatus;
import makko.dev.domain.repository.CodeSnippetRepository;
import makko.dev.domain.repository.ProcessingQueueRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Truy van snippet {@code pending} cho scheduler.
 *
 * <p>Tach khoi {@code SnippetProcessingOrchestrator} de phan dieu phoi chi con
 * nhiem vu chay pipeline; viec chon lo snippet va kiem tra con hang cho nam o day.
 * Logic khong doi so voi ban goc trong orchestrator.</p>
 *
 * <p>Lease duoc luu trong bang {@code processing_queue} (cot san co) thay vi
 * bo nho, nen nhieu JVM/instance khong the cung nhat mot snippet. Moi claim la
 * mot {@code UPDATE ... WHERE} nguyen tu o tang DB.</p>
 */
@Service
public class SnippetPendingQueryService {

    /** Cache in-memory TTL ngan cho ket qua kiem tra con snippet pending (khong doi logic). */
    private static final long PENDING_CACHE_TTL_MS = 2000L;

    private final CodeSnippetRepository snippetRepo;
    private final TransactionTemplate transactionTemplate;
    private final SnippetMetricsQueryService snippetMetricsQueryService;
    private final ProcessingQueueRepository processingQueueRepository;

    /** So snippet toi da xu ly moi chu ky scheduler de assignment moi khong phai doi lau. */
    @Value("${ppa.pipeline.pending-batch-size:20}")
    private int pendingBatchSize = 20;

    private final ConcurrentHashMap<String, CachedPending> pendingCache = new ConcurrentHashMap<>();

    /** Dinh danh instance nay de ghi vao {@code processing_queue.assigned_to} khi debug. */
    private final String instanceId = "snippet-worker-" + UUID.randomUUID();

    /**
     * Lease ngan han theo codeId, luu o cot {@code status = processing} +
     * {@code started_at} cua {@code processing_queue}. Hai vong quet (hoac hai
     * instance) khong cung nhat mot snippet; lease tu het sau
     * {@code ppa.pipeline.snippet-lease-ms} neu worker chet giua chung.
     */
    @Value("${ppa.pipeline.snippet-lease-ms:120000}")
    private long leaseMs = 120_000L;

    private record CachedPending(boolean value, long expiresAt) {}

    public SnippetPendingQueryService(CodeSnippetRepository snippetRepo,
                                      TransactionTemplate transactionTemplate,
                                      SnippetMetricsQueryService snippetMetricsQueryService,
                                      ProcessingQueueRepository processingQueueRepository) {
        this.snippetRepo = snippetRepo;
        this.transactionTemplate = transactionTemplate;
        this.snippetMetricsQueryService = snippetMetricsQueryService;
        this.processingQueueRepository = processingQueueRepository;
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

        LocalDateTime now = LocalDateTime.now();
        LocalDateTime staleBefore = leaseCutoff(now);

        // Bo qua snippet dang duoc instance khac giu lease (doc tu DB, khong
        // phai tu bo nho nen nhieu JVM van thay nhau).
        Set<Integer> leased = new HashSet<>(processingQueueRepository.findProcessingCodeIds(staleBefore));
        List<CodeSnippet> available = new ArrayList<>();
        for (CodeSnippet snippet : all) {
            if (snippet.getCodeId() != null && leased.contains(snippet.getCodeId())) {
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
        List<CodeSnippet> batch = new ArrayList<>(Math.min(limit, ordered.size()));
        for (CodeSnippet snippet : ordered) {
            if (batch.size() >= limit) {
                break;
            }
            Integer codeId = snippet.getCodeId();
            if (codeId == null) {
                continue;
            }
            // Claim nguyen tu: instance khac co the vua thang snippet nay.
            if (processingQueueRepository.claimForProcessing(codeId, instanceId, now, staleBefore)) {
                batch.add(snippet);
            }
        }
        return batch;
    }

    private LocalDateTime leaseCutoff(LocalDateTime now) {
        long durationMs = Math.max(1_000L, leaseMs);
        return now.minusNanos(durationMs * 1_000_000L);
    }

    /**
     * Nha lease sau khi snippet da xu ly xong (thanh cong hay loi). Trigger DB
     * da chuyen hang doi sang completed/failed nen buoc nay chi dat lai
     * {@code queued} cho truong hop snippet van con pending (vi du pipeline tra
     * ve false ma khong ghi trang thai).
     */
    public void release(Integer codeId) {
        if (codeId != null) {
            processingQueueRepository.releaseProcessingClaim(codeId);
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
