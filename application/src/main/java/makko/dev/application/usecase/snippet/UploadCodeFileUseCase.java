package makko.dev.application.usecase.snippet;

import makko.dev.application.dto.request.UploadCodeFileRequest;
import makko.dev.application.dto.response.BatchUploadResponse;
import makko.dev.application.dto.response.BatchUploadResponse.UploadResult;
import makko.dev.application.service.actor.ActorService;
import makko.dev.application.service.cache.TtlCache;
import makko.dev.application.service.language.LanguageDetectionService;
import makko.dev.application.service.similarity.SimilarityResultQueryService;
import makko.dev.domain.entity.Actor;
import makko.dev.domain.entity.CodeSnippet;
import makko.dev.domain.enums.ActorType;
import makko.dev.domain.enums.SnippetStatus;
import makko.dev.domain.repository.ActorRepository;
import makko.dev.domain.repository.CodeSnippetRepository;
import makko.dev.domain.util.AssignmentIdGenerator; // ✅ THÊM: Import utility để tự động sinh assignmentId
import makko.dev.domain.util.SubmissionBatchGenerator; // ✅ THÊM: Import utility để tự động sinh submissionBatch
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

@Service
public class UploadCodeFileUseCase {

    private static final Logger log = LoggerFactory.getLogger(UploadCodeFileUseCase.class);

    private final CodeSnippetRepository codeSnippetRepository;
    private final ActorRepository actorRepository;
    private final LanguageDetectionService languageDetectionService;
    private final TtlCache cache;
    /**
     * Moi file (hoac moi entry trong ZIP) duoc luu trong mot transaction rieng.
     * Nho vay mot file loi - ke ca loi DB lam transaction bi danh dau
     * rollback-only - khong keo theo ca batch va khong lam sai ket qua tra ve.
     */
    private final TransactionTemplate perFileTransaction;

    /**
     * Cua an toan cho tinh nang suy nhan tu ten file. Mac dinh TAT: khong cho
     * phep bat ky ai bat nhan AI/human chi bang cach doi ten file. Chi bat khi
     * co quy trinh gan nhan do con nguoi xac nhan.
     */
    @org.springframework.beans.factory.annotation.Value("${ppa.upload.label-by-file-name-enabled:false}")
    private boolean labelByFileNameEnabled = false;

    /**
     * Khi bat label-by-file-name, van yeu cau request da co actorType do con
     * nguoi chon (khac unknown). Bat co nay chi khi chap nhan gan nhan tu dong
     * hoan toan (khong khuyen nghi).
     */
    @org.springframework.beans.factory.annotation.Value("${ppa.upload.allow-auto-label-when-unconfirmed:false}")
    private boolean allowAutoLabelWhenUnconfirmed = false;

    private static final List<String> ALLOWED_EXTENSIONS = List.of(
            ".java", ".py", ".cpp", ".c", ".cs", ".js", ".ts", ".rb", ".go", ".rs",
            ".php", ".swift", ".kt", ".scala", ".r", ".m", ".h", ".hpp", ".cc", ".cxx"
    );

    private static final long MAX_SINGLE_FILE_SIZE = 5 * 1024 * 1024;
    private static final long MAX_ZIP_FILE_SIZE = 50 * 1024 * 1024;

    // Gioi han giai nen de chong ZIP bomb: gioi han tung entry, tong dung luong
    // giai nen va so entry trong mot file ZIP.
    private static final long MAX_ZIP_ENTRY_SIZE = 10 * 1024 * 1024;
    private static final long MAX_ZIP_TOTAL_UNCOMPRESSED_SIZE = 200 * 1024 * 1024;
    private static final int MAX_ZIP_ENTRIES = 1000;

    // Gioi han request upload de giam nguy co can kiet RAM/CPU khi nhieu request dong thoi.
    private static final int MAX_FILES_PER_REQUEST = 100;
    private static final long MAX_TOTAL_REQUEST_BYTES = 55L * 1024 * 1024;
    private static final java.util.concurrent.Semaphore UPLOAD_CONCURRENCY = new java.util.concurrent.Semaphore(2);

    private static final Set<String> IGNORE_KEYWORDS = Set.of(
            "bai", "bt", "baitap", "assignment", "code", "src", "main", "lop", "class", "test"
    );

    public UploadCodeFileUseCase(CodeSnippetRepository codeSnippetRepository,
                                 ActorRepository actorRepository,
                                 LanguageDetectionService languageDetectionService,
                                 TtlCache cache,
                                 PlatformTransactionManager transactionManager) {
        this.codeSnippetRepository = codeSnippetRepository;
        this.actorRepository = actorRepository;
        this.languageDetectionService = languageDetectionService;
        this.cache = cache;
        this.perFileTransaction = new TransactionTemplate(transactionManager);
        // File nay commit/rollback doc lap voi file khac trong cung batch.
        this.perFileTransaction.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        log.info("UploadCodeFileUseCase initialized (Async mode - no AI call)");
    }

    /**
     * Xu ly batch upload.
     *
     * <p>Khong dat ca batch trong mot transaction: response co success/failed
     * theo tung file, nen moi file phai commit/rollback doc lap. Neu dung mot
     * transaction chung, mot loi DB se danh dau rollback-only va cuoi cung
     * rollback toan bo du lieu trong khi response van bao "thanh cong mot phan".</p>
     */
    public BatchUploadResponse execute(UploadCodeFileRequest request) {
        if (!UPLOAD_CONCURRENCY.tryAcquire()) {
            log.warn("Rejected upload: too many concurrent upload requests");
            throw new IllegalStateException("He thong dang xu ly qua nhieu yeu cau upload, vui long thu lai sau");
        }
        try {
        // ✅ THÊM: Auto-generate assignmentId theo format AS_yyyyMMdd_HHmm nếu không được cung cấp
        String effectiveAssignmentId = request.assignmentId();
        if (effectiveAssignmentId == null || effectiveAssignmentId.isBlank()) {
            effectiveAssignmentId = AssignmentIdGenerator.generate();
            log.info("No assignmentId provided. Auto-generated: {}", effectiveAssignmentId);
        } else {
            log.info("Starting batch upload for assignment: {}", effectiveAssignmentId);
        }

        // ✅ CẬP NHẬT: Auto-generate submissionBatch theo format SB_yyyyMMdd_HHmmss_XXXX nếu không được cung cấp
        String effectiveSubmissionBatch = request.submissionBatch();
        if (effectiveSubmissionBatch == null || effectiveSubmissionBatch.isBlank()) {
            effectiveSubmissionBatch = SubmissionBatchGenerator.generate();
            log.info("No submissionBatch provided. Auto-generated: {}", effectiveSubmissionBatch);
        }

        List<MultipartFile> files = request.files();
        if (files == null || files.isEmpty()) {
            log.warn("Empty file list received");
            throw new IllegalArgumentException("File list cannot be empty");
        }
        if (files.size() > MAX_FILES_PER_REQUEST) {
            throw new IllegalArgumentException("Too many files in one request (max " + MAX_FILES_PER_REQUEST + ")");
        }
        long totalRequestBytes = 0;
        for (MultipartFile file : files) {
            if (file != null && file.getSize() > 0) {
                totalRequestBytes += file.getSize();
            }
        }
        if (totalRequestBytes > MAX_TOTAL_REQUEST_BYTES) {
            throw new IllegalArgumentException("Total upload size exceeds limit (max " + (MAX_TOTAL_REQUEST_BYTES / 1024 / 1024) + "MB)");
        }

        List<UploadResult> allResults = new ArrayList<>();
        int totalSuccess = 0;
        int totalFailed = 0;

        for (MultipartFile file : files) {
            if (file == null || file.isEmpty()) {
                log.debug("Skipping null or empty file");
                continue;
            }

            String fileName = file.getOriginalFilename();
            log.debug("Processing file: {}", fileName);

            try {
                if (fileName != null && fileName.toLowerCase().endsWith(".zip")) {
                    log.info("Detected ZIP file, extracting contents: {}", fileName);
                    // ✅ SỬA: Truyền thêm effectiveAssignmentId và effectiveSubmissionBatch
                    var zipResult = processZipFile(file, request, effectiveAssignmentId, effectiveSubmissionBatch);
                    allResults.addAll(zipResult.results());
                    totalSuccess += zipResult.successCount();
                    totalFailed += zipResult.failedCount();
                } else {
                    // ✅ SỬA: Truyền thêm effectiveAssignmentId và effectiveSubmissionBatch
                    var singleResult = processSingleFile(file, request, effectiveAssignmentId, effectiveSubmissionBatch);
                    allResults.add(singleResult);
                    if ("SUCCESS".equals(singleResult.status())) {
                        totalSuccess++;
                    } else {
                        totalFailed++;
                    }
                }
            } catch (Exception e) {
                log.error("Failed to process file: {}. Error: {}", fileName, e.getMessage(), e);
                totalFailed++;
                String fallbackName = request.studentName() != null ? request.studentName() : "Unknown";
                allResults.add(new UploadResult(null, fileName, fallbackName, "FAILED", e.getMessage()));
            }
        }

        log.info("Batch upload completed. Success: {}, Failed: {}, AssignmentID: {}",
                totalSuccess, totalFailed, effectiveAssignmentId);

        // Du lieu actor/snippet vua thay doi -> bo cache doc de request ke tiep
        // thay du lieu moi (cache chi la lop toi uu, khong phai nguon su that).
        cache.invalidatePrefix(ActorService.CACHE_PREFIX);
        cache.invalidate(SimilarityResultQueryService.CACHE_PREFIX + effectiveAssignmentId);

        return new BatchUploadResponse(totalSuccess + totalFailed, totalSuccess, totalFailed, allResults);
        } finally {
            UPLOAD_CONCURRENCY.release();
        }
    }

    // ✅ SỬA: Thêm 2 tham số effectiveAssignmentId và effectiveSubmissionBatch
    private BatchUploadResponse processZipFile(MultipartFile file, UploadCodeFileRequest request,
                                               String effectiveAssignmentId, String effectiveSubmissionBatch) {
        if (file.getSize() > MAX_ZIP_FILE_SIZE) {
            throw new IllegalArgumentException("ZIP file exceeds 50MB limit: " + file.getOriginalFilename());
        }

        List<UploadResult> results = new ArrayList<>();
        int successCount = 0;
        int failedCount = 0;
        int entryCount = 0;
        long totalUncompressedBytes = 0;

        try (ZipInputStream zis = new ZipInputStream(file.getInputStream())) {
            ZipEntry entry;
            while ((entry = zis.getNextEntry()) != null) {
                entryCount++;
                if (entryCount > MAX_ZIP_ENTRIES) {
                    throw new ZipLimitExceededException("ZIP contains too many entries (> "
                            + MAX_ZIP_ENTRIES + "): " + file.getOriginalFilename());
                }
                if (entry.isDirectory()) {
                    log.debug("Skipping directory in ZIP: {}", entry.getName());
                    zis.closeEntry();
                    continue;
                }

                String entryName = entry.getName();
                try {
                    validateExtension(entryName);
                    if (entry.getSize() > MAX_ZIP_ENTRY_SIZE) {
                        throw new ZipLimitExceededException("ZIP entry exceeds "
                                + (MAX_ZIP_ENTRY_SIZE / 1024 / 1024) + "MB limit: " + entryName);
                    }
                    String rawContent = readZipEntryContent(zis, MAX_ZIP_ENTRY_SIZE);
                    totalUncompressedBytes += rawContent.getBytes(StandardCharsets.UTF_8).length;
                    if (totalUncompressedBytes > MAX_ZIP_TOTAL_UNCOMPRESSED_SIZE) {
                        throw new ZipLimitExceededException("ZIP uncompressed size exceeds "
                                + (MAX_ZIP_TOTAL_UNCOMPRESSED_SIZE / 1024 / 1024) + "MB limit: "
                                + file.getOriginalFilename());
                    }

                    String extractedStudentName = extractStudentName(entryName, request.studentName());
                    // ✅ SỬA: Truyền effective IDs vào buildSnippet
                    CodeSnippet newSnippet = buildSnippet(request, entryName, extractedStudentName, rawContent,
                            effectiveAssignmentId, effectiveSubmissionBatch);
                    Actor actor = new Actor();
                    actor.setActorCode("ACTOR_" + java.util.UUID.randomUUID().toString().replace("-", "").substring(0, 12));
                    actor.setActorType(resolveActorTypeForFile(request, entryName));
                    actor.setDescription(extractedStudentName + " - Author of " + entryName);
                    actor.setIsActive(true);
                    CodeSnippet saved = persistSnippet(newSnippet, actor);

                    log.info("Successfully processed ZIP entry: {} (ID: {})", entryName, saved.getCodeId());
                    results.add(new UploadResult(saved.getCodeId(), entryName, extractedStudentName, "SUCCESS", "Uploaded successfully"));
                    successCount++;
                } catch (ZipLimitExceededException e) {
                    // Gioi han giai nen bi vi pham -> dung ca file ZIP, khong tiep tuc
                    // doc cac entry con lai (chong ZIP bomb). Cac entry da luu truoc
                    // do van duoc giu va phai duoc bao cao lai, khong duoc bien ca
                    // ZIP thanh mot loi duy nhat (nguoi dung se tuong chung bi mat).
                    log.warn("ZIP limit exceeded, stop reading {}: {}",
                            file.getOriginalFilename(), e.getMessage());
                    failedCount++;
                    String fallbackName = request.studentName() != null ? request.studentName() : "Unknown";
                    results.add(new UploadResult(null, entryName, fallbackName, "FAILED", e.getMessage()));
                    break;
                } catch (Exception e) {
                    log.error("Failed to process ZIP entry: {}. Error: {}", entryName, e.getMessage());
                    failedCount++;
                    String fallbackName = request.studentName() != null ? request.studentName() : "Unknown";
                    results.add(new UploadResult(null, entryName, fallbackName, "FAILED", e.getMessage()));
                } finally {
                    zis.closeEntry();
                }
            }
        } catch (IOException e) {
            log.error("Error extracting ZIP file: {}. Error: {}", file.getOriginalFilename(), e.getMessage(), e);
            throw new RuntimeException("Error extracting ZIP file: " + file.getOriginalFilename(), e);
        }

        log.info("ZIP processing completed. Success: {}, Failed: {}", successCount, failedCount);
        return new BatchUploadResponse(successCount + failedCount, successCount, failedCount, results);
    }

    // ✅ SỬA: Thêm 2 tham số effectiveAssignmentId và effectiveSubmissionBatch
    private UploadResult processSingleFile(MultipartFile file, UploadCodeFileRequest request,
                                           String effectiveAssignmentId, String effectiveSubmissionBatch) {
        if (file.getSize() > MAX_SINGLE_FILE_SIZE) {
            throw new IllegalArgumentException("File exceeds 5MB limit: " + file.getOriginalFilename());
        }

        validateExtension(file.getOriginalFilename());

        String rawContent;
        try {
            rawContent = new String(file.getBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            log.error("Failed to read file content: {}. Error: {}", file.getOriginalFilename(), e.getMessage(), e);
            throw new RuntimeException("Failed to read file content: " + file.getOriginalFilename(), e);
        }

        String extractedStudentName = extractStudentName(file.getOriginalFilename(), request.studentName());
        // ✅ SỬA: Truyền effective IDs vào buildSnippet
        CodeSnippet newSnippet = buildSnippet(request, file.getOriginalFilename(), extractedStudentName, rawContent,
                effectiveAssignmentId, effectiveSubmissionBatch);
        Actor actor = new Actor();
        actor.setActorCode("ACTOR_" + java.util.UUID.randomUUID().toString().replace("-", "").substring(0, 12));
        actor.setActorType(resolveActorTypeForFile(request, file.getOriginalFilename()));
        actor.setDescription(extractedStudentName + " - Author of " + file.getOriginalFilename());
        actor.setIsActive(true);
        CodeSnippet saved = persistSnippet(newSnippet, actor);

        log.info("Successfully processed single file: {} (ID: {})", saved.getFileName(), saved.getCodeId());
        return new UploadResult(saved.getCodeId(), saved.getFileName(), saved.getStudentName(), "SUCCESS", "File uploaded successfully");
    }

    /**
     * Luu actor + snippet + lien ket trong MOT transaction rieng cho tung file.
     *
     * <p>Dung {@link TransactionDefinition#PROPAGATION_REQUIRES_NEW} de loi cua
     * file nay khong danh dau rollback-only cho transaction ben ngoai. Nho vay
     * cac file da luu truoc do van duoc giu va ket qua upload phan anh dung
     * tung file.</p>
     */
    private CodeSnippet persistSnippet(CodeSnippet newSnippet, Actor actor) {
        CodeSnippet saved = perFileTransaction.execute(status -> {
            Actor savedActor = actorRepository.save(actor);
            newSnippet.setActor(savedActor);
            CodeSnippet persisted = codeSnippetRepository.save(newSnippet);
            savedActor.setCodeSnippet(persisted);
            actorRepository.update(savedActor);
            return persisted;
        });
        if (saved == null) {
            throw new IllegalStateException("Khong luu duoc snippet (transaction tra ve null)");
        }
        return saved;
    }

    private void validateExtension(String fileName) {
        if (fileName == null || !fileName.contains(".")) {
            throw new IllegalArgumentException("Invalid file name: " + fileName);
        }
        String extension = fileName.substring(fileName.lastIndexOf(".")).toLowerCase();
        if (!ALLOWED_EXTENSIONS.contains(extension)) {
            throw new IllegalArgumentException("Unsupported file extension: " + extension);
        }
    }

    private String readZipEntryContent(ZipInputStream zis, long maxBytes) throws IOException {
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        byte[] data = new byte[8192];
        int nRead;
        while ((nRead = zis.read(data, 0, data.length)) != -1) {
            buffer.write(data, 0, nRead);
            if (buffer.size() > maxBytes) {
                throw new ZipLimitExceededException("ZIP entry exceeds "
                        + (maxBytes / 1024 / 1024) + "MB uncompressed limit");
            }
        }
        return buffer.toString(StandardCharsets.UTF_8);
    }

    private String extractStudentName(String fileName, String fallbackName) {
        if (fileName == null || fileName.trim().isEmpty()) {
            return fallbackName != null && !fallbackName.isBlank() ? fallbackName : "Unknown_Student";
        }

        String nameWithoutExt = fileName.contains(".") ? fileName.substring(0, fileName.lastIndexOf(".")) : fileName;
        String[] parts = nameWithoutExt.split("[-_]");

        StringBuilder studentName = new StringBuilder();
        boolean hasAlpha = false;

        for (String part : parts) {
            String trimmed = part.trim();
            if (trimmed.isEmpty()) continue;

            if (trimmed.matches("\\d+") && !hasAlpha) {
                studentName.append(trimmed).append(" ");
                continue;
            }

            if (trimmed.matches("\\d+") && hasAlpha) {
                continue;
            }

            if (trimmed.matches(".*[a-zA-ZÀ-Ỹà-ỹ]+.*")) {
                if (!IGNORE_KEYWORDS.contains(trimmed.toLowerCase())) {
                    studentName.append(trimmed).append(" ");
                    hasAlpha = true;
                }
            }
        }

        String result = studentName.toString().trim();

        if (result.isEmpty()) {
            return fallbackName != null && !fallbackName.isBlank() ? fallbackName : "Unknown_Student";
        }

        log.debug("Extracted student name '{}' from file: {}", result, fileName);
        return result;
    }

    // ✅ SỬA: Thêm 2 tham số effectiveAssignmentId và effectiveSubmissionBatch
    private CodeSnippet buildSnippet(UploadCodeFileRequest request, String fileName, String studentName,
                                     String rawContent, String effectiveAssignmentId, String effectiveSubmissionBatch) {
        log.debug("Building snippet for file: {}", fileName);

        // Intelligent language detection (fast - regex only, no AI)
        LanguageDetectionService.LanguageDetectionResult langResult =
                languageDetectionService.detect(fileName, rawContent, request.language());

        log.info("Language detection result - Language: {}, Confidence: {}, Method: {}",
                langResult.language(), langResult.confidence(), langResult.method());

        // ❌ BỎ: Không gọi AI ở đây nữa
        // ✅ CHỈ DÙNG: Nếu user truyền sẵn algorithmName thì dùng luôn, không thì để "pending_detection"
        String algoName = request.algorithmName();
        if (algoName == null || algoName.isBlank() || algoName.equalsIgnoreCase("auto")) {
            algoName = "pending_detection";  // Đánh dấu để background job xử lý
            log.debug("Algorithm name set to 'pending_detection' - will be processed by background job");
        } else {
            log.debug("Using provided algorithm name: {}", algoName);
        }

        CodeSnippet snippet = new CodeSnippet();
        snippet.setStudentName(studentName);
        // ✅ SỬA: Dùng effective IDs thay vì request.assignmentId()/submissionBatch()
        snippet.setAssignmentId(effectiveAssignmentId);
        snippet.setSubmissionBatch(effectiveSubmissionBatch);

        snippet.setLanguage(langResult.language());
        snippet.setDetectedLanguage(langResult.language());
        snippet.setLanguageConfidence(langResult.confidence());
        snippet.setDetectionMethod(langResult.method());

        snippet.setAlgorithmName(algoName);
        snippet.setFileName(fileName);
        snippet.setFileSizeBytes((long) rawContent.getBytes(StandardCharsets.UTF_8).length);
        snippet.setRawContent(rawContent);
        snippet.setNormalizedContent(normalizeContent(rawContent));
        snippet.setStatus(SnippetStatus.pending);
        snippet.setInsertedAt(LocalDateTime.now());

        return snippet;
    }

    private ActorType resolveActorType(String actorType) {
        if (actorType == null || actorType.isBlank()) return ActorType.unknown;
        try {
            return ActorType.valueOf(actorType.trim().toLowerCase());
        } catch (IllegalArgumentException e) {
            log.warn("Unknown actorType '{}', defaulting to unknown (excluded from training)", actorType);
            return ActorType.unknown;
        }
    }

    /**
     * Xac dinh nhan cho tung file.
     *
     * <p>Khi {@code labelByFileName=true}, ten file duoc dung lam tin hieu:
     * {@code AI_*} / {@code gpt*} / {@code claude*} / {@code gemini*} ... la AI;
     * {@code SV_*} / {@code human_*} / {@code student_*} la human. Khong khop
     * pattern nao thi fallback ve {@code actorType} cua request (mac dinh
     * unknown). Tinh nang phai duoc bat tuong minh de tranh gan nhan sai.</p>
     */
    private ActorType resolveActorTypeForFile(UploadCodeFileRequest request, String fileName) {
        ActorType explicit = resolveActorType(request == null ? null : request.actorType());
        if (request == null || !request.labelByFileName()) {
            return explicit;
        }
        if (!labelByFileNameEnabled) {
            // Audit: moi yeu cau suy nhan tu ten file deu bi tu choi va ghi log
            // de truy vet, nhung khong lam hong upload.
            log.warn("AUDIT label-by-file-name REJECTED (disabled by config): file={}, explicitActorType={}",
                    fileName, explicit);
            return explicit;
        }
        boolean humanConfirmed = explicit != ActorType.unknown;
        if (!humanConfirmed && !allowAutoLabelWhenUnconfirmed) {
            log.warn("AUDIT label-by-file-name REJECTED (no human-confirmed actorType): file={}",
                    fileName);
            return explicit;
        }
        ActorType inferred = inferActorTypeFromFileName(fileName);
        if (inferred != null) {
            log.info("AUDIT label-by-file-name ACCEPTED: file={}, inferred={}, explicitActorType={}, humanConfirmed={}",
                    fileName, inferred, explicit, humanConfirmed);
            return inferred;
        }
        return explicit;
    }

    private ActorType inferActorTypeFromFileName(String fileName) {
        if (fileName == null || fileName.isBlank()) {
            return null;
        }
        String name = fileName.replace('\\', '/');
        int slash = name.lastIndexOf('/');
        String base = (slash >= 0 ? name.substring(slash + 1) : name).toLowerCase();
        String withoutExt = base.contains(".")
                ? base.substring(0, base.lastIndexOf('.')) : base;

        if (withoutExt.startsWith("ai_") || withoutExt.startsWith("ai-")
                || withoutExt.startsWith("ai.")
                || withoutExt.startsWith("gpt")
                || withoutExt.startsWith("chatgpt")
                || withoutExt.startsWith("claude")
                || withoutExt.startsWith("gemini")
                || withoutExt.startsWith("deepseek")
                || withoutExt.startsWith("copilot")
                || withoutExt.startsWith("llm_")
                || withoutExt.endsWith("_ai")
                || withoutExt.endsWith("-ai")) {
            return ActorType.ai;
        }
        if (withoutExt.startsWith("sv_") || withoutExt.startsWith("sv-")
                || withoutExt.startsWith("human_") || withoutExt.startsWith("human-")
                || withoutExt.startsWith("student_") || withoutExt.startsWith("student-")) {
            return ActorType.human;
        }
        return null;
    }

    private String normalizeContent(String content) {
        if (content == null) {
            return null;
        }
        return content.replace("\r\n", "\n").replace("\r", "\n");
    }

    /** Loi khi file ZIP vuot gioi han giai nen (chong ZIP bomb). */
    private static class ZipLimitExceededException extends RuntimeException {
        ZipLimitExceededException(String message) {
            super(message);
        }
    }
}