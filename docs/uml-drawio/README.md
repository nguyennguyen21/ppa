# Bộ sơ đồ UML Draw.io – PPA

Các tệp `.drawio` có thể mở và chỉnh sửa trực tiếp bằng diagrams.net. Sơ đồ được mô hình hóa theo chức năng, kiến trúc và cấu hình triển khai hiện có của repository.

## Sơ đồ

- [Activity – Tiếp nhận và phân tích bài nộp](activity-submission-analysis.drawio): upload, kiểm tra, xử lý nền, phân loại tùy điều kiện, tạo job và giảng viên xem xét.
- [Class – Domain và kết quả phân tích](class-domain-analysis.drawio): các lớp dữ liệu/nghiệp vụ chính và quan hệ tổng quát.
- [Class – Nhận diện nguồn gốc mã nguồn AI](class-ai-origin-detection.drawio): sơ đồ lớp chỉ tập trung vào pipeline nhận diện AI, các service, lớp dữ liệu, mô hình và quan hệ; trình bày trắng đen.
- [Bộ sơ đồ lớp nhận diện AI chia nhỏ](class-ai-origin-detection-parts/README.md): 4 sơ đồ Draw.io tổng quan và 6 sơ đồ Mermaid chi tiết theo nội dung class diagram, dùng trắng đen để dễ in.
- [Component – Clean Architecture](component-clean-architecture.drawio): Frontend, Presentation, Application, Domain, Infrastructure và tích hợp MySQL/Weka/Ollama.
- [Deployment – Docker Compose](deployment-docker-compose.drawio): PPA Spring Boot, MySQL 8.0, Ollama, port và volume theo `docker-compose.yml`.
- [Sequence – 6 luồng nghiệp vụ](../sequence-diagrams.drawio): tệp hiện có gồm 6 trang SD01–SD06.

## Mở sơ đồ

1. Mở https://app.diagrams.net/.
2. Chọn **File → Open From → Device** hoặc **File → Import From → Device**.
3. Chọn tệp `.drawio` cần xem.
4. Xuất hình qua **File → Export as → PNG/PDF** để đưa vào báo cáo.

## Lưu ý phạm vi

- Class Diagram là mô hình khái niệm các thực thể/kết quả quan trọng, không phải danh sách đầy đủ mọi class Java.
- Deployment Diagram phản ánh service trong `docker-compose.yml`; Frontend được thể hiện là thành phần chạy riêng/trong browser, không giả định có container frontend trong compose hiện tại.
- Ollama được thể hiện là tích hợp cấu hình tùy chọn; không phải mọi luồng phân tích đều bắt buộc gọi LLM.
- Kết quả nhận diện AI và highlight chỉ là thông tin giúp giảng viên xem xét; quyết định cuối cùng thuộc giảng viên.

`generate-uml.js` là script sinh lại các sơ đồ bổ sung.
