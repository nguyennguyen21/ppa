package makko.dev.application.usecase.plagiarism;

import makko.dev.application.dto.PlagiarismHighlightDTO; // ✅ CHỈ THÊM: Import DTO mới
import makko.dev.application.service.detection.TokenCloneDetectionService;
import makko.dev.application.service.detection.TokenCloneDetectionService.CloneMatch;
import makko.dev.domain.entity.CodeSnippet;
import makko.dev.domain.entity.StscIlcsResult;
import makko.dev.domain.entity.PlagiarismMatch;
import makko.dev.domain.entity.MatchedSegment;
import makko.dev.domain.enums.AlgorithmUsed;
import makko.dev.domain.enums.Severity;
import makko.dev.domain.enums.MatchType;
import makko.dev.domain.repository.CodeSnippetRepository;
import makko.dev.domain.repository.StscIlcsResultRepository;
import makko.dev.domain.repository.PlagiarismMatchRepository;
import makko.dev.domain.repository.MatchedSegmentRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList; // ✅ CHỈ THÊM: Cho List mới
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors; // ✅ CHỈ THÊM: Cho stream mapping

@Service
public class DetectTokenClonesUseCase {

    private static final Logger log = LoggerFactory.getLogger(DetectTokenClonesUseCase.class);

    private final CodeSnippetRepository snippetRepository;
    private final StscIlcsResultRepository stscIlcsResultRepository;
    private final TokenCloneDetectionService cloneDetectionService;
    private final PlagiarismMatchRepository plagiarismMatchRepository;
    private final MatchedSegmentRepository matchedSegmentRepository;

    public DetectTokenClonesUseCase(
            CodeSnippetRepository snippetRepository,
            StscIlcsResultRepository stscIlcsResultRepository,
            TokenCloneDetectionService cloneDetectionService,
            PlagiarismMatchRepository plagiarismMatchRepository,
            MatchedSegmentRepository matchedSegmentRepository) {
        this.snippetRepository = snippetRepository;
        this.stscIlcsResultRepository = stscIlcsResultRepository;
        this.cloneDetectionService = cloneDetectionService;
        this.plagiarismMatchRepository = plagiarismMatchRepository;
        this.matchedSegmentRepository = matchedSegmentRepository;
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

                        // ✅ FIX: Chuẩn hoá thứ tự cặp snippet (ID nhỏ hơn luôn là first) để khớp
                        // với unique key uq_stsc_pair_algo và với PlagiarismMatch/MatchedSegment.
                        boolean isSnippet1First = snippet1.getCodeId() < snippet2.getCodeId();
                        CodeSnippet resultFirst = isSnippet1First ? snippet1 : snippet2;
                        CodeSnippet resultSecond = isSnippet1First ? snippet2 : snippet1;

                        StscIlcsResult result = StscIlcsResult.builder()
                                .firstSnippet(resultFirst)
                                .secondSnippet(resultSecond)
                                .algorithmUsed(AlgorithmUsed.STSC)
                                .longestCommonSubstring(isSnippet1First
                                        ? matches.get(0).previewCode1()
                                        : matches.get(0).previewCode2())
                                .lcsLength(maxMatch)
                                .similarityScore(similarity)
                                .executionTimeMs(executionTimeMs)
                                .iterationCount(matches.size())
                                .build();

                        // ✅ FIX: Gọi lặp không còn lỗi Duplicate entry. Nếu cặp snippet + thuật toán
                        // đã có kết quả STSC thì cập nhật bản ghi cũ (giữ nguyên stsc_ilcs_id).
                        Optional<StscIlcsResult> existingResult = stscIlcsResultRepository
                                .findBySnippetPairAndAlgorithm(
                                        resultFirst.getCodeId(), resultSecond.getCodeId(), AlgorithmUsed.STSC);
                        if (existingResult.isPresent()) {
                            result.setStscIlcsId(existingResult.get().getStscIlcsId());
                            stscIlcsResultRepository.save(result);
                            log.info("Updated existing STSC result {} for snippets {} and {}",
                                    result.getStscIlcsId(), resultFirst.getCodeId(), resultSecond.getCodeId());
                        } else {
                            stscIlcsResultRepository.save(result);
                            log.info("Saved new STSC result for snippets {} and {}",
                                    resultFirst.getCodeId(), resultSecond.getCodeId());
                        }

                        // ✅ THÊM 3: Lưu kết quả tổng hợp vào bảng PlagiarismMatch
                        saveToPlagiarismMatch(snippet1, snippet2, matches);

                        // ✅ MỚI: Lưu chi tiết từng đoạn trùng vào bảng MatchedSegment
                        saveMatchedSegments(snippet1, snippet2, matches);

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
     * ✅ Phương thức mới để ánh xạ và lưu dữ liệu chi tiết vào bảng matched_segments
     */
    private void saveMatchedSegments(CodeSnippet snippet1, CodeSnippet snippet2, List<CloneMatch> matches) {
        // Đảm bảo snippet có ID nhỏ hơn luôn là first (giống logic ở saveToPlagiarismMatch)
        CodeSnippet first = snippet1.getCodeId() < snippet2.getCodeId() ? snippet1 : snippet2;
        CodeSnippet second = snippet1.getCodeId() < snippet2.getCodeId() ? snippet2 : snippet1;

        boolean isFirstSnippet1 = first.getCodeId().equals(snippet1.getCodeId());

        // ✅ CHỈ THÊM: Ước lượng tổng số token để tính similarity_score riêng cho từng đoạn
        int totalTokens1 = Math.max(1, first.getNormalizedContent() != null ? first.getNormalizedContent().split("\\s+").length : 0);
        int totalTokens2 = Math.max(1, second.getNormalizedContent() != null ? second.getNormalizedContent().split("\\s+").length : 0);

        // ✅ FIX: Tái sử dụng các segment STSC đã có cho cặp snippet này để gọi lặp
        // không sinh thêm bản ghi trùng; segment dư thừa sẽ được dọn ở cuối phương thức.
        List<MatchedSegment> existingSegments = matchedSegmentRepository
                .findBySnippetPair(first.getCodeId(), second.getCodeId())
                .stream()
                .filter(seg -> seg.getMatchType() == MatchType.STSC)
                .sorted(java.util.Comparator.comparing(MatchedSegment::getSegmentOrder,
                        java.util.Comparator.nullsLast(Integer::compareTo)))
                .collect(Collectors.toList());

        List<MatchedSegment> toSave = new ArrayList<>();
        for (int i = 0; i < matches.size(); i++) {
            CloneMatch match = matches.get(i);
            MatchedSegment segment = (i < existingSegments.size())
                    ? existingSegments.get(i)
                    : new MatchedSegment();
            boolean isNewSegment = segment.getSegmentId() == null;

            segment.setFirstSnippet(first);
            segment.setSecondSnippet(second);

            // Ánh xạ số dòng chính xác dựa trên việc snippet nào được chọn làm 'first'
            if (isFirstSnippet1) {
                segment.setStartLineFirst(match.startLine1());
                segment.setEndLineFirst(match.endLine1());
                segment.setStartLineSecond(match.startLine2());
                segment.setEndLineSecond(match.endLine2());
            } else {
                segment.setStartLineFirst(match.startLine2());
                segment.setEndLineFirst(match.endLine2());
                segment.setStartLineSecond(match.startLine1());
                segment.setEndLineSecond(match.endLine1());
            }

            segment.setMatchedLength(match.tokenLength());

            // Lưu ý: Nếu enum MatchType của bạn viết thường (ví dụ: stsc), hãy đổi thành MatchType.valueOf("stsc")
            segment.setMatchType(MatchType.STSC);

            segment.setSegmentOrder(i + 1);

            // ✅ CHỈ THÊM: Lấp đầy segment_order_secondary bằng độ dài token (dùng để Tie-breaking khi sort)
            segment.setSegmentOrderSecondary(match.tokenLength());

            // Chỉ segment mới mới cần trạng thái mặc định; segment cũ giữ nguyên xác nhận của người dùng.
            if (isNewSegment) {
                segment.setIsConfirmed(false);
            }

            // ✅ CHỈ THÊM: Tính similarity_score riêng cho đoạn clone này
            double segmentSimScore = (2.0 * match.tokenLength()) / (totalTokens1 + totalTokens2);
            segment.setSimilarityScore(BigDecimal.valueOf(Math.min(segmentSimScore, 1.0)).setScale(4, RoundingMode.HALF_UP));

            // ✅ CHỈ THÊM: Fallback cho Column (Số cột) vì Lexer hiện tại chưa trả về số cột
            // Gán 1 và 9999 để Frontend hiểu là highlight bao trùm toàn bộ các dòng bị trùng
            segment.setStartColumnFirst(1);
            segment.setEndColumnFirst(9999);
            segment.setStartColumnSecond(1);
            segment.setEndColumnSecond(9999);

            // Lưu đoạn code xem trước vào notes để UI có thể hiển thị highlight
            String preview1 = isFirstSnippet1 ? match.previewCode1() : match.previewCode2();
            String preview2 = isFirstSnippet1 ? match.previewCode2() : match.previewCode1();
            segment.setNotes(String.format("Preview First: %s\nPreview Second: %s", preview1, preview2));

            if (isNewSegment) {
                segment.setCreatedAt(LocalDateTime.now());
            }
            segment.setUpdatedAt(LocalDateTime.now());

            toSave.add(segment);
        }

        if (!toSave.isEmpty()) {
            matchedSegmentRepository.saveAll(toSave);
        }

        // Nếu lần chạy này phát hiện ít đoạn hơn lần trước, xoá các segment STSC dư thừa.
        for (int i = matches.size(); i < existingSegments.size(); i++) {
            matchedSegmentRepository.deleteById(existingSegments.get(i).getSegmentId());
        }

        log.debug("Saved/updated {} matched segments for snippets {} and {}", matches.size(), first.getCodeId(), second.getCodeId());
    }

    /**
     * ✅ Phương thức để ánh xạ và lưu dữ liệu tổng hợp vào bảng PlagiarismMatch
     */
    private void saveToPlagiarismMatch(CodeSnippet snippet1, CodeSnippet snippet2, List<CloneMatch> matches) {

        // ✅ FIX 1: Đảm bảo ID nhỏ hơn luôn là firstSnippet để thỏa mãn CHECK (snippet_first_id < snippet_second_id)
        CodeSnippet first = snippet1.getCodeId() < snippet2.getCodeId() ? snippet1 : snippet2;
        CodeSnippet second = snippet1.getCodeId() < snippet2.getCodeId() ? snippet2 : snippet1;

        // Log debug để xác minh chính xác ID nào đang được truyền vào DB
        log.debug("Saving PlagiarismMatch: firstId={}, secondId={}", first.getCodeId(), second.getCodeId());

        // Tổng số token khớp nhau từ tất cả các đoạn clone tìm được giữa 2 snippet
        int totalMatchedTokens = matches.stream().mapToInt(CloneMatch::tokenLength).sum();

        // Ước lượng tổng số token dựa trên normalized content
        int totalTokens1 = Math.max(1, first.getNormalizedContent() != null ? first.getNormalizedContent().split("\\s+").length : 0);
        int totalTokens2 = Math.max(1, second.getNormalizedContent() != null ? second.getNormalizedContent().split("\\s+").length : 0);

        // ✅ FIX 2: Giới hạn cứng (cap) tỷ lệ phần trăm tối đa ở 100.00
        double simFirstPctVal = Math.min(100.0, (double) totalMatchedTokens / totalTokens1 * 100);
        double simSecondPctVal = Math.min(100.0, (double) totalMatchedTokens / totalTokens2 * 100);

        BigDecimal simFirstPct = BigDecimal.valueOf(simFirstPctVal).setScale(2, RoundingMode.HALF_UP);
        BigDecimal simSecondPct = BigDecimal.valueOf(simSecondPctVal).setScale(2, RoundingMode.HALF_UP);

        // Similarity tổng thể dựa trên Dice coefficient * 100
        BigDecimal diceScore = calculateSimilarity(first, second, totalMatchedTokens);
        BigDecimal overallSimPct = diceScore.multiply(BigDecimal.valueOf(100)).setScale(2, RoundingMode.HALF_UP);

        // Đảm bảo overallSimPct không vượt quá 100.00
        if (overallSimPct.compareTo(BigDecimal.valueOf(100)) > 0) {
            overallSimPct = BigDecimal.valueOf(100.00);
        }

        PlagiarismMatch pMatch = new PlagiarismMatch();
        pMatch.setFirstSnippet(first);
        pMatch.setSecondSnippet(second);
        pMatch.setTotalTokensFirst(totalTokens1);
        pMatch.setTotalTokensSecond(totalTokens2);
        pMatch.setMatchedTokens(totalMatchedTokens);
        pMatch.setSimilarityPercentage(overallSimPct);
        pMatch.setSimilarityFirstPercentage(simFirstPct);
        pMatch.setSimilaritySecondPercentage(simSecondPct);
        pMatch.setMatchMethodsUsed("STSC_TOKEN_BASED");
        pMatch.setSeverityLevel(determineSeverity(overallSimPct));
        pMatch.setIsReviewed(false);
        pMatch.setComparedAt(LocalDateTime.now());
        pMatch.setCreatedAt(LocalDateTime.now());

        // Kiểm tra xem cặp snippet này đã tồn tại trong DB chưa để tránh duplicate, nếu có thì update
        Optional<PlagiarismMatch> existingMatch = plagiarismMatchRepository.findBySnippetPair(first.getCodeId(), second.getCodeId());
        if (existingMatch.isPresent()) {
            pMatch.setPlagiarismMatchesId(existingMatch.get().getPlagiarismMatchesId());
            plagiarismMatchRepository.update(pMatch);
            log.debug("Updated existing PlagiarismMatch for snippets {} and {}", first.getCodeId(), second.getCodeId());
        } else {
            plagiarismMatchRepository.save(pMatch);
            log.debug("Saved new PlagiarismMatch for snippets {} and {}", first.getCodeId(), second.getCodeId());
        }
    }

    /**
     * ✅ Phương thức hỗ trợ xác định mức độ nghiêm trọng dựa trên tỷ lệ phần trăm
     */
    private Severity determineSeverity(BigDecimal similarityPercentage) {
        double score = similarityPercentage.doubleValue();
        if (score >= 80.0) {
            return Severity.critical;
        } else if (score >= 60.0) {
            return Severity.high;
        } else if (score >= 40.0) {
            return Severity.medium;
        } else {
            return Severity.low;
        }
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

    // =========================================================================
    // ✅ CHỈ THÊM: Phương thức mới để lấy dữ liệu Highlight trả về cho Frontend
    // =========================================================================
    /**
     * Lấy dữ liệu chi tiết kèm thông tin highlight cho một cặp snippet cụ thể.
     * Phương thức này sẽ được gọi bởi Controller khi người dùng xem chi tiết báo cáo đạo văn.
     *
     * @param firstSnippetId  ID của snippet thứ nhất
     * @param secondSnippetId ID của snippet thứ hai
     * @return Danh sách 2 đối tượng DTO chứa thông tin code gốc và các khoảng dòng cần highlight
     */
    public List<PlagiarismHighlightDTO> getHighlightData(Integer firstSnippetId, Integer secondSnippetId) {
        List<PlagiarismHighlightDTO> result = new ArrayList<>();

        // 1. Lấy thông tin 2 snippet (Sử dụng method findById tiêu chuẩn của Spring Data JPA)
        CodeSnippet snippet1 = snippetRepository.findById(firstSnippetId)
                .orElseThrow(() -> new RuntimeException("Không tìm thấy snippet với ID: " + firstSnippetId));
        CodeSnippet snippet2 = snippetRepository.findById(secondSnippetId)
                .orElseThrow(() -> new RuntimeException("Không tìm thấy snippet với ID: " + secondSnippetId));

        // 2. Lấy danh sách các đoạn trùng (Matched Segments) giữa 2 snippet này
        List<MatchedSegment> segments = matchedSegmentRepository.findBySnippetPair(firstSnippetId, secondSnippetId);

        // 3. Ánh xạ dữ liệu cho Snippet 1
        PlagiarismHighlightDTO dto1 = new PlagiarismHighlightDTO();
        dto1.setSnippetId(snippet1.getCodeId());
        dto1.setStudentName(snippet1.getStudentName());
        dto1.setFileName(snippet1.getFileName());
        dto1.setRawContent(snippet1.getRawContent());

        List<PlagiarismHighlightDTO.HighlightRange> ranges1 = segments.stream()
                .map(seg -> new PlagiarismHighlightDTO.HighlightRange(
                        seg.getStartLineFirst(),
                        seg.getEndLineFirst(),
                        seg.getMatchType() != null ? seg.getMatchType().name() : "UNKNOWN"
                ))
                .collect(Collectors.toList());
        dto1.setHighlights(ranges1);
        result.add(dto1);

        // 4. Ánh xạ dữ liệu cho Snippet 2
        PlagiarismHighlightDTO dto2 = new PlagiarismHighlightDTO();
        dto2.setSnippetId(snippet2.getCodeId());
        dto2.setStudentName(snippet2.getStudentName());
        dto2.setFileName(snippet2.getFileName());
        dto2.setRawContent(snippet2.getRawContent());

        List<PlagiarismHighlightDTO.HighlightRange> ranges2 = segments.stream()
                .map(seg -> new PlagiarismHighlightDTO.HighlightRange(
                        seg.getStartLineSecond(),
                        seg.getEndLineSecond(),
                        seg.getMatchType() != null ? seg.getMatchType().name() : "UNKNOWN"
                ))
                .collect(Collectors.toList());
        dto2.setHighlights(ranges2);
        result.add(dto2);

        return result;
    }

    // =========================================================================
    // ✅ CHỈ THÊM: Phương thức dọn dẹp dữ liệu cũ bị NULL bằng thuần Java
    // =========================================================================
    /**
     * Quét toàn bộ bảng matched_segments. Nếu phát hiện trường column hoặc secondary bị NULL,
     * sẽ tự động gán giá trị mặc định (fallback) và cập nhật lại vào database.
     * Chỉ cần gọi method này 1 lần duy nhất để dọn dẹp dữ liệu lịch sử.
     */
    @Transactional
    public void fixExistingNullColumns() {
        log.info("🔍 Bắt đầu quét và cập nhật các bản ghi MatchedSegment bị NULL bằng Java...");

        // 1. Lấy tất cả bản ghi từ database (cần MatchedSegmentRepository.findAll() đã được implement đúng)
        List<MatchedSegment> allSegments = matchedSegmentRepository.findAll();
        int updatedCount = 0;

        // 2. Duyệt và kiểm tra từng bản ghi
        for (MatchedSegment seg : allSegments) {
            boolean isUpdated = false;

            // Nếu các trường column đang bị NULL, ta gán giá trị fallback (1 và 9999)
            if (seg.getStartColumnFirst() == null) {
                seg.setStartColumnFirst(1);
                seg.setEndColumnFirst(9999);
                seg.setStartColumnSecond(1);
                seg.setEndColumnSecond(9999);
                isUpdated = true;
            }

            // Nếu segment_order_secondary bị NULL, ta gán bằng matched_length
            if (seg.getSegmentOrderSecondary() == null && seg.getMatchedLength() != null) {
                seg.setSegmentOrderSecondary(seg.getMatchedLength());
                isUpdated = true;
            }

            // Nếu similarity_score bị NULL, ta tính toán lại dựa trên độ dài match
            if (seg.getSimilarityScore() == null && seg.getMatchedLength() != null) {
                int total1 = seg.getFirstSnippet().getNormalizedContent() != null
                        ? Math.max(1, seg.getFirstSnippet().getNormalizedContent().split("\\s+").length) : 1;
                int total2 = seg.getSecondSnippet().getNormalizedContent() != null
                        ? Math.max(1, seg.getSecondSnippet().getNormalizedContent().split("\\s+").length) : 1;

                double score = (2.0 * seg.getMatchedLength()) / (total1 + total2);
                seg.setSimilarityScore(BigDecimal.valueOf(Math.min(score, 1.0)).setScale(4, RoundingMode.HALF_UP));
                isUpdated = true;
            }

            // 3. Nếu có thay đổi, gọi method update của Repository để lưu xuống DB
            if (isUpdated) {
                matchedSegmentRepository.update(seg);
                updatedCount++;
            }
        }

        log.info("✅ Hoàn tất! Đã tự động cập nhật Java cho {} bản ghi bị NULL.", updatedCount);
    }
}