package makko.dev.application.dto.response;

import java.util.List;

public record BatchUploadResponse(
        int totalFiles,
        int successCount,
        int failedCount,
        List<UploadResult> results
) {
    public record UploadResult(
            Integer codeId,
            String fileName,
            String studentName,
            String status,
            String message
    ) {}
}