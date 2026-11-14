# Impact Analysis - TH4 (Bảo trì v1.1.0)

## 1. Thông tin chung

- Bài thực hành: TH4 - Bảo trì phần mềm
- Nhánh làm bài: `docs/31-th4-report`
- Phạm vi: Hoàn thiện tài liệu và minh chứng TH4, kiểm thử hồi quy, ghi nhận logging/backup-restore, phát hành `v1.1.0`; sửa 2 lỗi backend phát hiện khi kiểm thử.
- CR-01 (tìm kiếm sản phẩm bằng câu tự nhiên) **không thuộc phạm vi** và đã được revert khỏi hệ thống.

## 2. Chức năng bị tác động

| Chức năng | Tác động | Bộ test hồi quy |
|---|---|---|
| Actor API (`GET /api/v1/actors/{id}`) | Trực tiếp - sửa lỗi 500 | Automated test + smoke test actor |
| Phát hiện token clone (`POST /api/v1/plagiarism/assignments/{id}/detect-token-clones`) | Trực tiếp - sửa lỗi gọi lặp | Smoke test gọi 2 lần + kiểm tra DB |
| Tương đồng (`/api/v1/similarity/...`) | Gián tiếp | 47 test similarity + smoke test |
| AI highlight, AST, ML, AI chat | Gián tiếp | Smoke test |
| Logging, Backup/Restore | Tài liệu vận hành | Kiểm tra log file + runbook |

## 3. Tiêu chí chấp nhận

1. Ứng dụng ghi log ra file theo cấu hình trong `presentation/src/main/resources/application.yaml`.
2. Rolling policy: `10MB`/file, giữ `7` ngày, tổng tối đa `1GB`.
3. Runbook backup/restore sử dụng DB test `code_plagiarism_db_test`, không thao tác trên DB chính.
4. Không commit secret và file backup (`.gitignore`).
5. Toàn bộ test hiện có vẫn đạt: **152/152** (120 application + 32 presentation).
6. `GET /api/v1/actors/{id}` trả HTTP 200 (id không tồn tại trả 404).
7. Gọi lặp `detect-token-clones` trả HTTP 200 và không nhân bản dữ liệu.

## 4. Bộ test hồi quy

- Automated test: 15 test class, 152 test.
  - `application` (120): TokenClone 8, Jaccard 19, SimilarityCalculation 9,
    Winnowing 12, CalculateSimilarityUseCase 7, TtlCache 11, PageResponse 9,
    ActorService 12, AiHighlight 10, AnalysisJobService 19, AnalysisJobWorker 4.
  - `presentation` (32): ActorController 10, AiHighlightController 8,
    AnalysisJobController 6, AnalysisJobSseRegistry 8.
- Dữ liệu test: 10 bài C++ Đề 2/Đề 3 (`application/src/test/resources/exam/`);
  chi tiết `docs/testing/new-feature-tests.md`.
- API smoke test: actor, similarity results/calculate, AI highlight, AST detect, token clone, upload, ML, AI chat.
- Checklist smoke test: `docs/testing/smoke-test.md`.
- Kết quả chi tiết: `docs/TH4/evidence/regression-results.md`.

## 5. Phát hiện khi thực hiện

- Không phát sinh thay đổi chức năng ngoài phạm vi tài liệu/kiểm thử; chỉ sửa 2 lỗi backend dưới đây.
- Đã sửa lỗi 1: `GET /api/v1/actors/{id}` trả HTTP 500 do `@EntityGraph(attributePaths = "codeSnippet")` không khớp entity `Actor`. Đổi sang `authoredSnippets` và bổ sung `ActorMapper.toDomainWithCodeSnippet`; endpoint trả HTTP 200.
- Đã sửa lỗi 2: gọi lặp `detect-token-clones` cho cùng cặp snippet trả HTTP 500 do ràng buộc unique `stsc_ilcs_results.uq_stsc_pair_algo`. Use case tra cứu và cập nhật bản ghi STSC hiện có (giữ `stsc_ilcs_id`), chỉ insert khi chưa có; `MatchedSegment` được tái sử dụng.
- Hai lỗi được sửa mà không xóa/bớt code hay logic; các chức năng khác giữ nguyên.
- CR-01 đã được revert: không còn `application/search`, prompt `search.v1.md`, `.env.example` hay cấu hình `GEMINI_API_KEY`.
