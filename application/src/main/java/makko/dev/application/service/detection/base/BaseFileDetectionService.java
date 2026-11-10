package makko.dev.application.service.detection.base;

public interface BaseFileDetectionService {
    /**
     * Phân tích nội dung code để xác định xem đây có phải là code mẫu (Base File) hay không.
     * @param content Nội dung code đã được chuẩn hóa.
     * @param prompt Câu lệnh gợi ý (prompt) dành cho AI.
     * @return "BASE" nếu là code mẫu, "STUDENT" nếu là bài làm sinh viên.
     */
    String detectBaseFile(String content, String prompt);
}