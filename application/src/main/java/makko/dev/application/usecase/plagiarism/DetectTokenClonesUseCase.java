package makko.dev.application.usecase.plagiarism;

import makko.dev.application.service.TokenCloneDetectionService;
import makko.dev.application.service.TokenCloneDetectionService.CloneMatch;
import makko.dev.domain.entity.CodeSnippet;
import makko.dev.domain.entity.StscIlcsResult;
import makko.dev.domain.enums.AlgorithmUsed;
import makko.dev.domain.repository.CodeSnippetRepository;
import makko.dev.domain.repository.StscIlcsResultRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

@Service
public class DetectTokenClonesUseCase {

    private static final Logger log = LoggerFactory.getLogger(DetectTokenClonesUseCase.class);

    private final CodeSnippetRepository snippetRepository;
    private final StscIlcsResultRepository stscIlcsResultRepository;
    private final TokenCloneDetectionService cloneDetectionService;

    public DetectTokenClonesUseCase(
            CodeSnippetRepository snippetRepository,
            StscIlcsResultRepository stscIlcsResultRepository,
            TokenCloneDetectionService cloneDetectionService) {
        this.snippetRepository = snippetRepository;
        this.stscIlcsResultRepository = stscIlcsResultRepository;
        this.cloneDetectionService = cloneDetectionService;
    }

    /**
     * Thực hiện phát hiện clone cho tất cả các cặp snippet trong một assignment.
     * Hoạt động tốt nhất với C/C++ do sử dụng CLexerParse (Moore Machine).
     */
    @Transactional
    public void executeForAssignment(String assignmentId) {
        List<CodeSnippet> snippets = snippetRepository.findByAssignmentIdAndStatus(
                assignmentId,
                makko.dev.domain.enums.SnippetStatus.processed
        );

        log.info("Starting token clone detection for assignment {} with {} snippets",
                assignmentId, snippets.size());

        int pairCount = 0;
        for (int i = 0; i < snippets.size(); i++) {
            for (int j = i + 1; j < snippets.size(); j++) {
                CodeSnippet snippet1 = snippets.get(i);
                CodeSnippet snippet2 = snippets.get(j);

                // Chỉ so sánh các snippet cùng ngôn ngữ (C với C, C++ với C++)
                if (!isCompatibleLanguage(snippet1.getDetectedLanguage(), snippet2.getDetectedLanguage())) {
                    continue;
                }

                try {
                    // ✅ THÊM 1: Đo thời gian thực thi chính xác cho cặp snippet này
                    long startTime = System.currentTimeMillis();

                    List<CloneMatch> matches = cloneDetectionService.detectClones(snippet1, snippet2);

                    long endTime = System.currentTimeMillis();
                    BigDecimal executionTimeMs = BigDecimal.valueOf(endTime - startTime);

                    if (!matches.isEmpty()) {
                        // Lấy match dài nhất để tính similarity score
                        int maxMatch = matches.stream()
                                .mapToInt(CloneMatch::tokenLength)
                                .max()
                                .orElse(0);

                        // Tính similarity score dựa trên Sørensen–Dice coefficient
                        BigDecimal similarity = calculateSimilarity(snippet1, snippet2, maxMatch);

                        // ✅ THÊM 2: Log chi tiết hơn khi phát hiện clone để dễ theo dõi
                        log.info("Clone detected between {} and {} | Score: {} | Max Match Tokens: {}",
                                snippet1.getCodeId(), snippet2.getCodeId(), similarity, maxMatch);

                        StscIlcsResult result = StscIlcsResult.builder()
                                .firstSnippet(snippet1)
                                .secondSnippet(snippet2)
                                .algorithmUsed(AlgorithmUsed.STSC)
                                .longestCommonSubstring(matches.get(0).previewCode1())
                                .lcsLength(maxMatch)
                                .similarityScore(similarity)
                                .executionTimeMs(executionTimeMs) // ✅ THÊM 3: Dùng thời gian thực tế thay vì BigDecimal.ZERO
                                .iterationCount(matches.size())
                                .build();

                        stscIlcsResultRepository.save(result);
                        pairCount++;
                    }
                } catch (Exception e) {
                    // ✅ THÊM 4: Thêm tham số 'e' ở cuối để log đầy đủ stack trace khi có lỗi, giúp debug dễ dàng hơn
                    log.error("Error detecting clones between snippet {} and {}: {}",
                            snippet1.getCodeId(), snippet2.getCodeId(), e.getMessage(), e);
                }
            }
        }

        log.info("Token clone detection completed for assignment {}. {} pairs with clones detected.",
                assignmentId, pairCount);
    }

    /**
     * Kiểm tra 2 ngôn ngữ có tương thích để so sánh không.
     * C và C++ có thể so sánh với nhau do dùng chung lexer.
     */
    private boolean isCompatibleLanguage(String lang1, String lang2) {
        if (lang1 == null || lang2 == null) return false;
        String l1 = lang1.toLowerCase();
        String l2 = lang2.toLowerCase();

        // Cùng ngôn ngữ → OK
        if (l1.equals(l2)) return true;

        // C và C++ có thể so sánh với nhau
        boolean isC1 = l1.equals("c") || l1.equals("cpp") || l1.equals("c++");
        boolean isC2 = l2.equals("c") || l2.equals("cpp") || l2.equals("c++");
        return isC1 && isC2;
    }

    /**
     * Tính similarity score bằng Sørensen–Dice coefficient:
     * score = (2 * commonTokens) / (totalTokens1 + totalTokens2)
     */
    private BigDecimal calculateSimilarity(CodeSnippet s1, CodeSnippet s2, int commonTokens) {
        int total1 = Math.max(1, s1.getNormalizedContent() != null
                ? s1.getNormalizedContent().split("\\s+").length : 0);
        int total2 = Math.max(1, s2.getNormalizedContent() != null
                ? s2.getNormalizedContent().split("\\s+").length : 0);

        double score = (2.0 * commonTokens) / (total1 + total2);
        return BigDecimal.valueOf(Math.min(score, 1.0))
                .setScale(4, RoundingMode.HALF_UP);
    }
}