package makko.dev.application.dto.request;

import org.springframework.web.multipart.MultipartFile;
import java.util.List;

public record UploadCodeFileRequest(
        List<MultipartFile> files,
        String studentName,
        String assignmentId,
        String submissionBatch,
        String language,
        String algorithmName,
        String actorType,
        /**
         * Khi true, actorType duoc suy ra tu ten file (AI_*, gpt*, claude*,
         * SV_*, human_*...) thay vi dung chung mot gia tri cho ca batch.
         * Mac dinh false de khong thay doi hanh vi upload cu.
         */
        boolean labelByFileName
) {}