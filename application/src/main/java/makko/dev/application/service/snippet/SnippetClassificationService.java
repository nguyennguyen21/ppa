package makko.dev.application.service.snippet;

import makko.dev.domain.entity.CodeFeatureMetrics;
import makko.dev.domain.entity.CodeSnippet;
import makko.dev.domain.enums.SnippetStatus;
import makko.dev.domain.repository.CodeFeatureMetricsRepository;
import makko.dev.domain.repository.CodeSnippetRepository;
import makko.dev.application.service.classification.AlgorithmDetectionService;
import makko.dev.application.service.classification.AlgorithmDetectionService.AlgorithmDetectionResult;
import makko.dev.application.service.classification.AiOriginClassificationService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Locale;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class SnippetClassificationService {
    private static final Logger log = LoggerFactory.getLogger(SnippetClassificationService.class);

    private static final String PENDING_ALGORITHM = "pending_detection";
    private static final String UNKNOWN_ALGORITHM = "Unknown";
    private static final int ALGORITHM_CACHE_MAX = 1000;

    private final AlgorithmDetectionService algorithmDetectionService;
    private final AiOriginClassificationService aiOriginClassificationService;
    private final TransactionTemplate transactionTemplate;
    private final CodeSnippetRepository snippetRepo;
    private final CodeFeatureMetricsRepository metricsRepo;

    private final ConcurrentHashMap<String, AlgorithmDetectionService.AlgorithmDetectionResult> algorithmCache = new ConcurrentHashMap<>();

    public SnippetClassificationService(AlgorithmDetectionService algorithmDetectionService,
                                       AiOriginClassificationService aiOriginClassificationService,
                                       TransactionTemplate transactionTemplate,
                                       CodeSnippetRepository snippetRepo,
                                       CodeFeatureMetricsRepository metricsRepo) {
        this.algorithmDetectionService = algorithmDetectionService;
        this.aiOriginClassificationService = aiOriginClassificationService;
        this.transactionTemplate = transactionTemplate;
        this.snippetRepo = snippetRepo;
        this.metricsRepo = metricsRepo;
    }
    public boolean needsAlgorithmDetection(CodeSnippet snippet) {
        String algorithmName = snippet.getAlgorithmName();
        boolean legacyMangled = algorithmName != null
                && algorithmName.toUpperCase(Locale.ROOT).contains("ALGORITHM");
        return !(algorithmName != null
                && !PENDING_ALGORITHM.equals(algorithmName)
                && !UNKNOWN_ALGORITHM.equals(algorithmName)
                && !legacyMangled);
    }
    public void detectAlgorithmForSnippet(Integer codeId,
                                           String content,
                                           String language,
                                           String fileName) {
        String cacheKey = algorithmCacheKey(content, language);
        AlgorithmDetectionResult detected = algorithmCache.get(cacheKey);
        if (detected == null) {
            detected = algorithmDetectionService.detectAlgorithm(content, language);
            if (algorithmCache.size() >= ALGORITHM_CACHE_MAX) {
                algorithmCache.clear();
            }
            algorithmCache.put(cacheKey, detected);
        }
        final AlgorithmDetectionResult resolved = detected;
        transactionTemplate.execute(status -> {
            CodeSnippet fresh = snippetRepo.findById(codeId).orElse(null);
            if (fresh == null) {
                return null;
            }
            fresh.setAlgorithmName(resolved.algorithmName());
            fresh.setAlgorithmType(resolved.algorithmType());
            fresh.setProblemName(resolved.problemName());
            if (fresh.getStatus() == SnippetStatus.processed) {
                fresh.setProcessingNotes("Processed. Algo: " + resolved.algorithmName());
            }
            snippetRepo.save(fresh);
            return null;
        });
        log.info("AI detected algorithm for {}: {} / {} / {} (valid={})",
                fileName, resolved.algorithmName(), resolved.algorithmType(),
                resolved.problemName(), resolved.valid());
    }
    public void classifySnippet(Integer codeId) {
        try {
            transactionTemplate.execute(status -> {
                CodeSnippet fresh = snippetRepo.findById(codeId).orElse(null);
                if (fresh == null) {
                    return null;
                }
                CodeFeatureMetrics metrics = metricsRepo.findByCodeSnippetId(codeId).orElse(null);
                if (metrics != null) {
                    aiOriginClassificationService.classifyAndSave(fresh, metrics);
                }
                return null;
            });
        } catch (Exception e) {
            log.warn("Phan loai AI cho snippet {} that bai (bo qua): {}", codeId, e.getMessage());
        }
    }
    public String algorithmCacheKey(String content, String language) {
        String safeContent = content == null ? "" : content;
        String safeLanguage = language == null ? "" : language;
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            md.update(safeLanguage.getBytes(StandardCharsets.UTF_8));
            md.update((byte) 0);
            md.update(safeContent.getBytes(StandardCharsets.UTF_8));
            byte[] digest = md.digest();
            StringBuilder sb = new StringBuilder(digest.length * 2);
            for (byte b : digest) {
                sb.append(String.format("%02x", b));
            }
            return sb.toString();
        } catch (Exception e) {
            return safeLanguage + "|" + safeContent.hashCode();
        }
    }
}
