# Sơ đồ Use Case hệ thống PPA

## 1. Tác nhân

| Tác nhân | Vai trò |
|---|---|
| Giảng viên / Người vận hành | Tải bài nộp, tổ chức phân tích, xem và đối chiếu kết quả, quản lý nhãn dữ liệu và vận hành mô hình. |
| Sinh viên | Là chủ thể/người được ghi nhận trong dữ liệu bài nộp, chưa phải tác nhân tương tác trực tiếp với hệ thống trong phiên bản hiện tại. |

## 2. Sơ đồ Use Case UML

Sơ đồ UML chuẩn được lưu tại [`use-case-diagram.drawio`](use-case-diagram.drawio). Mở tệp bằng draw.io (diagrams.net) để chỉnh sửa hoặc xuất PNG/PDF đưa vào báo cáo KLTN.

Nếu cần trình bày tổng quan trong báo cáo, sử dụng [`use-case-overview.drawio`](use-case-overview.drawio). Phần đặc tả luồng chính, luồng thay thế, tiền điều kiện và hậu điều kiện của năm ca sử dụng tiêu biểu được trình bày tại [`use-case-specifications.md`](use-case-specifications.md).

Các sơ đồ pipeline tổng quát, luồng xử lý và flowchart thuật toán được trình bày tại [`pipeline-and-algorithm-flowcharts.md`](pipeline-and-algorithm-flowcharts.md), gồm Winnowing, Jaccard, Cosine, Structural Similarity, AST-CC, trích xuất đặc trưng, Random Forest và phát hiện dòng nghi vấn.

Các flowchart đã được chuyển thành 15 tệp `.drawio` có thể mở và chỉnh sửa trực tiếp trong Draw.io; mã Mermaid nguồn tương ứng được giữ cạnh mỗi tệp dưới đuôi `.mmd` trong thư mục [`mermaid-drawio`](mermaid-drawio/). Danh sách và hướng dẫn mở tệp nằm trong [`mermaid-drawio/README.md`](mermaid-drawio/README.md).

### Bản Mermaid tham khảo

Mermaid Flowchart bên dưới chỉ là bản tham khảo bằng văn bản; khi trình bày chính thức, ưu tiên dùng tệp draw.io với tác nhân hình người que, ca sử dụng hình ellipse và khung System Boundary.

```mermaid
flowchart LR
    Lecturer([Giảng viên / Người vận hành])
    subgraph PPA[Hệ thống PPA – Phân tích mã nguồn C/C++]
        UC1([Tải lên mã nguồn])
        UC2([Ghi nhận thông tin bài nộp])
        UC3([Phân tích và trích xuất đặc trưng])
        UC4([Tính độ tương đồng mã nguồn])
        UC5([Phát hiện đoạn mã tương đồng])
        UC6([Nhận diện nguồn gốc AI / Con người])
        UC7([Xem kết quả phân tích])
        UC8([Xem tô sáng dòng nghi do AI])
        UC9([So sánh mã nguồn và bài tham chiếu AI])
        UC10([Xem quan hệ và cụm bài nộp])
        UC11([Quản lý nhãn người viết / AI])
        UC12([Theo dõi tiến trình tác vụ phân tích])
        UC13([Quản lý thư viện mã nguồn mẫu AI])
        UC14([Huấn luyện và đánh giá mô hình ML])
        UC15([Xem trạng thái mô hình])
    end

    Lecturer --- UC1
    Lecturer --- UC2
    Lecturer --- UC4
    Lecturer --- UC5
    Lecturer --- UC6
    Lecturer --- UC7
    Lecturer --- UC8
    Lecturer --- UC9
    Lecturer --- UC10
    Lecturer --- UC11
    Lecturer --- UC12
    Lecturer --- UC13
    Lecturer --- UC14
    Lecturer --- UC15

    UC1 -.->|include| UC2
    UC2 -.->|include| UC3
    UC4 -.->|include| UC3
    UC5 -.->|include| UC3
    UC6 -.->|include| UC3
    UC7 -.->|có thể mở rộng| UC8
    UC7 -.->|có thể mở rộng| UC9
    UC7 -.->|có thể mở rộng| UC10
    UC14 -.->|cập nhật| UC6

    classDef actor fill:#fff,stroke:#334155,stroke-width:1.5px,color:#0f172a;
    classDef usecase fill:#eff6ff,stroke:#2563eb,color:#1e3a8a;
    class Lecturer actor;
    class UC1,UC2,UC3,UC4,UC5,UC6,UC7,UC8,UC9,UC10,UC11,UC12,UC13,UC14,UC15 usecase;
```

## 3. Mô tả các ca sử dụng

| Mã | Ca sử dụng | Mô tả |
|---|---|---|
| UC01 | Tải lên mã nguồn | Gửi một hoặc nhiều tệp mã nguồn, kèm mã bài tập, ngôn ngữ và thông tin người nộp. |
| UC02 | Ghi nhận thông tin bài nộp | Lưu mã bài tập, đợt nộp, tên sinh viên, loại tác nhân và nhãn theo cấu hình tải lên. |
| UC03 | Phân tích và trích xuất đặc trưng | Phân tích mã nguồn, tách token, cấu trúc và các đặc trưng phục vụ những bước phát hiện. |
| UC04 | Tính độ tương đồng mã nguồn | Tính độ tương đồng giữa các bài trong cùng bài tập và lưu kết quả. |
| UC05 | Phát hiện đoạn mã tương đồng | Phát hiện các đoạn mã có dấu hiệu trùng lặp dựa trên token hoặc cấu trúc AST. |
| UC06 | Nhận diện nguồn gốc AI / Con người | Dùng mô hình phân loại để ước lượng nguồn gốc mã nguồn và lưu kết quả phân loại. |
| UC07 | Xem kết quả phân tích | Tra cứu kết quả theo bài tập, xem danh sách bài nộp và các chỉ số phân tích. |
| UC08 | Xem tô sáng dòng nghi do AI | Hiển thị các dòng mã có điểm nghi vấn theo ngưỡng lựa chọn. |
| UC09 | So sánh mã nguồn và bài tham chiếu AI | Xem bài tham chiếu AI gần nhất để đối chiếu với bài đang phân tích. |
| UC10 | Xem quan hệ và cụm bài nộp | Quan sát quan hệ tương đồng và kết quả phân cụm các bài mã nguồn. |
| UC11 | Quản lý nhãn người viết / AI | Cập nhật loại tác nhân cho một bài hoặc theo mẫu tên tệp trong một bài tập. |
| UC12 | Theo dõi tiến trình tác vụ phân tích | Gửi tác vụ chạy nền, xem trạng thái và nhận cập nhật tiến trình qua SSE. |
| UC13 | Quản lý thư viện mã nguồn mẫu AI | Duyệt các mẫu mã nguồn AI và sử dụng chúng làm dữ liệu tham chiếu trong giao diện phân tích. |
| UC14 | Huấn luyện và đánh giá mô hình ML | Chạy pipeline huấn luyện, xem các chỉ số đánh giá và kích hoạt huấn luyện lại khi đủ dữ liệu. |
| UC15 | Xem trạng thái mô hình | Kiểm tra phiên bản, trạng thái sẵn sàng và ngưỡng phân loại của mô hình. |

## 4. Ghi chú phạm vi

- Sơ đồ phản ánh các chức năng tìm thấy trong mã nguồn Backend và các trang Frontend tại thời điểm lập tài liệu.
- Sinh viên hiện được ghi nhận như chủ thể/người nộp bài. Giao diện hiện tại chưa thể hiện chức năng đăng nhập, tự nộp bài hoặc xem kết quả bằng tài khoản sinh viên.
- Các chức năng huấn luyện, gán nhãn và vận hành mô hình thuộc nhóm người vận hành có quyền thực hiện các thao tác quản trị dữ liệu và mô hình.
- Kết quả nhận diện AI là thông tin hỗ trợ đánh giá; người có trách nhiệm chuyên môn cần xem xét trước khi đưa ra kết luận.

## Bộ sơ đồ Use Case theo chức năng

Bộ sơ đồ Mermaid tổng thể và các sơ đồ con theo nhóm chức năng được lưu tại [use-case-mermaid/README.md](use-case-mermaid/README.md). Mỗi sơ đồ có tệp `.mmd` nguồn và tệp `.drawio` để mở, chỉnh sửa trong Draw.io.