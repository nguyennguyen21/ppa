# Kết quả kiểm thử hồi quy (PPA) — Lab TH4

> **Cập nhật 2026-11-14:** bộ test hiện tại là **152/152 đạt** (120 `application`
> + 32 `presentation`, gồm 97 test mới cho cache, phân trang, job queue, batch
> highlight, SSE và `/actors/page`). Số liệu 55 test bên dưới là snapshot của
> lượt chạy TH4 ngày 2026-11-11; chi tiết bộ test mới xem
> `docs/testing/new-feature-tests.md` và `docs/TH4/evidence/test-count.txt`.

## 1. Tổng hợp

| Loại | Phạm vi | Số lượng | Đạt | Không đạt |
|---|---|---|---|---|
| Automated test (Gradle) | 5 test class module `application` | 55 | 55 | 0 |
| API smoke test | 12 lượt kiểm tra API thật | 12 | 12 | 0 |
| Logging | `logs/application.log` + rolling policy | 1 | 1 | 0 |
| Backup/Restore | Runbook trên DB test | 1 | 1 | 0 |

- Thời điểm chạy: 2026-11-11
- Lệnh: `.\gradlew.bat build --console=plain` → `BUILD SUCCESSFUL`
- Nguồn số liệu: `application/build/test-results/test/*.xml`

## 2. Chi tiết automated test (55/55)

| Test class | Số test | Fail | Error | Skip |
|---|---|---|---|---|
| `makko.dev.application.service.detection.TokenCloneDetectionServiceTest` | 8 | 0 | 0 | 0 |
| `makko.dev.application.service.similarity.JaccardSimilarityServiceTest` | 19 | 0 | 0 | 0 |
| `makko.dev.application.service.similarity.SimilarityCalculationServiceTest` | 9 | 0 | 0 | 0 |
| `makko.dev.application.service.similarity.WinnowingServiceTest` | 12 | 0 | 0 | 0 |
| `makko.dev.application.usecase.plagiarism.CalculateSimilarityUseCaseTest` | 7 | 0 | 0 | 0 |
| **Tổng** | **55** | **0** | **0** | **0** |

## 3. Chi tiết API smoke test (12/12)

| # | Lượt kiểm tra | Kết quả |
|---|---|---|
| 1 | `GET /api/v1/actors` | HTTP 200, trả 624 actor (thời điểm chạy) |
| 2 | `GET /api/v1/actors/{id}` | HTTP 200; actor `1` → `codeId=133` (6 snippet), actor `332` → `codeId=387`, actor `2` (không có snippet) → `codeId=null`, id không tồn tại → HTTP 404 |
| 3 | `GET /api/v1/similarity/results/ASSIGNMENT_RETEST_002` | `success=true`, 1 cặp |
| 4 | Cặp `387` vs `388` | overall `0.4448`, winnowing `0.1402`, tfidf `0.9742`, structural `0.7806`, `LOW`, 15 đoạn |
| 5 | `POST /api/v1/similarity/calculate/ASSIGNMENT_RETEST_002` | `success=true` |
| 6 | `GET /api/v1/ai/snippets/385/highlight` | HTTP 200, `prediction=human`, confidence `0.9186`, 8/129 dòng nghi vấn |
| 7 | `POST /api/v1/ai/highlight` | HTTP 200, trả `totalLines=1`, `suspiciousLineCount=0` với snippet Java 1 dòng |
| 8 | `POST /api/v1/plagiarism/ast/detect?assignmentId=ASSIGNMENT_RETEST_002&threshold=0.4` | 2 snippet, 0 comparison |
| 9 | `POST /api/v1/plagiarism/assignments/ASSIGNMENT_RETEST_002/detect-token-clones` (lần 1) | HTTP 200 — cập nhật bản ghi STSC hiện có |
| 10 | `POST /api/v1/plagiarism/assignments/ASSIGNMENT_RETEST_002/detect-token-clones` (lần 2) | HTTP 200 — idempotent; DB vẫn `1` dòng STSC, `14` segment, `1` plagiarism match |
| 11 | `POST /api/v1/snippets/upload` | HTTP 200, `successCount=1`, `codeId=539` (lần chạy trước, dữ liệu còn trong DB) |
| 12 | `GET /api/ai/chat?message=Xin chao` | HTTP 200, trả nội dung từ Ollama |

Ghi chú:
- ML pipeline `POST /api/v1/ml/run?testRatio=0.2` đã chạy thành công trước đó (train 378, test 94, test accuracy `0.9412`, AUC `0.8463`, KMeans `K=2`, DBSCAN 8 cluster); không chạy lại trong lượt này để tránh ghi đè `Data/*.json` và model Weka đang được commit.
- Upload không chạy lại để tránh thêm snippet mới; kết quả `codeId=539` là dữ liệu thật còn trong DB và đã kiểm tra qua API/DB.

## 4. Logging

- File log: `logs/application.log`.
- Rolling policy trong `presentation/src/main/resources/application.yaml`: `10MB`/file, `7` ngày, tổng `1GB`, file lưu trữ `../logs/application-%d{yyyy-MM-dd}.%i.log.gz`.
- Log có ghi nhận request, kết quả xử lý và lỗi; mức root `INFO`, package `makko.dev` `INFO`.

## 5. Backup/Restore

- Runbook: `docs/runbooks/backup-restore.md`.
- Chỉ thao tác trên DB test `code_plagiarism_db_test`; không backup/restore DB chính `code_plagiarism_db` trong bài.
- Định dạng backup: SQL dump; thư mục `backups/` (đã ignore trong `.gitignore`).

## 6. Lỗi đã sửa (bug fix)

Cả hai lỗi được sửa ở tầng backend, **không xóa/bớt code hay logic** và không đổi chức năng nào khác. Mã nguồn sửa lỗi đã commit trong `c817914` (`DetectTokenClonesUseCase.java`, `ActorJpaRepository.java`, `ActorMapper.java`, `ActorRepositoryImpl.java`).

| Mục | Nội dung |
|---|---|
| Endpoint | `GET /api/v1/actors/{id}` |
| Hiện tượng trước khi sửa | HTTP 500 khi lấy actor theo id |
| Thông điệp | `Unable to locate Attribute with the given name [codeSnippet] on this ManagedType [Actor]` |
| Nguyên nhân | `ActorJpaRepository.findWithCodeSnippetByActorId` khai báo `@EntityGraph(attributePaths = "codeSnippet")`, nhưng entity `Actor` đã bỏ cột `code_id` và chỉ còn quan hệ `authoredSnippets` |
| Cách sửa | Đổi entity graph sang `authoredSnippets`; thêm `ActorMapper.toDomainWithCodeSnippet` để suy ra `codeId` từ snippet mới nhất (chỉ map stub `codeId`, giữ nguyên contract `ActorResponse`) |
| Kết quả kiểm chứng | `GET /actors/332` → HTTP 200, `codeId=387`; `GET /actors/1` (6 snippet) → `codeId=133`; `GET /actors/2` (không snippet) → `codeId=null`; `GET /actors/999999` → HTTP 404 |
| Endpoint | `POST /api/v1/plagiarism/assignments/{assignmentId}/detect-token-clones` |
| Hiện tượng trước khi sửa | Gọi lặp lần 2 cho cùng cặp đã có kết quả → HTTP 500 |
| Thông điệp | `Duplicate entry '387-388-STSC' for key 'stsc_ilcs_results.uq_stsc_pair_algo'` |
| Nguyên nhân | Use case luôn `save` một `StscIlcsResult` mới trong khi bảng có unique `(snippet_first_id, snippet_second_id, algorithm_used)` |
| Cách sửa | Chuẩn hóa thứ tự cặp snippet (ID nhỏ là first), tra `findBySnippetPairAndAlgorithm(...)`; nếu đã có thì gán lại `stsc_ilcs_id` và cập nhật, ngược lại mới insert. `saveMatchedSegments` cũng tái sử dụng segment STSC hiện có và xóa segment dư thừa |
| Kết quả kiểm chứng | Gọi lần 1 → HTTP 200 (insert `stsc_ilcs_id=9823` khi chưa có bản ghi); gọi lần 2 → HTTP 200, log `Updated existing STSC result 9823`; DB vẫn đúng `1` dòng STSC, `14` segment (giữ nguyên ID `56686–56699`), `1` plagiarism match (ID `4915`), score `0.6377` |

## 7. Kết luận

- 55/55 automated test vượt qua, không có fail/error/skip.
- 12/12 lượt API smoke test đạt; không còn known issue.
- Các chức năng kiểm tra đạo văn (token clone, AST, similarity) và kiểm tra code AI (highlight, ML, chat) hoạt động đúng trên hệ thống thật.
- Hai lỗi `GET /api/v1/actors/{id}` và gọi lặp `detect-token-clones` đã được sửa và kiểm chứng lại trên runtime; các chức năng khác giữ nguyên.
