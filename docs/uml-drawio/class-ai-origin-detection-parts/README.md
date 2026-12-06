# Sơ đồ lớp nhận diện AI – chia nhỏ để in

Các file Mermaid dưới đây được chia theo nhóm chức năng, bám theo nội dung class diagram do người dùng cung cấp. Mỗi file là một sơ đồ riêng; các lớp dùng chung có thể được lặp lại để mỗi trang tự giải thích được.

1. `01-api-and-orchestration.mmd` – API, điều phối, yêu cầu và kết quả tổng hợp.
2. `02-file-classification-model.mmd` – phân loại AI/Human cấp tệp và mô hình Weka.
3. `03-feature-engineering-and-metrics.mmd` – metrics, feature engineering và vector đặc trưng.
4. `04-line-level-detection.mmd` – chấm điểm/đánh dấu dòng mã.
5. `05-llm-judge-and-overall-result.mmd` – LLM judge và kết quả tổng hợp.
6. `06-domain-entities-and-repositories.mmd` – entity và repository.

## Định dạng trắng đen

Mỗi sơ đồ đặt `classDef bw fill:#ffffff,stroke:#000000,color:#000000;` và áp dụng cho tất cả lớp. Để in: mở diagrams.net → **Arrange → Insert → Advanced → Mermaid** (hoặc **Insert → Mermaid**, tùy phiên bản), dán nội dung file `.mmd`, sau đó **File → Export as → PDF**. Chọn A4 ngang và Fit to page.

Lưu ý: các file Mermaid giữ nguyên nội dung chi tiết được cung cấp. Khi in, chọn scale vừa trang; nếu chữ quá nhỏ, in riêng sơ đồ lớp dữ liệu hoặc tách tiếp class box dài.
