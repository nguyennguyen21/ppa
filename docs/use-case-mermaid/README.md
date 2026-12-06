# Sơ đồ Use Case Mermaid và Draw.io – PPA

Bộ sơ đồ được lập theo đặc tả Use Case, API và các trang Frontend hiện có. Mỗi tệp `.mmd` là mã Mermaid nguồn; mỗi tệp `.drawio` là sơ đồ Draw.io có thể mở và chỉnh sửa.

## Danh sách

- **Use Case tổng thể hệ thống PPA**: [00-use-case-overview.drawio](00-use-case-overview.drawio) · [00-use-case-overview.mmd](00-use-case-overview.mmd)
- **Use Case – Tiếp nhận và xử lý bài nộp**: [01-submission-processing.drawio](01-submission-processing.drawio) · [01-submission-processing.mmd](01-submission-processing.mmd)
- **Use Case – Phân tích tương đồng và mã trùng**: [02-similarity-and-clone.drawio](02-similarity-and-clone.drawio) · [02-similarity-and-clone.mmd](02-similarity-and-clone.mmd)
- **Use Case – Nhận diện nguồn gốc mã AI**: [03-ai-origin-detection.drawio](03-ai-origin-detection.drawio) · [03-ai-origin-detection.mmd](03-ai-origin-detection.mmd)
- **Use Case – Quản lý dữ liệu và mô hình ML**: [04-model-and-dataset-management.drawio](04-model-and-dataset-management.drawio) · [04-model-and-dataset-management.mmd](04-model-and-dataset-management.mmd)
- **Use Case – Xem xét kết quả và thư viện mẫu**: [05-results-review-and-library.drawio](05-results-review-and-library.drawio) · [05-results-review-and-library.mmd](05-results-review-and-library.mmd)

## Tác nhân và phạm vi

- **Giảng viên / Người vận hành** là tác nhân tương tác chính.
- **Sinh viên** là người nộp/chủ thể dữ liệu; phiên bản hiện tại chưa có luồng tự đăng nhập, nộp bài hoặc xem kết quả.
- Bộ xử lý nền, API, cơ sở dữ liệu và mô hình ML là thành phần nội bộ, không phải tác nhân bên ngoài.
- Kết quả nhận diện AI và dòng mã cần chú ý chỉ giúp giảng viên xem xét; quyết định cuối cùng thuộc giảng viên.

## Mở sơ đồ

Mở `.drawio` bằng https://app.diagrams.net/. Có thể nhập `.mmd` qua Insert → Advanced → Mermaid.
