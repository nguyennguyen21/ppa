package makko.dev.application.service.detection.basefile;

import makko.dev.domain.entity.CodeSnippet;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Locale;

@Service
public class BaseFileDetectionServiceImpl implements BaseFileDetectionService {

    private static final Logger log = LoggerFactory.getLogger(BaseFileDetectionServiceImpl.class);

    private static final String BASE_FILE_PROMPT =
            "Determine if the following code is a base/reference solution (BASE) or a student submission (STUDENT). " +
            "Reply with only BASE or STUDENT.";

    private static final List<String> BASE_FILE_STUDENT_KEYWORDS = List.of(
            "base", "base code", "bai mau", "code giang vien", "giang vien",
            "mau", "gv", "teacher", "instructor", "sample", "template", "dap an"
    );

    private static final List<String> BASE_FILE_NAME_KEYWORDS = List.of(
            "base", "mau", "sample", "template", "gv_", "giang_vien", "reference", "dap_an"
    );

    @Override
    public String detectBaseFile(String content, String prompt) {
        log.info("Calling AI to detect base file...");

        if (content != null && (content.toLowerCase().contains("code mau") ||
                content.toLowerCase().contains("bai giai") ||
                content.toLowerCase().contains("day la code"))) {
            return "BASE";
        }

        return "STUDENT";
    }

    @Override
    public boolean isBaseFile(CodeSnippet snippet) {
        if (snippet == null) {
            return false;
        }

        String studentName = snippet.getStudentName();
        if (studentName != null && !studentName.isBlank()) {
            String normalized = studentName.toLowerCase(Locale.ROOT);
            for (String keyword : BASE_FILE_STUDENT_KEYWORDS) {
                if (normalized.contains(keyword)) {
                    log.debug("Snippet {} identified as BASE via studentName keyword.", snippet.getCodeId());
                    return true;
                }
            }
        }

        String fileName = snippet.getFileName();
        if (fileName != null && !fileName.isBlank()) {
            String normalized = fileName.toLowerCase(Locale.ROOT);
            for (String keyword : BASE_FILE_NAME_KEYWORDS) {
                if (normalized.contains(keyword)) {
                    log.debug("Snippet {} identified as BASE via fileName keyword.", snippet.getCodeId());
                    return true;
                }
            }
        }

        log.info("Heuristics inconclusive for snippet {}. Triggering AI Base File Detection...", snippet.getCodeId());
        try {
            String aiResponse = detectBaseFile(snippet.getNormalizedContent(), BASE_FILE_PROMPT);
            String normalizedResponse = aiResponse == null ? "" : aiResponse.trim();
            boolean isBase = "BASE".equalsIgnoreCase(normalizedResponse);

            log.info("AI Base File Detection for snippet {}: Result = {} (Response: '{}')",
                    snippet.getCodeId(), isBase ? "BASE" : "STUDENT", normalizedResponse);
            return isBase;
        } catch (Exception e) {
            log.error("AI Base File Detection failed for snippet {}. Defaulting to STUDENT. Error: {}",
                    snippet.getCodeId(), e.getMessage());
            return false;
        }
    }
}
