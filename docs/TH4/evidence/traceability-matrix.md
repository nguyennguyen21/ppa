# Ma trận truy vết chức năng — Lab TH4

## 1. Thông tin phiên bản

| Hạng mục | Giá trị thật |
|---|---|
| Repository backend | `ppa` |
| Nhánh làm bài | `docs/31-th4-report` |
| HEAD | `eb1d506` (`cap nhat doc`) |
| `git describe --tags` | `v1.0.0-21-geb1d506` |
| Mốc nền | `course-baseline` |
| Tag phát hành | `v1.0.0` (`4655aea`), `v1.1.0` (`d5b454a`); tag `v1.1.0` nằm trên `main`, không phải ancestor của HEAD |
| Phạm vi TH4 | Cập nhật tài liệu, kiểm thử hồi quy, minh chứng và sửa 2 lỗi backend (Actor theo id, token clone gọi lặp). **Không thay đổi chức năng.** |
| Commit sửa lỗi | `c817914` (chứa cả 4 file: `DetectTokenClonesUseCase.java`, `ActorJpaRepository.java`, `ActorMapper.java`, `ActorRepositoryImpl.java`) |

## 2. Chức năng thật → endpoint → cách xác minh

| # | Chức năng | Endpoint / Thành phần | Xác minh | Kết quả |
|---|---|---|---|---|
| 1 | Danh sách actor | `GET /api/v1/actors` | `Invoke-RestMethod .../actors` | HTTP 200, trả danh sách |
| 2 | Actor theo id | `GET /api/v1/actors/{id}` | `.../actors/1`, `.../actors/332`, `.../actors/2` | HTTP 200; `codeId=133` / `387` / `null` (đã sửa, mục 6) |
| 3 | Upload mã nguồn | `POST /api/v1/snippets/upload` (multipart) | `curl.exe -F files=@... -F assignmentId=...` | HTTP 200, `successCount=1` |
| 4 | Tính tương đồng | `POST /api/v1/similarity/calculate/{assignmentId}` | `ASSIGNMENT_RETEST_002` | `success=true` |
| 5 | Xem kết quả tương đồng | `GET /api/v1/similarity/results/{assignmentId}` | `ASSIGNMENT_RETEST_002` | 1 cặp; 387 vs 388 = `0.4448` (LOW), 15 đoạn |
| 6 | Phát hiện AST | `POST /api/v1/plagiarism/ast/detect?assignmentId=&threshold=` | `ASSIGNMENT_RETEST_002`, `threshold=0.4` | 2 snippet, 0 comparison |
| 7 | AI highlight snippet | `GET /api/v1/ai/snippets/{codeId}/highlight` | snippet `385`, `threshold=0.5` | HTTP 200, 8/129 dòng nghi vấn |
| 8 | AI highlight code trực tiếp | `POST /api/v1/ai/highlight` | body `{code, language, threshold}` | HTTP 200 |
| 9 | Phát hiện token clone | `POST /api/v1/plagiarism/assignments/{assignmentId}/detect-token-clones` | `ASSIGNMENT_RETEST_002` gọi 2 lần | HTTP 200 cả hai lần; score `0.6377`; idempotent (đã sửa, mục 6) |
| 10 | ML pipeline | `POST /api/v1/ml/run?testRatio=0.2` | chạy trên dữ liệu hiện có | train/test hợp lệ, accuracy `0.9412` |
| 11 | AI chat | `GET/POST /api/ai/chat` | `message=Xin chao` | HTTP 200 |

## 3. Controller thật trong backend

| Controller | Base path | Endpoint |
|---|---|---|
| `ActorController` | `/api/v1/actors` | `GET /`, `GET /{id}` |
| `UploadCodeFileController` | `/api/v1/snippets` | `POST /upload` |
| `SimilarityCalculationController` | `/api/v1/similarity` | `POST /calculate/{assignmentId}`, `GET /results/{assignmentId}` |
| `PlagiarismDetectionController` | `/api/v1/plagiarism` | `POST /assignments/{assignmentId}/detect-token-clones` |
| `AstPlagiarismController` | `/api/v1/plagiarism/ast` | `POST /detect` |
| `AiHighlightController` | `/api/v1/ai` | `GET /snippets/{codeId}/highlight`, `POST /highlight` |
| `MlPipelineController` | `/api/v1/ml` | `POST /run` |
| `ChatController` | `/api/ai` | `GET /chat`, `POST /chat` |

## 4. Domain và persistence

- 23 entity domain: `Actor`, `AstAnalysis`, `AstNode`, `AuditLog`, `Cluster`, `ClusterMember`, `CodeAdvancedMetrics`, `CodeFeatureMetrics`, `CodeOriginClassification`, `CodeSnippet`, `CodeSnippetArchive`, `CodeSnippetToken`, `FingerprintIndex`, `KgramIndex`, `LanguageProfile`, `MatchedSegment`, `NgramData`, `PlagiarismMatch`, `ProcessingQueue`, `SimilarityResult`, `StscIlcsResult`, `SystemStatistic`, `TfidfVector`.
- 24 repository interface trong `domain/repository`; 24 JPA repository được Spring Data quét khi khởi động.
- Các entity phục vụ đạo văn/AI: `SimilarityResult`, `PlagiarismMatch`, `MatchedSegment`, `KgramIndex`, `NgramData`, `FingerprintIndex`, `CodeAdvancedMetrics`, `CodeFeatureMetrics`, `CodeOriginClassification`, `CodeSnippetToken`, `StscIlcsResult`, `TfidfVector`.

## 5. Kiểm thử

> **Cập nhật 2026-11-14:** bộ test hiện tại là **152/152** (120 `application`
> + 32 `presentation`, thêm 97 test cho cache/job/batch/SSE/`/actors/page`).
> Bảng dưới giữ số liệu snapshot TH4 ngày 2026-11-11; chi tiết mới xem
> `docs/testing/new-feature-tests.md`.

| Loại | Phạm vi | Số lượng | Đạt | Không đạt |
|---|---|---|---|---|
| Automated test | 5 test class của module `application` | 55 | 55 | 0 |
| API smoke test | 12 lượt kiểm tra API (11 mục API ở mục 2 + 1 lần lặp token clone) | 12 | 12 | 0 |
| Logging | `logs/application.log` + cấu hình rolling | 1 | 1 | 0 |
| Backup/Restore | Runbook trên DB test | 1 | 1 | 0 |

Chi tiết 55 test:
- `TokenCloneDetectionServiceTest`: 8
- `JaccardSimilarityServiceTest`: 19
- `SimilarityCalculationServiceTest`: 9
- `WinnowingServiceTest`: 12
- `CalculateSimilarityUseCaseTest`: 7

## 6. Lỗi đã sửa (bug fix)

| Mục | Nội dung |
|---|---|
| Endpoint | `GET /api/v1/actors/{id}` |
| Hiện tượng trước khi sửa | HTTP 500 khi lấy actor theo id |
| Thông điệp | `Unable to locate Attribute with the given name [codeSnippet] on this ManagedType [makko.dev.infrastructure.persistence.model.Actor]` |
| Nguyên nhân | `ActorJpaRepository.findWithCodeSnippetByActorId` khai báo `@EntityGraph(attributePaths = "codeSnippet")` nhưng entity `Actor` đã bỏ `code_id` và chỉ có `authoredSnippets` |
| Cách sửa | Đổi entity graph sang `authoredSnippets`; `ActorMapper.toDomainWithCodeSnippet` suy ra `codeId` của snippet mới nhất và gán stub (giữ contract `ActorResponse`, tránh đệ quy) |
| Kết quả | `GET /actors/1` → `codeId=133`; `/actors/332` → `387`; `/actors/2` → `null`; id không tồn tại → HTTP 404 |
| Endpoint | `POST /api/v1/plagiarism/assignments/{id}/detect-token-clones` |
| Hiện tượng trước khi sửa | Gọi lần thứ hai cho cùng cặp snippet đã có kết quả → HTTP 500 |
| Thông điệp | `Duplicate entry '387-388-STSC' for key 'stsc_ilcs_results.uq_stsc_pair_algo'` |
| Nguyên nhân | Ràng buộc unique `uq_stsc_pair_algo` trên `stsc_ilcs_results`; use case luôn insert kết quả mới cho cặp đã tồn tại |
| Cách sửa | Tra `findBySnippetPairAndAlgorithm` sau khi chuẩn hóa cặp (ID nhỏ là first); có kết quả thì gán `stsc_ilcs_id` và update, chưa có thì insert. `saveMatchedSegments` tái sử dụng segment hiện có, xóa segment dư thừa |
| Kết quả | Gọi lần 1 insert `stsc_ilcs_id=9823`; gọi lần 2 update đúng `9823`; DB giữ `1` dòng STSC, `14` segment, `1` plagiarism match, score `0.6377` |

## 7. Kết luận truy vết

- Toàn bộ chức năng kiểm tra đạo văn và kiểm tra code AI còn đầy đủ ở cả backend và frontend.
- Hai lỗi Actor theo id và token clone gọi lặp đã được sửa, kiểm chứng lại trên runtime; không xóa/bớt logic.
- CR-01 (tìm kiếm sản phẩm bằng câu tự nhiên) đã được revert: không còn source, prompt, `.env.example` hay cấu hình liên quan.
- Không có reference gãy tới các class đã xóa; `.\gradlew.bat build` thành công (152/152 test tại 2026-11-14).
