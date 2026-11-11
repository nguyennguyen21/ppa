#  Changelog - Dự án PPA

> Tài liệu ghi nhận các thay đổi, cải tiến và cập nhật quan trọng của dự án PPA kể từ mốc nền tảng `course-baseline`.

---

##  [Unreleased]

###  Thêm mới (Added)
-  **Chuẩn hóa quy trình:** Bổ sung GitHub Issue Templates và Pull Request Templates.
-  **Tự động hóa (CI):** Thiết lập quy trình CI tự động build và chạy kiểm thử (test).
- ️ **Chất lượng mã:** Tích hợp công cụ kiểm tra chất lượng mã nguồn (code quality check) trực tiếp vào quy trình CI.
-  **Quản lý phụ thuộc:** Bổ sung cơ chế tự động tạo báo cáo dependency cho từng module.

###  Thay đổi (Changed)
-  **Tài liệu hướng dẫn:** Cập nhật `README.md` với hướng dẫn chi tiết về cách build và chạy ứng dụng.
-  **Nâng cấp kiểm thử:** Cải thiện độ phủ và chất lượng các bài kiểm thử cho Application Service và Use Case.
-  **Quy trình làm việc:** Hoàn thiện quy chuẩn quản lý công việc thông qua Git branch và Pull Request.

###  Tài liệu (Documentation)
-  Bổ sung báo cáo thực hành TH1.
-  Bổ sung tài liệu báo cáo phân tích dependency.
-  Lưu trữ dữ liệu dependency thô phục vụ công tác kiểm tra và đối chiếu sau này.

###  Kiểm thử (Testing)
-  Hoàn tất bộ kiểm thử cho `SimilarityCalculationService`.
-  Hoàn tất bộ kiểm thử cho `TokenCloneDetectionService`.
-  Hoàn tất bộ kiểm thử cho `WinnowingService`.
-  Bổ sung kiểm thử cho `CalculateSimilarityUseCase`.
-  **Kết quả:** Ghi nhận **36/36 test cases** vượt qua thành công trong 4 nhóm kiểm thử thuộc module Application.

###  Sửa lỗi (Fixed)
-  **Logic kiểm thử:** Điều chỉnh kỳ vọng (expectation) trong các test case để phản ánh chính xác hành vi thực tế của hệ thống.
-  **Dọn dẹp mã:** Loại bỏ các Mockito stubbing thừa, không được sử dụng trong kiểm thử xử lý dữ liệu null.

---

##  [1.1.0] - 2026-11-10

### Added
- CR-01: tim kiem san pham bang cau tu nhien, ho tro AI (#19)
- Cau hinh `Search:AiEnabled` de bat/tat tinh nang
- `.env.example` cho bien moi truong `GEMINI_API_KEY`, `SEARCH_AI_TIMEOUT_MS`
- Prompt version `prompts/search.v1.md`

### Changed
- `ProductSearchService` dung bo loc co cau truc (xem code mau trong docs/TH4/code)

### Known issues
- Chua ho tro tim kiem theo mau sac

##  [1.0.1] - 2026-11-07

### Fixed
- INC-01: bao loi ro rang khi mat ket noi CSDL (v1.0.1)

##  [1.1.0] - 2026-11-10

### Added
- Rolling file logging theo cau hinh trong `presentation/src/main/resources/application.yaml`.
- Runbook backup/restore CSDL MySQL (`docs/runbooks/backup-restore.md`).
- Kiem thu va CI cho cac service/use case hien co.

### Changed
- Cai thien tai lieu van hanh va huong dan cai dat.

### Fixed
- INC-01: bao loi ro rang khi mat ket noi CSDL (v1.0.1).

##  Baseline

- **`course-baseline`**: Mốc phiên bản nền tảng được sử dụng làm chuẩn để đối chiếu và đo lường mọi thay đổi phát sinh sau giai đoạn TH1.