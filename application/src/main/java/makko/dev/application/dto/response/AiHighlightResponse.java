package makko.dev.application.dto.response;

import java.util.List;

/**
 * Ket qua highlight AI cho mot snippet hoac mot doan code dan truc tiep.
 *
 * <p>Cac truong thong tin bo sung giup client phan biet:</p>
 * <ul>
 *   <li>{@code originSource}: {@code stored} (lay tu DB), {@code model}
 *       (du doan on-the-fly), {@code unknown} (model chua san sang).</li>
 *   <li>{@code aiProbability}: xac suat AI rieng, khong bi tron voi
 *       {@code max(prob)}.</li>
 *   <li>{@code uncertain}: P(AI) nam trong khoang khong chac chan.</li>
 *   <li>{@code lineModelUsed}: dong suspicious duoc cham bang model hay
 *       chi bang heuristic.</li>
 * </ul>
 */
public record AiHighlightResponse(
        Integer codeId,
        String overallPrediction,        // human / ai / trung gian / unknown
        Double overallConfidence,        // do tin cay cua nhan du doan (max prob)
        Double heuristicScore,           // diem heuristic/model cua snippet
        int totalLines,
        int suspiciousLineCount,
        List<LineSuspicion> suspiciousLines,
        String originSource,
        Double aiProbability,
        String modelVersion,
        boolean uncertain,
        boolean lineModelUsed
) {
    public record LineSuspicion(int lineNumber, double score, String reason, String lineText,
                                String scoreSource) {
        /** Tuong thich nguoc cho client/test chi biet 4 truong. */
        public LineSuspicion(int lineNumber, double score, String reason, String lineText) {
            this(lineNumber, score, reason, lineText, "heuristic");
        }
    }
}
