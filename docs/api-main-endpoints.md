# Bảng các API chính của hệ thống PPA

Tài liệu này tổng hợp các API REST và SSE đang được khai báo trong backend Spring Boot, đồng thời đối chiếu với các hàm gọi API ở `ppa_fe/src/lib/api.ts`. Các API dưới đây được chọn theo luồng tiếp nhận bài nộp, xử lý và theo dõi phân tích, truy xuất kết quả tương đồng và xem thông tin nhận diện mã nguồn AI.

## 1. Bảng tổng hợp 10 API chính

| STT | Endpoint | Phương thức | Đầu vào | Đầu ra | Chức năng |
|---:|---|---|---|---|---|
| 1 | `/api/v1/snippets/upload` | `POST` | `multipart/form-data`: `files` (một hoặc nhiều tệp mã nguồn), `assignmentId` (bắt buộc), `studentName`, `submissionBatch`, `language`, `algorithmName`, `actorType`, `labelByFileName` (tùy chọn). | `BatchUploadResponse`: `totalFiles`, `successCount`, `failedCount`, `results`; mỗi phần tử gồm `codeId`, `fileName`, `studentName`, `status`, `message`. | Tiếp nhận tệp mã nguồn, lưu bài nộp và trả trạng thái xử lý từng tệp. |
| 2 | `/api/v1/jobs/analysis` | `POST` | JSON: `assignmentId` (mã bài tập), `type` (`SIMILARITY`, `TOKEN_CLONE` hoặc `AST`), `threshold` (ngưỡng AST, tùy chọn, từ 0 đến 1). | HTTP `202 Accepted`; `AnalysisJobResponse` gồm `jobId`, `assignmentId`, `type`, `status`, `attempts`, `threshold`, `createdAt` và các thông tin trạng thái khác. | Đưa yêu cầu phân tích vào hàng đợi để backend xử lý bất đồng bộ. |
| 3 | `/api/v1/jobs/analysis/{jobId}` | `GET` | Tham số đường dẫn `jobId` nhận từ API tạo tác vụ. | `AnalysisJobResponse`: mã tác vụ, loại phân tích, trạng thái, số lần chạy, kết quả `result` khi hoàn tất, `errorMessage` nếu thất bại, thời điểm tạo/bắt đầu/kết thúc và `terminal`. | Truy vấn trạng thái và kết quả của một tác vụ phân tích. |
| 4 | `/api/v1/jobs/analysis/{jobId}/events` | `GET` (SSE) | Tham số đường dẫn `jobId`. | Luồng sự kiện `job` với dữ liệu là `AnalysisJobResponse`; gửi trạng thái cập nhật và sự kiện cuối khi tác vụ hoàn tất hoặc thất bại. | Cập nhật tiến độ tác vụ theo thời gian thực trên giao diện. |
| 5 | `/api/v1/snippets/assignments/{assignmentId}/progress` | `GET` (SSE) | Tham số đường dẫn `assignmentId`. | Luồng sự kiện `progress` chứa ảnh chụp tiến độ xử lý các snippet; sự kiện cuối có `done = true`. | Theo dõi tiến độ tiền xử lý và trích xuất thông tin của các tệp trong bài tập. |
| 6 | `/api/v1/similarity/results/{assignmentId}` | `GET` | `assignmentId` trên đường dẫn; `page` và `size` là tham số phân trang tùy chọn (mặc định `0`). | `SimilarityCalculationResponse`: `success`, `message`, `assignmentId`, `totalComparisons`, `plagiarismDetected`, `pairs`, `executedAt`. Mỗi cặp có hai `snippetId`, hai tên người nộp, điểm tương đồng tổng hợp và thành phần, `severity`, `matchingSegmentsCount`. | Lấy kết quả so sánh mã nguồn của các bài nộp thuộc một bài tập. Backend ưu tiên dữ liệu cache và có thể tính lại khi cần. |
| 7 | `/api/v1/ai/snippets/{codeId}/highlight` | `GET` | `codeId` trên đường dẫn; `threshold` tùy chọn (mặc định `0.5`). | `AiHighlightResponse`: `overallPrediction`, `overallConfidence`, `heuristicScore`, `totalLines`, `suspiciousLineCount`, `suspiciousLines`, `originSource`, `aiProbability`, `modelVersion`, `uncertain`, `lineModelUsed`. Mỗi dòng nghi vấn có `lineNumber`, `score`, `reason`, `lineText`. | Lấy kết quả nhận diện nguồn gốc và thông tin các dòng mã cần chú ý của một bài nộp đã lưu. |
| 8 | `/api/v1/ai/highlights` | `GET` | Query `codeIds` là danh sách ID phân cách bằng dấu phẩy; `threshold` tùy chọn (mặc định `0.5`). Tối đa 200 ID mỗi lần gọi. | Danh sách `AiHighlightResponse`, tương ứng với các snippet tìm được. | Lấy kết quả tô sáng cho nhiều bài nộp trong một request, giảm số lần gọi API từ giao diện. |
| 9 | `/api/v1/similarity/ai-match/{codeId}` | `GET` | `codeId` của bài nộp cần tìm mã AI tham chiếu tương đồng nhất. | `AiReferenceMatchResponse`: `found`, `codeId`, `aiCodeId`, `aiFileName`, `overallSimilarity`, `winnowingSimilarity`, `tfidfSimilarity`, `structuralSimilarity`, `severity`, `matchingSegmentsCount`, `highSimilarity`, `threshold`. | Tìm mẫu mã nguồn AI tham chiếu giống nhất để giảng viên đối chiếu thêm. |
| 10 | `/api/v1/actors` | `GET` | Không yêu cầu tham số. | Danh sách `ActorResponse`: `actorId`, `actorCode`, `actorType`, `description`, `isActive`, `codeId`, `createdAt`, `updatedAt`. | Lấy thông tin tác nhân/nhãn nguồn gốc gắn với các đoạn mã đã lưu. |

## 2. Luồng gọi API chính

1. Giao diện gửi tệp mã nguồn đến `POST /api/v1/snippets/upload` và nhận danh sách kết quả tiếp nhận.
2. Sau khi có `assignmentId`, giao diện gửi `POST /api/v1/jobs/analysis` với loại tác vụ cần thực hiện. Backend trả `jobId` và HTTP `202 Accepted`.
3. Giao diện sử dụng `GET /api/v1/jobs/analysis/{jobId}/events` để nhận cập nhật trạng thái. Khi cần, giao diện có thể gọi `GET /api/v1/jobs/analysis/{jobId}` để truy vấn lại trạng thái và kết quả.
4. Khi tác vụ hoàn tất, giao diện lấy kết quả so sánh tại `GET /api/v1/similarity/results/{assignmentId}`.
5. Giao diện lấy thông tin nhận diện AI và các dòng mã cần chú ý bằng `GET /api/v1/ai/snippets/{codeId}/highlight` hoặc gọi API batch `GET /api/v1/ai/highlights` cho nhiều bài nộp.
6. Nếu cần đối chiếu với thư viện mã AI tham chiếu, giao diện gọi `GET /api/v1/similarity/ai-match/{codeId}`.

Ngoài luồng tác vụ phân tích bất đồng bộ, backend vẫn có endpoint tính tương đồng đồng bộ `POST /api/v1/similarity/calculate/{assignmentId}`. Endpoint này nhận `assignmentId` trên đường dẫn và trả trực tiếp `SimilarityCalculationResponse` khi xử lý xong.

### 2.1. Tìm mã nguồn trên Internet (query + top-k)

Bật tính năng bằng biến môi trường `PPA_INTERNET_SEARCH_ENABLED=true` (mặc định trong `application.yaml` là `true`). Cấu hình liên quan nằm ở `ppa.internet-search`:

- `max-queries`: số truy vấn sinh ra từ một snippet (mặc định `3`).
- `max-results-per-provider`: số kết quả thô mỗi provider cho mỗi truy vấn (mặc định `5`).
- `max-fetch`: số tài liệu tối đa được tải về để chấm điểm (mặc định `10`).
- `top-k`: số kết quả tốt nhất trả về khi không truyền `topK` (mặc định `10`).

| Endpoint | Phương thức | Đầu vào | Đầu ra | Chức năng |
|---|---|---|---|---|
| `/api/v1/internet-search/snippets/{snippetId}` | `POST` | `snippetId` trên đường dẫn; `topK` tùy chọn (1–50). | `InternetSearchResponse`: `jobId`, `status`, `providers`, `totalQueries`, `totalResults`, `matches[]` (nguồn, repo, file, điểm giống, trích đoạn, URL). | Sinh truy vấn từ snippet, tìm trên GitHub/StackOverflow, tải nội dung, so khớp và lưu job. |
| `/api/v1/internet-search/query` | `GET` | `q` (bắt buộc), `language` tùy chọn, `topK` tùy chọn (1–50). | `InternetQuerySearchResponse`: `query`, `language`, `topK`, `providers`, `totalResults`, `matches[]`. | Tìm trực tiếp theo từ khóa/code, trả top-k kết quả giống nhất; không ghi DB. |
| `/api/v1/internet-search/jobs/{jobId}` | `GET` | `jobId`. | `InternetSearchResponse`. | Lấy lại kết quả một job đã chạy. |
| `/api/v1/internet-search/snippets/{snippetId}/jobs` | `GET` | `snippetId`. | Danh sách `InternetSearchResponse`. | Lịch sử tìm kiếm của một snippet. |

Ví dụ gọi trực tiếp:

```bash
curl -u root:1234 "http://localhost:8080/api/v1/internet-search/query?q=binary%20search&language=cpp&topK=5"
```

Provider mặc định: GitHub Code Search (cần `PPA_GITHUB_TOKEN`) và StackExchange API (không cần token). GitLab mặc định tắt vì API công khai chỉ trả project, không trả mã nguồn.


## 3. Lưu ý khi đưa vào báo cáo

- Bảng mô tả API theo mã nguồn hiện tại; tên trường và kiểu dữ liệu được tổng hợp từ Controller và DTO của backend.
- Hai endpoint SSE trả về luồng sự kiện `text/event-stream`, không phải JSON thông thường.
- `POST /api/v1/jobs/analysis` chỉ xác nhận đã tiếp nhận tác vụ. Kết quả phân tích được lấy sau qua endpoint trạng thái hoặc luồng SSE.
- `overallPrediction` và `aiProbability` là kết quả ước lượng hỗ trợ giảng viên. Các dòng `suspiciousLines` là thông tin cần xem xét; trường `lineModelUsed` cho biết việc chấm điểm dòng có dùng mô hình hay không.
- API hiện được cấu hình cho phép truy cập `/api/**` trong `SecurityConfig`; cần cân nhắc cấu hình xác thực và phân quyền trước khi triển khai trên môi trường có dữ liệu thật.

## 4. Vị trí mã nguồn đối chiếu

| Thành phần | Tệp mã nguồn |
|---|---|
| Tiếp nhận mã nguồn | `presentation/controller/UploadCodeFileController.java` |
| Tác vụ phân tích và SSE | `presentation/controller/AnalysisJobController.java` |
| Tiến độ xử lý snippet | `presentation/controller/SnippetProgressController.java` |
| Kết quả tương đồng và mã AI tham chiếu | `presentation/controller/SimilarityCalculationController.java` |
| Nhận diện AI và tô sáng dòng | `presentation/controller/AiHighlightController.java` |
| DTO phản hồi | `application/dto/request/AnalysisJobRequest.java`, `application/dto/response/AnalysisJobResponse.java`, `application/dto/response/BatchUploadResponse.java`, `application/dto/response/SimilarityCalculationResponse.java`, `application/dto/response/AiHighlightResponse.java`, `application/dto/response/AiReferenceMatchResponse.java` |
| Các hàm gọi API phía giao diện | `ppa_fe/src/lib/api.ts` |
