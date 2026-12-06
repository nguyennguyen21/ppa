# Sơ đồ tuần tự (Sequence Diagram) hệ thống PPA

Tệp sơ đồ chỉnh sửa được bằng diagrams.net: [`sequence-diagrams.drawio`](sequence-diagrams.drawio). Tệp có 6 trang, mỗi trang là một Sequence Diagram UML riêng. Mở bằng **File → Open From → Device**.

## Danh mục sơ đồ

| Mã | Tên sơ đồ | Luồng chính | Thành phần mã nguồn tiêu biểu |
|---|---|---|---|
| SD01 | Tiếp nhận và lưu bài nộp | Giảng viên tải tệp/ZIP; hệ thống kiểm tra, nhận diện ngôn ngữ, tạo Actor và CodeSnippet, trả kết quả từng tệp. | `UploadCodeFileController`, `UploadCodeFileUseCase`, `ActorRepository`, `CodeSnippetRepository` |
| SD02 | Tạo job, xử lý nền và SSE | UI gửi yêu cầu; job được lưu trạng thái QUEUED; worker nhận job, chạy nền và đẩy trạng thái qua SSE. | `AnalysisJobController`, `AnalysisJobService`, `AnalysisJobWorker`, `AnalysisJobSseRegistry` |
| SD03 | Tính độ tương đồng | Nạp các snippet cùng assignment; so sánh từng cặp khi có metrics; tổng hợp điểm thành phần và kết quả. | `CalculateSimilarityUseCase`, `SimilarityCalculationService`, `CodeSnippetRepository`, `CodeFeatureMetricsRepository` |
| SD04 | Nhận diện nguồn gốc và highlight | Đọc kết quả phân loại mới nhất; nếu thiếu/cũ thì phân loại on-demand; xác định dòng nghi vấn và trả dữ liệu highlight. | `AiHighlightController`, `AiHighlightService`, `AiOriginClassificationService`, `WekaClassificationService`, `AiLineDetectionService` |
| SD05 | Huấn luyện và đánh giá mô hình | Export dataset; chia fit/validation/test; chọn feature, hiệu chỉnh threshold, train/evaluate, lưu model và metadata, cập nhật phân loại. | `MlPipelineController`, `RunMlPipelineUseCase`, `MlExportService`, `WekaClassificationService` |
| SD06 | Điều chỉnh nhãn và phân loại lại | Đổi nhãn actor đơn lẻ/hàng loạt; sau đó gọi reclassify để cập nhật dự đoán theo model hiện tại. | `ActorController`, `ActorService`, `MlPipelineController`, `AiOriginClassificationService` |

## Ghi chú mô hình hóa

- Các sơ đồ mô tả những luồng đã đối chiếu với controller/use case/service hiện có, không phải mô tả một kiến trúc giả định.
- SD02 mô tả job phân tích bất đồng bộ với ba loại `SIMILARITY`, `TOKEN_CLONE`, `AST`. Worker polling hàng đợi theo chu kỳ; SSE phát các trạng thái `QUEUED`, `RUNNING`, `COMPLETED` hoặc `FAILED` (có thể quay lại `QUEUED` khi retry).
- SD03 là luồng tính tương đồng được gọi bên trong job `SIMILARITY`. Endpoint đồng bộ `/api/v1/similarity/calculate/{assignmentId}` vẫn tồn tại; sơ đồ ưu tiên mô tả luồng job nền vì đây là luồng điều phối hiện tại có trạng thái/SSE.
- SD04: mô hình phân loại tổng thể mức snippet sử dụng Weka khi model sẵn sàng. Phát hiện dòng nghi vấn hiện dùng `AiLineDetectionService`; trạng thái API cũng phân biệt rõ model dòng đã load và phát hiện dòng có đang dùng model hay không. Không diễn giải highlight heuristic thành một mô hình line-level đã được huấn luyện/đánh giá.
- SD05: endpoint `/api/v1/ml/run` trả `CompletableFuture` và pipeline chạy qua executor bất đồng bộ. Line-level model hiện đang bị vô hiệu hóa trong pipeline do chưa có dữ liệu gán nhãn từng dòng; phần phát hiện dòng hiện dùng heuristic.
- SD06: đổi nhãn Actor không tự động gọi phân loại lại trong cùng request. Người vận hành gọi `/api/v1/ml/reclassify` riêng để phân loại lại các snippet đã xử lý thuộc assignment.
- Sinh viên được xem là chủ thể dữ liệu bài nộp, không phải lifeline/actor tương tác trực tiếp trong các luồng hiện tại.

## Cách đưa vào báo cáo KLTN

1. Mở `sequence-diagrams.drawio` bằng https://app.diagrams.net/.
2. Chọn đúng trang SD01–SD06 ở thanh tab phía dưới.
3. Dùng **File → Export as → PNG** hoặc **PDF**; nên xuất từng trang riêng để chữ không quá nhỏ.
4. Đặt tên hình theo mã sơ đồ, ví dụ: “Hình 3.x. Sơ đồ tuần tự tiếp nhận bài nộp mã nguồn”.


## Các sơ đồ UML bổ sung

Sơ đồ Activity, Class, Component và Deployment có thể mở tại [uml-drawio/README.md](uml-drawio/README.md).
