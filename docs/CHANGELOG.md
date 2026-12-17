Changelog - Dự án PPA
Tài liệu ghi nhận các thay đổi, cải tiến và cập nhật quan trọng của dự án PPA kể từ mốc nền tảng course-baseline.

[Unreleased] - sau v1.1.0
Thêm mới (Added)
Cổng bằng chứng `CodeEvidenceGate` + test `CodeEvidenceGateTest` (8 test): snippet C/C++/Java/C#/Go/Rust không có điểm vào `main()` trả `unknown` thay vì đoán human/AI. Bật mặc định, tắt bằng `-Dppa.classify.require-complete-program=false`.
ML pipeline: huấn luyện/phân loại và phân cụm với Weka (`WekaClassificationService`, `WekaClusteringService`, `MlPipelineController`).
Actor API: `GET /api/v1/actors`, `GET /api/v1/actors/{id}` phục vụ phân biệt tác giả human/ai.
AI highlight: `GET /api/v1/ai/snippets/{codeId}/highlight`, `POST /api/v1/ai/highlight` đánh dấu dòng code nghi vấn do AI sinh.
Theo dõi model sau deploy: `scripts/monitor-model.ps1` kiểm tra SHA256 bundle và tính recall AI/FPR human từ nhãn `actor.actor_type` (tự loại 156 snippet model đã học, in kèm CI 95%), ghi nối `logs/model-monitor.log`, cảnh báo khi FPR > 10%; task Windows "PPA Model Monitor K3" chạy 09:00 hằng ngày trong 7 ngày (16–23/12/2026).
Kiểm chứng số liệu model: `scripts/audit-fpr.py` (chỉ đọc DB, không ghi) kiểm tra trùng dòng, khớp nhãn với `confidence_score`, đối chiếu 47/47 snippet PPA test với `predictions_final_ppa_test.csv`, tách DB theo split train/val/test và quét ngưỡng; xuất `docs/eval/fpr_audit.txt` + `.csv`. Kết quả audit: 0,77% (9/1.165) trên toàn bộ mẫu có nhãn; 0,85% (9/1.055) trên tập chưa từng học sau khi loại cả train và validation; 0,50 là ngưỡng có F1 và Youden J cao nhất trên tập này, còn 0,60 đưa FPR về 0 nhưng làm giảm recall. Riêng `scripts/monitor-model.ps1` chỉ loại 156 mẫu train, nên phạm vi monitor gồm cả validation và cho kết quả 0,84% (9/1.076); hai tỷ lệ dùng hai phạm vi khác nhau.
Kiểm tra triển khai: `scripts/verify-deploy.ps1` (chỉ đọc) xác nhận bundle/metadata/class đã biên dịch/source/DB feature/app đang chạy/task theo dõi khớp nhau; exit 0 = đủ, 1 = chỉ rõ mục thiếu. Lần chạy 16/12/2026: 21/21 OK.
Hỗ trợ phân tích mã C/C++ trong `AstParserDispatcher` (cc, cxx, cpp, c++, c, java).
Bổ sung schema CSDL và mô hình Weka (`schema_complete_v5.1_final.sql`, `ml/model_bundle.weka`).
Tối ưu chịu tải (bổ sung, giữ nguyên endpoint cũ): virtual threads + Hikari pool 20 + nén gzip; cache TTL in-memory cho actor và kết quả tương đồng; phân trang `GET /api/v1/actors/page`; batch highlight `GET /api/v1/ai/highlights?codeIds=...` (tối đa 200 id/lần); job queue `POST /api/v1/jobs/analysis` trả HTTP 202 + `jobId`, theo dõi bằng `GET /api/v1/jobs/analysis/{jobId}` hoặc SSE `GET /api/v1/jobs/analysis/{jobId}/events`; bảng mới `analysis_jobs` (không thay đổi `processing_queue`).
Thay đổi (Changed)
Thay model file-level: `ml/model_bundle.weka` 1,05 MB (54 feature, version `20261128185037`) → 18,31 MB (58 feature, version `course-k3-20261214`, 6.753 mẫu train; backup `ml/model_bundle.weka.bak.20261215_084132`). Version phải ≤ 20 ký tự vì cột `model_version` là `varchar(20)`. Kèm `ml/model_metadata.json` mới. Chi tiết: `ml/codenet_cpp/course/README.md` §11.
Sửa 9 lỗi logic trong `FeatureMetricsCalculationService` (36/78 feature đổi giá trị: đếm hàm/biến/tham số, comment cuối dòng, literal hex/khoa học…). DB cũ cần `POST /api/v1/ml/rebuild-features` để tính lại 2.205 dòng metrics.
Tái cấu trúc service similarity: `WinnowingService`, `JaccardSimilarityService`, `ASTCCSimilarityService`, `SimilarityCalculationService`.
Hoàn thiện pipeline upload/xử lý snippet bất đồng bộ (`UploadCodeFileUseCase`, `ProcessCodeSnippetUseCase`, `AsyncConfig`).
Frontend: gọi batch highlight trước và fallback vòng lặp từng snippet (giữ nguyên thứ tự index, cờ `cancelled` và `aiCacheRef`); thêm cache TTL 5 phút cho nội dung snippet trong `ppa_fe/src/lib/api.ts`.
Chuẩn hóa quy trình: GitHub Issue Templates, Pull Request Templates.
Tự động hóa (CI): build và chạy kiểm thử tự động.
Sửa lỗi (Fixed)
Điều chỉnh kỳ vọng test để phản ánh đúng hành vi thực tế của hệ thống.
Sửa số FPR của PPA trong `ml/model_metadata.json`: `0,074` là FPR ở ngưỡng tuned 0,37–0,40 (có cộng ca "trung gian" vào AI), không phải ngưỡng đang chạy 0,50; tại 0,50 là `0,037` (1/27). Bổ sung khối `fprAudit` + CI bootstrap đúng ngưỡng 0,50.
Loại bỏ Mockito stubbing thừa trong kiểm thử xử lý dữ liệu null.
Sửa lỗi xử lý method type và parse số nguyên không dấu trong quá trình phân tích.
Sửa `GET /api/v1/actors/{id}` trả HTTP 500: đổi `@EntityGraph` từ `codeSnippet` sang `authoredSnippets` và bổ sung `ActorMapper.toDomainWithCodeSnippet` để suy ra `codeId` của snippet mới nhất; endpoint trả HTTP 200, actor không có snippet trả `codeId: null`, id không tồn tại trả HTTP 404.
Sửa gọi lặp `POST /api/v1/plagiarism/assignments/{assignmentId}/detect-token-clones` trả HTTP 500: tra `findBySnippetPairAndAlgorithm` và cập nhật bản ghi STSC hiện có (giữ `stsc_ilcs_id`), chỉ insert khi chưa có; các `MatchedSegment` STSC được tái sử dụng thay vì nhân bản.
Loại bỏ (Removed)
CR-01 tìm kiếm sản phẩm bằng câu tự nhiên đã được revert khỏi hệ thống: xóa `application/search` (`AiSearchClient`, `GeminiAiSearchClient`, `ProductSearchService`, `SearchFilter`), `prompts/search.v1.md`, `.env.example` và code mẫu `docs/TH4/code`. Không còn cấu hình `Search:AiEnabled`, `GEMINI_API_KEY`, `SEARCH_AI_TIMEOUT_MS`.
Đã khắc phục (Resolved)
`GET /api/v1/actors/{id}` đã trả HTTP 200 với `codeId` lấy từ `authoredSnippets`; không còn lỗi `Unable to locate Attribute [codeSnippet]`.
Gọi lặp `POST /api/v1/plagiarism/assignments/{assignmentId}/detect-token-clones` đã idempotent, trả HTTP 200 ở cả hai lần và không còn `Duplicate entry ... uq_stsc_pair_algo`.
Hai lỗi trên được sửa ở backend, không xóa/bớt logic và không thay đổi chức năng khác.

[1.1.0] - 2026-11-10
Thêm mới (Added)
Rolling file logging theo cấu hình trong `presentation/src/main/resources/application.yaml`.
Runbook backup/restore CSDL MySQL (`docs/runbooks/backup-restore.md`).
Kiểm thử và CI cho các service/use case hiện có.
Thay đổi (Changed)
Cải thiện tài liệu vận hành và hướng dẫn cài đặt.
Sửa lỗi (Fixed)
INC-01: báo lỗi rõ ràng khi mất kết nối CSDL (v1.0.1).

[1.0.1] - 2026-11-07
Sửa lỗi (Fixed)
INC-01: báo lỗi rõ ràng khi mất kết nối CSDL.

Baseline
`course-baseline`: Mốc phiên bản nền tảng được sử dụng làm chuẩn để đối chiếu và đo lường mọi thay đổi phát sinh sau giai đoạn TH1.
