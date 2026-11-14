# Smoke Test Checklist (PPA)

Tài liệu kiểm tra nhanh sau khi build/khởi động. Lệnh chi tiết xem `docs/TH4/commands.md`.

## 1. Build & khởi động

- [ ] `.\gradlew.bat clean build --console=plain` thành công.
- [ ] `.\gradlew.bat test --console=plain` thành công, 152/152 test đạt (120 application + 32 presentation; 97 test mới cho cache/job/batch/SSE/`/actors/page` — xem `docs/testing/new-feature-tests.md`).
- [ ] Ứng dụng khởi động không lỗi (`Started PpaApplication`).
- [ ] `GET http://localhost:8080/api/v1/actors` trả HTTP 200.

## 2. Chức năng cơ bản

- [ ] Upload mã nguồn: `POST /api/v1/snippets/upload` (multipart).
- [ ] Actor: `GET /api/v1/actors` (đạt); `GET /api/v1/actors/{id}` trả HTTP 200 (đã sửa — xem `regression-results.md`).
- [ ] Tương đồng: `GET /api/v1/similarity/results/{assignmentId}` và `POST /api/v1/similarity/calculate/{assignmentId}`.
- [ ] Phát hiện token clone: `POST /api/v1/plagiarism/assignments/{assignmentId}/detect-token-clones`; gọi lặp 2 lần đều HTTP 200 (idempotent).
- [ ] Phát hiện AST: `POST /api/v1/plagiarism/ast/detect?assignmentId=&threshold=`.
- [ ] AI highlight: `GET /api/v1/ai/snippets/{codeId}/highlight`, `POST /api/v1/ai/highlight`.
- [ ] ML pipeline: `POST /api/v1/ml/run?testRatio=0.2`.
- [ ] AI chat: `GET /api/ai/chat?message=...`.

## 3. Logging

- [ ] File log được tạo tại `logs/application.log`.
- [ ] Rolling policy hoạt động theo cấu hình (`10MB`/file, `7` ngày, `1GB`).

## 4. Backup/Restore

- [ ] Tạo backup `backups/backup.sql` trên DB test.
- [ ] Restore thành công trên `code_plagiarism_db_test`.
- [ ] Dữ liệu sau restore khớp bản gốc.

## 5. Bảo mật

- [ ] Không có secret trong mã nguồn hoặc tài liệu.
- [ ] File backup không được commit (`.gitignore`).
- [ ] Log không lộ secret/dữ liệu cá nhân.

## 6. Kết quả

| STT | Kiểm tra | Kết quả | Ghi chú |
|---|---|---|---|
| 1 | Build | Đạt | `BUILD SUCCESSFUL` |
| 2 | Khởi động | Đạt | `Started PpaApplication` |
| 3 | Logging | Đạt | `logs/application.log` + rolling |
| 4 | Actor API | Đạt | `GET /actors` HTTP 200; `GET /actors/{id}` HTTP 200 (1 → `codeId=133`, 332 → `387`) |
| 5 | Similarity | Đạt | 387 vs 388 = 0.4448 (LOW) |
| 6 | AI highlight | Đạt | 8/129 dòng nghi vấn |
| 7 | AST detect | Đạt | 2 snippet, 0 comparison |
| 8 | Token clone | Đạt | Gọi 2 lần đều HTTP 200; score 0.6377; idempotent, không duplicate |
| 9 | Upload | Đạt | `successCount=1`, `codeId=539` |
| 10 | ML pipeline | Đạt | train 378, test 94, accuracy 0.9412 |
| 11 | AI chat | Đạt | HTTP 200 |
