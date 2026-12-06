# Bộ sơ đồ Mermaid đã chuyển sang Draw.io

Thư mục này có 15 tệp .drawio tương ứng 15 flowchart Mermaid của hệ thống. Mỗi tệp .drawio chứa các khối và mũi tên Draw.io có thể chỉnh sửa trực tiếp. Các tệp .mmd được giữ lại làm mã nguồn Mermaid gốc để đối chiếu hoặc nhập lại bằng chức năng Mermaid của Draw.io.

## Mở và chỉnh sửa

1. Mở https://app.diagrams.net/.
2. Chọn File → Open From → Device (hoặc kéo thả tệp .drawio vào cửa sổ).
3. Chọn một tệp .drawio trong thư mục này.
4. Chỉnh sửa các khối, nội dung, màu sắc và đường nối như sơ đồ Draw.io thông thường.
5. Lưu bằng Ctrl+S. Có thể xuất PNG, SVG hoặc PDF qua File → Export as.

## Danh sách
- **Pipeline tổng quát hệ thống** — 01-pipeline-overview.drawio và 01-pipeline-overview.mmd
- **Tiếp nhận bài nộp và xử lý bất đồng bộ** — 02-submission-processing.drawio và 02-submission-processing.mmd
- **Similarity tổng hợp** — 03-overall-similarity.drawio và 03-overall-similarity.mmd
- **Thuật toán Winnowing** — 04-winnowing.drawio và 04-winnowing.mmd
- **Jaccard Similarity** — 05-jaccard.drawio và 05-jaccard.mmd
- **Cosine trên tần suất token** — 06-cosine-token-frequency.drawio và 06-cosine-token-frequency.mmd
- **Structural Similarity** — 07-structural-similarity.drawio và 07-structural-similarity.mmd
- **AST-CC** — 08-ast-cc.drawio và 08-ast-cc.mmd
- **Trích xuất đặc trưng Stylometry / ML** — 09-ml-feature-extraction.drawio và 09-ml-feature-extraction.mmd
- **Huấn luyện và đánh giá Random Forest** — 10-random-forest-training.drawio và 10-random-forest-training.mmd
- **Dự đoán AI / Human** — 11-ai-human-prediction.drawio và 11-ai-human-prediction.mmd
- **Phát hiện dòng nghi vấn** — 12-suspicious-line-detection.drawio và 12-suspicious-line-detection.mmd
- **Token Clone (STSC)** — 13-token-clone-stsc.drawio và 13-token-clone-stsc.mmd
- **Tạo AST** — 14-ast-generation.drawio và 14-ast-generation.mmd
- **So sánh cặp AST** — 15-ast-pair-comparison.drawio và 15-ast-pair-comparison.mmd

## Ghi chú

- .drawio: sơ đồ native Draw.io, các node và connector có thể chỉnh sửa riêng lẻ.
- .mmd: mã Mermaid nguồn tương ứng.
- Nội dung thuật toán được lấy từ ../pipeline-and-algorithm-flowcharts.md; không bổ sung thuật toán ngoài tài liệu đã đối chiếu.
- Sơ đồ đã được kiểm tra cấu trúc XML và liên kết node/connector. Nên mở từng tệp trong Draw.io để rà lại bố cục trực quan trước khi chèn vào báo cáo.