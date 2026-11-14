# Báo cáo thực hành 04

## Bảo trì phần mềm: logging, backup/restore, kiểm thử hồi quy và phát hành v1.1.0

### 1. Thông tin bài thực hành

| Hạng mục | Nội dung |
|---|---|
| Dự án | PPA — Hệ thống phân tích mã nguồn |
| Repository | `nguyennguyen21/ppa` |
| Nhánh làm bài | `docs/31-th4-report` |
| HEAD | `eb1d506` — `cap nhat doc` |
| Mốc nền | `course-baseline` |
| Tag | `v1.0.0`, `v1.1.0` |

### 2. Mục tiêu và phạm vi

- Hoàn thiện tài liệu Lab TH4 và minh chứng dựa trên **chức năng thật** của hệ thống.
- Kiểm thử hồi quy toàn bộ module `application` và smoke test các endpoint chính.
- Ghi nhận cấu hình logging, quy trình backup/restore và phát hành `v1.1.0`.
- **Không thay đổi chức năng hệ thống**; sửa 2 lỗi backend (Actor theo id, token clone gọi lặp) mà không xóa/bớt code hay logic.

### 3. Repository và Git workflow

- Kết quả `git describe --tags`: `v1.0.0-21-geb1d506`.
- Tag `v1.1.0` (`d5b454a`) nằm trên nhánh `main` và **không phải** tổ tiên của HEAD hiện tại.
- Lịch sử commit, diff stat và trạng thái working tree được lưu tại:
  - `docs/TH4/evidence/git-describe.txt`
  - `docs/TH4/evidence/git-log-first-parent.txt`
  - `docs/TH4/evidence/git-log-no-merges.txt`
  - `docs/TH4/evidence/git-diff-stat.txt`

### 4. Hiện trạng chức năng thật của hệ thống

#### 4.1. Backend — 8 controller

| Controller | Endpoint chính |
|---|---|
| `ActorController` | `GET /api/v1/actors`, `GET /api/v1/actors/{id}` |
| `UploadCodeFileController` | `POST /api/v1/snippets/upload` |
| `SimilarityCalculationController` | `GET /api/v1/similarity/results/{assignmentId}`, `POST /api/v1/similarity/calculate/{assignmentId}` |
| `PlagiarismDetectionController` | `POST /api/v1/plagiarism/assignments/{assignmentId}/detect-token-clones` |
| `AstPlagiarismController` | `POST /api/v1/plagiarism/ast/detect` |
| `AiHighlightController` | `GET /api/v1/ai/snippets/{codeId}/highlight`, `POST /api/v1/ai/highlight` |
| `MlPipelineController` | `POST /api/v1/ml/run` |
| `ChatController` | `GET /api/ai/chat`, `POST /api/ai/chat` |

#### 4.2. Domain

- 23 entity, 24 repository (danh sách đầy đủ trong `docs/TH4/evidence/traceability-matrix.md`).
- Các entity phục vụ đạo văn/AI: `SimilarityResult`, `PlagiarismMatch`, `MatchedSegment`, `KgramIndex`, `NgramData`, `FingerprintIndex`, `CodeAdvancedMetrics`, `CodeFeatureMetrics`, `CodeOriginClassification`, `CodeSnippetToken`, `StscIlcsResult`, `TfidfVector`.

#### 4.3. Frontend

- Module `src/modules/plagiarism/`: `CodeEditor`, `UploadDropzone`, `ExportButtons`, `aiClassify`, `cluster`, `export`, `zip`.
- Các trang AI: `AiDetectLandingPage`, `AiSampleLibraryPage`, `AiClusterPage`, `DetectPage`, `RelationsPage`, `ResultsPage`, `ComparePage`.

### 5. Bảo trì: logging và backup/restore

#### 5.1. Logging

Cấu hình thật trong `presentation/src/main/resources/application.yaml`:

| Tham số | Giá trị |
|---|---|
| File log | `../logs/application.log` |
| Mức log | root `INFO`, `makko.dev` `INFO` |
| Rolling max file size | `10MB` |
| Max history | `7` ngày |
| Total size cap | `1GB` |
| File cũ | `../logs/application-%d{yyyy-MM-dd}.%i.log.gz` |

#### 5.2. Backup/Restore

- Runbook: `docs/runbooks/backup-restore.md`.
- DB chính: `code_plagiarism_db`.
- DB test: `code_plagiarism_db_test` — chỉ thao tác backup/restore trên DB test.
- Định dạng backup: SQL dump (`.sql`), thư mục `backups/`.
- Mục tiêu: RPO 24 giờ, RTO 30 phút.

### 6. Kiểm thử và hồi quy

#### 6.1. Automated test

```powershell
.\gradlew.bat test --console=plain
```

| Test class | Số test | Kết quả |
|---|---|---|
| `TokenCloneDetectionServiceTest` | 8 | Pass |
| `JaccardSimilarityServiceTest` | 19 | Pass |
| `SimilarityCalculationServiceTest` | 9 | Pass |
| `WinnowingServiceTest` | 12 | Pass |
| `CalculateSimilarityUseCaseTest` | 7 | Pass |
| `TtlCacheTest` (mới) | 11 | Pass |
| `PageResponseTest` (mới) | 9 | Pass |
| `ActorServiceTest` (mới) | 12 | Pass |
| `AiHighlightServiceTest` (mới) | 10 | Pass |
| `AnalysisJobServiceTest` (mới) | 19 | Pass |
| `AnalysisJobWorkerTest` (mới) | 4 | Pass |
| `ActorControllerTest` (mới) | 10 | Pass |
| `AiHighlightControllerTest` (mới) | 8 | Pass |
| `AnalysisJobControllerTest` (mới) | 6 | Pass |
| `AnalysisJobSseRegistryTest` (mới) | 8 | Pass |
| **Tổng** | **152** | **152/152 pass** |

> Cập nhật 2026-11-14: bổ sung 97 test cho cache, phân trang, job queue, batch
> highlight, SSE và `GET /actors/page`, dùng 10 bài C++ của Đề 2/Đề 3 làm dữ
> liệu. Chi tiết: `docs/testing/new-feature-tests.md`.

Chi tiết: `docs/TH4/evidence/test-count.txt`.

#### 6.2. API smoke test

| Endpoint | Kết quả thật |
|---|---|
| `GET /api/v1/actors` | HTTP 200, 624 actor (thời điểm chạy) |
| `GET /api/v1/actors/{id}` | HTTP 200; actor 1 → `codeId=133`, 332 → `387`, actor không có snippet → `null` |
| `GET /api/v1/similarity/results/ASSIGNMENT_RETEST_002` | `success=true`, 1 cặp |
| Cặp 387 vs 388 | overall `0.4448`, winnowing `0.1402`, tfidf `0.9742`, structural `0.7806`, `LOW`, 15 đoạn |
| `POST /api/v1/similarity/calculate/ASSIGNMENT_RETEST_002` | `success=true` |
| `GET /api/v1/ai/snippets/385/highlight` | HTTP 200, 8/129 dòng nghi vấn |
| `POST /api/v1/ai/highlight` | HTTP 200, trả `totalLines` và `suspiciousLineCount` |
| `POST /api/v1/plagiarism/ast/detect` | 2 snippet, 0 comparison |
| `POST /api/v1/plagiarism/assignments/.../detect-token-clones` | HTTP 200 cả lần đầu và lần lặp; score `0.6377`; idempotent (giữ 1 dòng STSC) |
| `POST /api/v1/snippets/upload` | HTTP 200, `successCount=1`, `codeId=539` |
| `POST /api/v1/ml/run?testRatio=0.2` | train 378, test 94, accuracy `0.9412`, AUC `0.8463`, kmeans 2, dbscan 8 |
| `GET /api/ai/chat` | HTTP 200 |

Chi tiết: `docs/TH4/evidence/regression-results.md`.

### 7. Phát hành và so sánh

- Tag phát hành: `v1.0.0`, `v1.1.0`.
- `CHANGELOG.md` và `README.md` đã cập nhật theo chức năng thật.
- Lệnh so sánh phiên bản:

```powershell
git log --first-parent --oneline course-baseline..HEAD
git diff --stat v1.0.0
```

Kết quả diff thật (v1.0.0..working tree, gồm thay đổi chưa commit): **228 tệp thay đổi, +27.509 / −5.585**.

### 8. Vấn đề và xử lý

| Vấn đề | Xử lý |
|---|---|
| `GET /api/v1/actors/{id}` trả HTTP 500 | Đã sửa: đổi `@EntityGraph` sang `authoredSnippets`, bổ sung `ActorMapper.toDomainWithCodeSnippet` để suy ra `codeId` của snippet mới nhất; endpoint trả HTTP 200 (id không tồn tại → 404). |
| Gọi lặp `detect-token-clones` cho cùng cặp snippet | Đã sửa: tra `findBySnippetPairAndAlgorithm` và cập nhật bản ghi STSC hiện có (giữ `stsc_ilcs_id`), chỉ insert khi chưa có; segment STSC được tái sử dụng thay vì nhân bản. Không còn `Duplicate entry '387-388-STSC'`. |
| CR-01 tìm kiếm bằng câu tự nhiên không còn phù hợp | Đã revert khỏi hệ thống: xóa `application/search`, `prompts/search.v1.md`, `.env.example`, `docs/TH4/code`; không còn cấu hình `GEMINI_API_KEY`. |
| Code legacy bị xóa trong lịch sử | Không gây reference gãy; `.\gradlew.bat build` thành công. |

### 9. Nhận xét và kết luận

- Hệ thống build thành công, **152/152 test đạt**, các chức năng kiểm tra đạo văn và kiểm tra code AI hoạt động trên dữ liệu thật.
- Tài liệu Lab TH4, README, CHANGELOG và minh chứng đã được đồng bộ với hệ thống.
- Không thay đổi chức năng; hai lỗi backend đã được sửa và kiểm chứng lại; sẵn sàng cho báo cáo Final Project.
