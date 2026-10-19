package makko.dev.presentation.controller;

import makko.dev.application.usecase.plagiarism.DetectTokenClonesUseCase;
import makko.dev.application.dto.response.TokenCloneDetectionResponse;
import jakarta.validation.constraints.NotBlank;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/plagiarism")
public class PlagiarismDetectionController {

    private static final Logger log = LoggerFactory.getLogger(PlagiarismDetectionController.class);

    private final DetectTokenClonesUseCase detectTokenClonesUseCase;

    // ✅ Constructor Injection (Best Practice)
    public PlagiarismDetectionController(DetectTokenClonesUseCase detectTokenClonesUseCase) {
        this.detectTokenClonesUseCase = detectTokenClonesUseCase;
    }

    /**
     * Endpoint kích hoạt quá trình phát hiện đạo văn dựa trên Token (SimpleCC)
     * cho tất cả các bài nộp trong một assignment.
     *
     * @param assignmentId Mã định danh của bài tập/buổi nộp bài
     * @return Kết quả thực thi (Thành công hoặc Thất bại)
     */
    @PostMapping("/assignments/{assignmentId}/detect-token-clones")
    public ResponseEntity<TokenCloneDetectionResponse> detectTokenClones(
            @PathVariable @NotBlank(message = "Assignment ID không được để trống") String assignmentId) {

        log.info("🚀 Received API request to detect token clones for assignment: {}", assignmentId);

        try {
            // 1. Gọi Use Case (Logic nghiệp vụ đã được bạn viết hoàn chỉnh)
            detectTokenClonesUseCase.executeForAssignment(assignmentId);

            // 2. Trả về phản hồi thành công
            return ResponseEntity.ok(TokenCloneDetectionResponse.success(assignmentId));

        } catch (IllegalArgumentException e) {
            // Xử lý lỗi dữ liệu đầu vào không hợp lệ
            log.warn("⚠️ Invalid assignment ID provided: {}", assignmentId, e);
            return ResponseEntity.badRequest()
                    .body(TokenCloneDetectionResponse.error(assignmentId, e.getMessage()));

        } catch (Exception e) {
            // Xử lý lỗi hệ thống không mong muốn
            log.error("❌ Unexpected error during token clone detection for assignment: {}", assignmentId, e);
            return ResponseEntity.internalServerError()
                    .body(TokenCloneDetectionResponse.error(assignmentId, "Lỗi hệ thống: " + e.getMessage()));
        }
    }
}