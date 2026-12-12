package makko.dev.application.service.snippet;

import makko.dev.domain.entity.CodeSnippet;
import makko.dev.domain.entity.FingerprintIndex;
import makko.dev.domain.entity.KgramIndex;
import makko.dev.domain.entity.NgramData;
import makko.dev.application.service.similarity.WinnowingService;
import makko.dev.domain.repository.FingerprintIndexRepository;
import makko.dev.domain.repository.KgramIndexRepository;
import makko.dev.domain.repository.KgramRepository;
import makko.dev.domain.repository.NgramDataRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
@Service
public class SnippetFingerprintService {
    private static final Logger log = LoggerFactory.getLogger(SnippetFingerprintService.class);

    private static final int KGRAM_SIZE = 30;
    private static final String KGRAM_INDEX_TABLE = "KgramIndex";
    private static final String NGRAM_DATA_TABLE = "NgramData";
    private static final String FINGERPRINT_INDEX_TABLE = "FingerprintIndex";
    private static final BigDecimal BASE_FILE_WEIGHT = new BigDecimal("1.5");

    private final WinnowingService winnowingService;
    private final KgramIndexRepository kgramIndexRepo;
    private final KgramRepository kgramRepository;
    private final NgramDataRepository ngramDataRepository;
    private final FingerprintIndexRepository fingerprintIndexRepository;

    public SnippetFingerprintService(WinnowingService winnowingService,
                                    KgramIndexRepository kgramIndexRepo,
                                    KgramRepository kgramRepository,
                                    NgramDataRepository ngramDataRepository,
                                    FingerprintIndexRepository fingerprintIndexRepository) {
        this.winnowingService = winnowingService;
        this.kgramIndexRepo = kgramIndexRepo;
        this.kgramRepository = kgramRepository;
        this.ngramDataRepository = ngramDataRepository;
        this.fingerprintIndexRepository = fingerprintIndexRepository;
    }
    public void generateAndSaveFingerprints(CodeSnippet snippet, boolean isBase) {
        long startTime = System.currentTimeMillis();

        String content = snippet.getNormalizedContent();
        if (content == null || content.isBlank()) {
            log.warn("Ã¢Å¡Â Ã¯Â¸Â No content to fingerprint for snippet ID: {}. Skipping save.", snippet.getCodeId());
            return;
        }

        List<WinnowingService.Fingerprint> fingerprints = winnowingService.generateFingerprints(content);
        if (fingerprints == null || fingerprints.isEmpty()) {
            log.warn("Ã¢Å¡Â Ã¯Â¸Â No fingerprints generated for snippet ID: {}. Skipping save.", snippet.getCodeId());
            return;
        }

        // Gom cÃƒÂ¡c vÃ¡Â»â€¹ trÃƒÂ­ xuÃ¡ÂºÂ¥t hiÃ¡Â»â€¡n theo tÃ¡Â»Â«ng hash, giÃ¡Â»Â¯ thÃ¡Â»Â© tÃ¡Â»Â± Ã¡Â»â€¢n Ã„â€˜Ã¡Â»â€¹nh.
        Map<Long, List<WinnowingService.Fingerprint>> grouped = new LinkedHashMap<>();
        for (WinnowingService.Fingerprint fingerprint : fingerprints) {
            grouped.computeIfAbsent(fingerprint.hash(), key -> new ArrayList<>()).add(fingerprint);
        }

        LocalDateTime now = LocalDateTime.now();

        List<KgramIndex> kgramIndices = new ArrayList<>(grouped.size());
        List<NgramData> ngramDataList = new ArrayList<>(grouped.size());
        List<FingerprintIndex> fingerprintIndexList = new ArrayList<>(grouped.size());
        List<KgramRepository.KgramEntry> kgramEntries = new ArrayList<>(grouped.size());

        for (Map.Entry<Long, List<WinnowingService.Fingerprint>> entry : grouped.entrySet()) {
            List<WinnowingService.Fingerprint> occurrences = entry.getValue();
            String hashHex = Long.toHexString(entry.getKey());
            String positions = buildPositions(occurrences);
            String kgramText = occurrences.isEmpty() ? null : occurrences.get(0).kgram();

            // 0. Kgram dictionary (normalized): kgram_index references kgram.kgram_hash
            kgramEntries.add(new KgramRepository.KgramEntry(hashHex, kgramText, KGRAM_SIZE));

            // 1. KgramIndex
            KgramIndex kgramIndex = new KgramIndex();
            kgramIndex.setCodeSnippet(snippet);
            kgramIndex.setKgramHash(hashHex);
            kgramIndex.setKgramValue(hashHex);
            kgramIndex.setKgramSize(KGRAM_SIZE);
            String kgramPositionsJson = toJsonArrayString(positions);
            log.info("DEBUG positions raw='{}' json='{}'", positions, kgramPositionsJson);
            kgramIndex.setPositions(kgramPositionsJson);
            kgramIndex.setTokenSequence(hashHex);
            kgramIndex.setCreatedAt(now);
            kgramIndices.add(kgramIndex);

            // 2. NgramData
            NgramData ngramData = new NgramData();
            ngramData.setCodeSnippet(snippet);
            ngramData.setNgramValue(hashHex);
            ngramData.setNgramSize(KGRAM_SIZE);
            ngramData.setFrequency(occurrences.size());
            ngramData.setWordFrequency(BigDecimal.valueOf(occurrences.size()));
            ngramData.setPositions(toJsonArrayString(positions));
            ngramData.setNgramHash(hashHex);
            ngramData.setCreatedAt(now);
            ngramDataList.add(ngramData);

            // 3. FingerprintIndex (cÃƒÂ¡c cÃ¡Â»â„¢t JSON cÃ¡ÂºÂ§n giÃƒÂ¡ trÃ¡Â»â€¹ JSON array hÃ¡Â»Â£p lÃ¡Â»â€¡)
            FingerprintIndex fingerprintIndex = new FingerprintIndex();
            fingerprintIndex.setFingerprintHash(hashHex);
            fingerprintIndex.setKgramHashes(toJsonArrayString(hashHex));
            fingerprintIndex.setSnippetIds(toJsonArrayString(String.valueOf(snippet.getCodeId())));
            fingerprintIndex.setPositions(toJsonArrayString(positions));
            fingerprintIndex.setIsBaseFile(isBase);
            fingerprintIndex.setFingerprintWeight(isBase ? BASE_FILE_WEIGHT : BigDecimal.ONE);
            fingerprintIndex.setCreatedAt(now);
            fingerprintIndexList.add(fingerprintIndex);
        }

        // The dictionary MUST be populated before kgram_index (fk_kgram_index_hash).
        kgramRepository.saveAllIfAbsent(kgramEntries);

        saveBatch(KGRAM_INDEX_TABLE, kgramIndices, kgramIndexRepo::saveAll, snippet.getCodeId(), null);
        saveBatch(NGRAM_DATA_TABLE, ngramDataList, ngramDataRepository::saveAll, snippet.getCodeId(), null);
        saveBatch(FINGERPRINT_INDEX_TABLE, fingerprintIndexList, fingerprintIndexRepository::saveAll,
                snippet.getCodeId(), "isBase: " + isBase);

        log.info("Ã°Å¸Å½â€° Completed fingerprint save for snippet ID: {} in {} ms",
                snippet.getCodeId(), System.currentTimeMillis() - startTime);
    }

    /**
     * GhÃƒÂ©p danh sÃƒÂ¡ch dÃƒÂ²ng xuÃ¡ÂºÂ¥t hiÃ¡Â»â€¡n thÃƒÂ nh chuÃ¡Â»â€”i comma-separated, vÃƒÂ­ dÃ¡Â»Â¥ {@code "1,5,12"}.
     */
    private String buildPositions(List<WinnowingService.Fingerprint> occurrences) {
        StringBuilder builder = new StringBuilder(occurrences.size() * 4);
        for (int i = 0; i < occurrences.size(); i++) {
            if (i > 0) {
                builder.append(',');
            }
            builder.append(occurrences.get(i).lineNumber());
        }
        return builder.toString();
    }

    /**
     * LÃ†Â°u mÃ¡Â»â„¢t lÃƒÂ´ entity vÃƒÂ  log kÃ¡ÂºÂ¿t quÃ¡ÂºÂ£; lÃ¡Â»â€”i Ã„â€˜Ã†Â°Ã¡Â»Â£c ghi log rÃ¡Â»â€œi nÃƒÂ©m lÃ¡ÂºÂ¡i Ã„â€˜Ã¡Â»Æ’ transaction rollback.
     */
    private <T> void saveBatch(String tableName,
                               List<T> items,
                               Function<List<T>, List<T>> saver,
                               Integer snippetId,
                               String details) {
        if (items.isEmpty()) {
            return;
        }

        try {
            int saved = saver.apply(items).size();
            if (details == null) {
                log.info("Ã¢Å“â€¦ Saved {} {} entries for snippet ID: {}", saved, tableName, snippetId);
            } else {
                log.info("Ã¢Å“â€¦ Saved {} {} entries for snippet ID: {} ({})",
                        saved, tableName, snippetId, details);
            }
        } catch (Exception e) {
            log.error("Ã¢ÂÅ’ FAILED to save {} for snippet ID: {}. Error: {}",
                    tableName, snippetId, e.getMessage(), e);
            throw e;
        }
    }

    // =====================================================================
    // JSON HELPERS
    // =====================================================================

    /**
     * ChuyÃ¡Â»Æ’n mÃ¡Â»â„¢t giÃƒÂ¡ trÃ¡Â»â€¹ string thÃƒÂ nh JSON array string hÃ¡Â»Â£p lÃ¡Â»â€¡.
     * VÃƒÂ­ dÃ¡Â»Â¥: {@code "abc123" -> ["abc123"]}, {@code "1,5,12" -> ["1","5","12"]}.
     */
    private String toJsonArrayString(String value) {
        if (value == null || value.isEmpty()) {
            return "[]";
        }

        String[] parts = value.indexOf(',') >= 0 ? value.split(",", -1) : new String[]{value};
        StringBuilder builder = new StringBuilder(parts.length * 8 + 2).append('[');
        boolean first = true;

        for (String part : parts) {
            String trimmed = part.trim();
            if (trimmed.isEmpty()) {
                continue;
            }
            if (!first) {
                builder.append(',');
            }
            builder.append('"').append(escapeJson(trimmed)).append('"');
            first = false;
        }

        return builder.append(']').toString();
    }

    /**
     * ChuyÃ¡Â»Æ’n mÃ¡Â»â„¢t {@link List} string thÃƒÂ nh JSON array string.
     */
    private String toJsonArrayString(List<String> values) {
        if (values == null || values.isEmpty()) {
            return "[]";
        }

        StringBuilder builder = new StringBuilder(values.size() * 8 + 2).append('[');
        boolean first = true;

        for (String value : values) {
            if (value == null) {
                continue;
            }
            if (!first) {
                builder.append(',');
            }
            builder.append('"').append(escapeJson(value)).append('"');
            first = false;
        }

        return builder.append(']').toString();
    }

    /**
     * Escape cÃƒÂ¡c kÃƒÂ½ tÃ¡Â»Â± Ã„â€˜Ã¡ÂºÂ·c biÃ¡Â»â€¡t cÃ¡Â»Â§a JSON string.
     */
    private String escapeJson(String value) {
        if (value == null) {
            return "";
        }

        StringBuilder builder = new StringBuilder(value.length() + 8);
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            switch (c) {
                case '\\' -> builder.append("\\\\");
                case '"' -> builder.append("\\\"");
                case '\n' -> builder.append("\\n");
                case '\r' -> builder.append("\\r");
                case '\t' -> builder.append("\\t");
                default -> builder.append(c);
            }
        }
        return builder.toString();
    }
}
