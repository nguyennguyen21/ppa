package makko.dev.application.service.detection.base.impl;

import makko.dev.application.service.detection.base.BaseFileDetectionService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

@Service
public class BaseFileDetectionServiceImpl implements BaseFileDetectionService {

    private static final Logger log = LoggerFactory.getLogger(BaseFileDetectionServiceImpl.class);

    // TODO: Inject AI Client của bạn vào đây (ví dụ: OpenAiClient, GeminiClient, v.v.)
    // private final AiClient aiClient;

    @Override
    public String detectBaseFile(String content, String prompt) {
        log.info("Calling AI to detect base file...");

        // --- GIẢ LẬP AI RESPONSE (Thay thế bằng code gọi API AI thực tế của bạn) ---
        // Ví dụ: String response = aiClient.chatCompletion(prompt + "\n\nCode:\n" + content);

        // Giả lập: Nếu code chứa comment "code mẫu" hoặc "bài giải", AI sẽ trả về BASE
        if (content != null && (content.toLowerCase().contains("code mẫu") ||
                content.toLowerCase().contains("bài giải") ||
                content.toLowerCase().contains("đây là code"))) {
            return "BASE";
        }

        // Mặc định giả lập là STUDENT nếu không tìm thấy dấu hiệu
        return "STUDENT";
        // ----------------------------------------------------------------------------
    }
}