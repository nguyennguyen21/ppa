package makko.dev.application.service.job;

import com.fasterxml.jackson.core.JsonGenerator;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonSerializer;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializerProvider;
import com.fasterxml.jackson.databind.module.SimpleModule;
import makko.dev.application.dto.request.AnalysisJobRequest;
import makko.dev.application.dto.response.AnalysisJobResponse;
import makko.dev.application.dto.response.SimilarityCalculationResponse;
import makko.dev.application.service.similarity.SimilarityResultQueryService;
import makko.dev.application.usecase.similarity.CalculateSimilarityUseCase;
import makko.dev.application.usecase.detection.DetectAstPlagiarismUseCase;
import makko.dev.application.usecase.detection.DetectTokenClonesUseCase;
import makko.dev.domain.entity.AnalysisJob;
import makko.dev.domain.enums.AnalysisJobStatus;
import makko.dev.domain.enums.AnalysisJobType;
import makko.dev.domain.repository.AnalysisJobRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.io.IOException;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Quan ly vong doi job phan tich bat dong bo: tiep nhan, nhat job, chay va
 * luu ket qua.
 *
 * <p>Logic phan tich duoc tai su dung nguyen ven tu cac use case hien co
 * ({@link CalculateSimilarityUseCase}, {@link DetectTokenClonesUseCase},
 * {@link DetectAstPlagiarismUseCase}); lop nay chi them hang doi, trang thai,
 * thu lai va phat su kien.</p>
 */
@Service
public class AnalysisJobService {

    private static final Logger log = LoggerFactory.getLogger(AnalysisJobService.class);

    /** Gioi han do dai thong bao loi luu DB. */
    private static final int MAX_ERROR_LENGTH = 4000;

    private final AnalysisJobRepository repository;
    private final CalculateSimilarityUseCase calculateSimilarityUseCase;
    private final DetectTokenClonesUseCase detectTokenClonesUseCase;
    private final DetectAstPlagiarismUseCase detectAstPlagiarismUseCase;
    private final SimilarityResultQueryService similarityResultQueryService;
    private final AnalysisJobEventPublisher eventPublisher;
    private final ObjectMapper objectMapper;
    private final int maxAttempts;

    public AnalysisJobService(AnalysisJobRepository repository,
                              CalculateSimilarityUseCase calculateSimilarityUseCase,
                              DetectTokenClonesUseCase detectTokenClonesUseCase,
                              DetectAstPlagiarismUseCase detectAstPlagiarismUseCase,
                              SimilarityResultQueryService similarityResultQueryService,
                              AnalysisJobEventPublisher eventPublisher,
                              @Value("${ppa.jobs.max-attempts:3}") int maxAttempts) {
        this.repository = repository;
        this.calculateSimilarityUseCase = calculateSimilarityUseCase;
        this.detectTokenClonesUseCase = detectTokenClonesUseCase;
        this.detectAstPlagiarismUseCase = detectAstPlagiarismUseCase;
        this.similarityResultQueryService = similarityResultQueryService;
        this.eventPublisher = eventPublisher;
        // Spring Boot 4 dung Jackson 3 cho web layer, nen khong co bean
        // com.fasterxml.jackson.databind.ObjectMapper de inject. Tu tao
        // instance Jackson 2 voi serializer LocalDateTime (khong phu thuoc
        // module jsr310 ngoai classpath) de luu ket qua job thanh JSON.
        this.objectMapper = createObjectMapper();
        this.maxAttempts = Math.max(maxAttempts, 1);
    }

    private static ObjectMapper createObjectMapper() {
        ObjectMapper mapper = new ObjectMapper();
        SimpleModule module = new SimpleModule();
        module.addSerializer(LocalDateTime.class, new JsonSerializer<LocalDateTime>() {
            @Override
            public void serialize(LocalDateTime value, JsonGenerator gen, SerializerProvider serializers)
                    throws IOException {
                gen.writeString(value.toString());
            }
        });
        mapper.registerModule(module);
        return mapper;
    }

    /**
     * Tiep nhan mot yeu cau phan tich va dua vao hang doi.
     *
     * @param request yeu cau tu client
     * @return trang thai job vua tao (QUEUED)
     * @throws IllegalArgumentException neu assignmentId rong hoac type khong hop le
     */
    public AnalysisJobResponse submit(AnalysisJobRequest request) {
        if (request == null || request.assignmentId() == null || request.assignmentId().isBlank()) {
            throw new IllegalArgumentException("assignmentId must not be blank");
        }

        AnalysisJobType type = (request.type() == null || request.type().isBlank())
                ? AnalysisJobType.SIMILARITY
                : AnalysisJobType.from(request.type());
        if (type == null) {
            throw new IllegalArgumentException(
                    "Unsupported job type: " + request.type()
                            + " (expected SIMILARITY, TOKEN_CLONE or AST)");
        }

        LocalDateTime now = LocalDateTime.now();
        AnalysisJob job = new AnalysisJob();
        job.setJobId(UUID.randomUUID().toString());
        job.setAssignmentId(request.assignmentId().trim());
        job.setType(type);
        job.setStatus(AnalysisJobStatus.QUEUED);
        job.setAttempts(0);
        job.setThreshold(request.threshold());
        job.setCreatedAt(now);
        job.setUpdatedAt(now);

        AnalysisJob saved = repository.save(job);
        log.info("Queued analysis job {} type={} assignment={}", saved.getJobId(), type, saved.getAssignmentId());

        AnalysisJobResponse response = toResponse(saved, true);
        eventPublisher.publish(response);
        return response;
    }

    /** Lay trang thai chi tiet cua job (kem ket qua neu da xong). */
    public Optional<AnalysisJobResponse> get(String jobId) {
        return repository.findById(jobId).map(job -> toResponse(job, true));
    }

    /** Danh sach job moi nhat, khong kem result de response nhe. */
    public List<AnalysisJobResponse> recent(int limit) {
        int safeLimit = Math.min(Math.max(limit, 1), 100);
        return repository.findRecent(safeLimit).stream()
                .map(job -> toResponse(job, false))
                .collect(Collectors.toList());
    }

    /**
     * Nhat job QUEUED cu nhat va chuyen sang RUNNING.
     *
     * <p>Claim nguyen tu o tang DB ({@link AnalysisJobRepository#claimQueued}):
     * {@code UPDATE ... WHERE job_id = ? AND status = 'QUEUED'}. Nhieu
     * instance/JVM cung nhat mot job thi chi mot update thang; {@code synchronized}
     * chi la lop bao ve phu trong mot JVM, khong phai co che duy nhat.</p>
     */
    public synchronized Optional<AnalysisJob> claimNext() {
        List<AnalysisJob> queued = repository.findQueued(1);
        if (queued.isEmpty()) {
            return Optional.empty();
        }
        AnalysisJob job = queued.get(0);
        LocalDateTime startedAt = LocalDateTime.now();

        // Claim nguyen tu o tang DB: hai instance/worker cung nhat mot job thi
        // chi mot update co dieu kien status = QUEUED thanh cong.
        boolean atomicClaimed = repository.claimQueued(job.getJobId(), startedAt);
        if (atomicClaimed) {
            Optional<AnalysisJob> reloaded = repository.findById(job.getJobId());
            if (reloaded.isPresent()) {
                AnalysisJob updated = reloaded.get();
                log.info("Claimed analysis job {} type={} assignment={} attempt={} (atomic)",
                        updated.getJobId(), updated.getType(), updated.getAssignmentId(), updated.getAttempts());
                eventPublisher.publish(toResponse(updated, false));
                return Optional.of(updated);
            }
        }

        // Fallback cho repository cu/mock khong ho tro claim nguyen tu, nhung
        // van kiem tra lai status: neu mot worker khac da doi status thi bo qua.
        Optional<AnalysisJob> latest = repository.findById(job.getJobId());
        if (latest.isPresent() && latest.get().getStatus() != AnalysisJobStatus.QUEUED) {
            log.info("Skip claiming analysis job {}: status is already {}", job.getJobId(),
                    latest.get().getStatus());
            return Optional.empty();
        }

        job.setStatus(AnalysisJobStatus.RUNNING);
        job.setStartedAt(startedAt);
        job.setAttempts(job.getAttempts() == null ? 1 : job.getAttempts() + 1);
        job.setErrorMessage(null);
        AnalysisJob updated = repository.update(job);
        log.info("Claimed analysis job {} type={} assignment={} attempt={}",
                updated.getJobId(), updated.getType(), updated.getAssignmentId(), updated.getAttempts());
        eventPublisher.publish(toResponse(updated, false));
        return Optional.of(updated);
    }

    /**
     * Chay job da duoc claim. Loi se duoc thu lai toi {@code ppa.jobs.max-attempts}.
     */
    public void run(String jobId) {
        Optional<AnalysisJob> found = repository.findById(jobId);
        if (found.isEmpty()) {
            log.warn("Analysis job {} not found when running", jobId);
            return;
        }
        AnalysisJob job = found.get();
        if (job.getStatus() != AnalysisJobStatus.RUNNING) {
            log.warn("Skip analysis job {} because status is {}", jobId, job.getStatus());
            return;
        }

        try {
            Object result = executeJob(job);
            job.setResultJson(objectMapper.writeValueAsString(result));
            job.setStatus(AnalysisJobStatus.COMPLETED);
            job.setErrorMessage(null);
            job.setFinishedAt(LocalDateTime.now());
            log.info("Analysis job {} completed", jobId);
        } catch (Throwable t) {
            log.error("Analysis job {} failed on attempt {}", jobId, job.getAttempts(), t);
            job.setErrorMessage(trimError(t));
            if (job.getAttempts() == null || job.getAttempts() < maxAttempts) {
                job.setStatus(AnalysisJobStatus.QUEUED);
                job.setFinishedAt(null);
                log.warn("Analysis job {} will retry (attempt {}/{})", jobId, job.getAttempts(), maxAttempts);
            } else {
                job.setStatus(AnalysisJobStatus.FAILED);
                job.setFinishedAt(LocalDateTime.now());
                log.error("Analysis job {} failed permanently after {} attempts", jobId, job.getAttempts());
            }
        }

        AnalysisJob updated = repository.update(job);
        eventPublisher.publish(toResponse(updated, true));
    }

    /**
     * Dua cac job RUNNING qua lau (do restart/timeout) tro lai hang doi.
     *
     * @param timeout thoi gian toi da mot job duoc phep o trang thai RUNNING
     * @return so job da dua lai hang doi
     */
    public int requeueStuck(Duration timeout) {
        LocalDateTime before = LocalDateTime.now().minus(timeout);
        List<AnalysisJob> stuck = repository.findRunningStartedBefore(before);
        int requeued = 0;
        for (AnalysisJob job : stuck) {
            if (job.getAttempts() != null && job.getAttempts() >= maxAttempts) {
                job.setStatus(AnalysisJobStatus.FAILED);
                job.setFinishedAt(LocalDateTime.now());
                job.setErrorMessage("Interrupted and exceeded max attempts");
            } else {
                job.setStatus(AnalysisJobStatus.QUEUED);
                job.setStartedAt(null);
                job.setFinishedAt(null);
                job.setErrorMessage("Requeued after timeout/restart");
                requeued++;
            }
            AnalysisJob updated = repository.update(job);
            eventPublisher.publish(toResponse(updated, false));
            log.warn("Recovered stuck analysis job {} -> {}", job.getJobId(), job.getStatus());
        }
        return requeued;
    }

    /** Thuc thi phan tich theo loai job, tra ve doi tuong se duoc luu thanh JSON. */
    private Object executeJob(AnalysisJob job) {
        switch (job.getType()) {
            case SIMILARITY -> {
                SimilarityCalculationResponse response = calculateSimilarityUseCase.execute(job.getAssignmentId());
                if (!response.success()) {
                    throw new IllegalStateException(response.message());
                }
                // Cap nhat cache de GET /similarity/results ngay sau do khong tinh lai.
                similarityResultQueryService.put(job.getAssignmentId(), response);
                return response;
            }
            case TOKEN_CLONE -> {
                detectTokenClonesUseCase.executeForAssignment(job.getAssignmentId());
                // Du lieu tuong dong thay doi sau khi phat hien clone -> bo cache cu.
                similarityResultQueryService.invalidate(job.getAssignmentId());
                Map<String, Object> summary = new LinkedHashMap<>();
                summary.put("assignmentId", job.getAssignmentId());
                summary.put("type", job.getType().name());
                summary.put("message", "Token clone detection completed");
                return summary;
            }
            case AST -> {
                BigDecimal threshold = job.getThreshold() == null
                        ? new BigDecimal("0.40")
                        : BigDecimal.valueOf(job.getThreshold());
                Object report = detectAstPlagiarismUseCase.execute(job.getAssignmentId(), threshold);
                // Ket qua AST-CC vua duoc luu -> bo cache de GET sau do thay cot moi.
                similarityResultQueryService.invalidate(job.getAssignmentId());
                return report;
            }
            default -> throw new IllegalStateException("Unsupported job type: " + job.getType());
        }
    }

    private AnalysisJobResponse toResponse(AnalysisJob job, boolean includeResult) {
        Object result = null;
        if (includeResult && job.getResultJson() != null && !job.getResultJson().isBlank()) {
            try {
                // Doc thanh Map/List/primitive thuan Java thay vi JsonNode:
                // web layer cua Spring Boot 4 dung Jackson 3, khong hieu
                // JsonNode cua Jackson 2 (se serialize thanh cac getter).
                result = objectMapper.readValue(job.getResultJson(), Object.class);
            } catch (JsonProcessingException e) {
                // Khong lam hong response neu JSON cu khong hop le.
                log.warn("Cannot parse resultJson of job {}: {}", job.getJobId(), e.getMessage());
                result = job.getResultJson();
            }
        }
        int attempts = job.getAttempts() == null ? 0 : job.getAttempts();
        return new AnalysisJobResponse(
                job.getJobId(),
                job.getAssignmentId(),
                job.getType(),
                job.getStatus(),
                attempts,
                job.getThreshold(),
                result,
                job.getErrorMessage(),
                job.getCreatedAt(),
                job.getStartedAt(),
                job.getFinishedAt(),
                job.isTerminal()
        );
    }

    private String trimError(Throwable t) {
        String message = t.getMessage();
        if (message == null || message.isBlank()) {
            message = t.getClass().getSimpleName();
        }
        return message.length() > MAX_ERROR_LENGTH ? message.substring(0, MAX_ERROR_LENGTH) : message;
    }
}
