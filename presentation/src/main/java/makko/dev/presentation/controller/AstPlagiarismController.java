package makko.dev.presentation.controller;

import makko.dev.application.usecase.plagiarism.DetectAstPlagiarismUseCase;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;

@RestController
@RequestMapping("/api/v1/plagiarism/ast")
public class AstPlagiarismController {

    private final DetectAstPlagiarismUseCase detectAstPlagiarismUseCase;

    public AstPlagiarismController(DetectAstPlagiarismUseCase detectAstPlagiarismUseCase) {
        this.detectAstPlagiarismUseCase = detectAstPlagiarismUseCase;
    }

    /**
     * POST /api/v1/plagiarism/ast/detect?assignmentId=ASSIGNMENT_001&threshold=0.4
     */
    @PostMapping("/detect")
    public ResponseEntity<DetectAstPlagiarismUseCase.PlagiarismReport> detect(
            @RequestParam String assignmentId,
            @RequestParam(required = false, defaultValue = "0.40") BigDecimal threshold) {

        DetectAstPlagiarismUseCase.PlagiarismReport report =
                detectAstPlagiarismUseCase.execute(assignmentId, threshold);

        return ResponseEntity.ok(report);
    }
}