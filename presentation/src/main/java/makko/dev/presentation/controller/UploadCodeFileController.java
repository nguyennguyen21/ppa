package makko.dev.presentation.controller;

import makko.dev.application.dto.request.UploadCodeFileRequest;
import makko.dev.application.dto.response.BatchUploadResponse;
import makko.dev.application.usecase.snippet.UploadCodeFileUseCase;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@RestController
@RequestMapping("/api/v1/snippets")
public class UploadCodeFileController {

    private final UploadCodeFileUseCase uploadCodeFileUseCase;

    // Constructor Injection (Best Practice)
    public UploadCodeFileController(UploadCodeFileUseCase uploadCodeFileUseCase) {
        this.uploadCodeFileUseCase = uploadCodeFileUseCase;
    }


    @PostMapping("/upload")
    public ResponseEntity<BatchUploadResponse> uploadFiles(
            @RequestParam("files") List<MultipartFile> files,
            @RequestParam(value = "studentName", required = false) String studentName,
            @RequestParam("assignmentId") String assignmentId,
            @RequestParam(value = "submissionBatch", required = false) String submissionBatch,
            @RequestParam(value = "language", required = false) String language,
            @RequestParam(value = "algorithmName", required = false) String algorithmName,
            @RequestParam(value = "actorType", required = false) String actorType,
            @RequestParam(value = "labelByFileName", defaultValue = "false") boolean labelByFileName
    ) {
        UploadCodeFileRequest request = new UploadCodeFileRequest(
                files,
                studentName,
                assignmentId,
                submissionBatch,
                language,
                algorithmName,
                actorType,
                labelByFileName
        );


        BatchUploadResponse response = uploadCodeFileUseCase.execute(request);

        return ResponseEntity.ok(response);
    }
}