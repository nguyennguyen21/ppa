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
        String actorType
) {}