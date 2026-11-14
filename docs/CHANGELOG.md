Changelog - Dự án PPA
Tài liệu ghi nhận các thay đổi, cải tiến và cập nhật quan trọng của dự án PPA kể từ mốc nền tảng course-baseline.

[Unreleased] - sau v1.1.0
Thêm mới (Added)
ML pipeline: huấn luyện/phân loại và phân cụm với Weka (`WekaClassificationService`, `WekaClusteringService`, `MlPipelineController`).
Actor API: `GET /api/v1/actors`, `GET /api/v1/actors/{id}` phục vụ phân biệt tác giả human/ai.
AI highlight: `GET /api/v1/ai/snippets/{codeId}/highlight`, `POST /api/v1/ai/highlight` đánh dấu dòng code nghi vấn do AI sinh.
Hỗ trợ phân tích mã C/C++ trong `AstParserDispatcher` (cc, cxx, cpp, c++, c, java).
Bổ sung schema CSDL và mô hình Weka (`schema_complete_v5.1_final.sql`, `ml/model_bundle.weka`).
Tối ưu chịu tải (bổ sung, giữ nguyên endpoint cũ): virtual threads + Hikari pool 20 + nén gzip; cache TTL in-memory cho actor và kết quả tương đồng; phân trang `GET /api/v1/actors/page`; batch highlight `GET /api/v1/ai/highlights?codeIds=...` (tối đa 200 id/lần); job queue `POST /api/v1/jobs/analysis` trả HTTP 202 + `jobId`, theo dõi bằng `GET /api/v1/jobs/analysis/{jobId}` hoặc SSE `GET /api/v1/jobs/analysis/{jobId}/events`; bảng mới `analysis_jobs` (không thay đổi `processing_queue`).
Thay đổi (Changed)
Tái cấu trúc service similarity: `WinnowingService`, `JaccardSimilarityService`, `ASTCCSimilarityService`, `SimilarityCalculationService`.
Hoàn thiện pipeline upload/xử lý snippet bất đồng bộ (`UploadCodeFileUseCase`, `ProcessCodeSnippetUseCase`, `AsyncConfig`).
Frontend: gọi batch highlight trước và fallback vòng lặp từng snippet (giữ nguyên thứ tự index, cờ `cancelled` và `aiCacheRef`); thêm cache TTL 5 phút cho nội dung snippet trong `ppa_fe/src/lib/api.ts`.
Chuẩn hóa quy trình: GitHub Issue Templates, Pull Request Templates.
Tự động hóa (CI): build và chạy kiểm thử tự động.
Sửa lỗi (Fixed)
Điều chỉnh kỳ vọng test để phản ánh đúng hành vi thực tế của hệ thống.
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
