package makko.dev.application.dto.response;

import java.util.List;

public record AiHighlightResponse(
        Integer codeId,
        String overallPrediction,        // human / ai / trung gian
        Double overallConfidence,       // 0.0 - 1.0
        Double heuristicScore,          // line-heuristic snippet score
        int totalLines,
        int suspiciousLineCount,
        List<LineSuspicion> suspiciousLines
) {
    public record LineSuspicion(int lineNumber, double score, String reason, String lineText) {}
}