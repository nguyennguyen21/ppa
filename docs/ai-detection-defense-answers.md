# Câu hỏi và câu trả lời bảo vệ đề tài – Phần nhận diện mã nguồn AI

Tài liệu này chỉ trình bày phạm vi nhận diện nguồn gốc mã nguồn AI/Con người của hệ thống PPA. Nội dung được viết theo hướng trả lời vấn đáp, có thể chỉnh sửa để đưa vào báo cáo hoặc slide.

## 1. Tên đề tài và lý do lựa chọn

### Câu 1. Đề tài của em là gì?

Đề tài của em là **“Xây dựng ứng dụng hỗ trợ phát hiện mã nguồn do AI sinh ra cho việc đánh giá bài tập lập trình C/C++”**. Trong phạm vi phần AI, hệ thống phân tích các đặc trưng của mã nguồn và sử dụng mô hình học máy để ước lượng mã được viết bởi con người hay có khả năng được tạo bởi AI. Kết quả được trình bày cho giảng viên tham khảo khi đánh giá bài tập.

### Câu 2. Vì sao em chọn đề tài này?

Các công cụ AI có thể tạo mã C/C++ nhanh và ngày càng được sử dụng trong học tập. Khi giảng viên đánh giá bài tập, chỉ đọc kết quả chạy chương trình có thể chưa đủ để hiểu quá trình sinh viên thực hiện bài làm. Vì vậy, em chọn nghiên cứu một công cụ phân tích đặc trưng mã nguồn để cung cấp thêm thông tin về khả năng mã được tạo bởi AI. Đề tài cũng phù hợp với kiến thức lập trình, xử lý dữ liệu và học máy mà em đã học.

### Câu 3. Mục tiêu của phần nhận diện AI là gì?

Mục tiêu là xây dựng pipeline nhận dữ liệu mã nguồn C/C++, xử lý và trích xuất đặc trưng, huấn luyện mô hình phân loại AI/Con người, đánh giá mô hình trên dữ liệu tách biệt và tích hợp kết quả vào ứng dụng web. Hệ thống cung cấp nhãn dự đoán, xác suất AI, thông tin phiên bản mô hình và các dòng mã cần giảng viên chú ý.

### Câu 4. Phần AI giải quyết vấn đề gì và có giới hạn gì?

Phần AI giúp giảng viên sàng lọc bài nộp cần xem xét thêm bằng cách đưa ra ước lượng nguồn gốc mã nguồn. Kết quả phụ thuộc vào dữ liệu huấn luyện, bài tập, mô hình và cách sinh mã. Mã do con người viết có thể có phong cách giống AI; mã AI được chỉnh sửa cũng có thể giống mã con người. Do đó, hệ thống không thể khẳng định chắc chắn tác giả chỉ dựa trên dự đoán.

## 2. Khảo sát, tìm hiểu và phân tích

### Câu 5. Em đã khảo sát và tìm hiểu đề tài theo những bước nào?

Em thực hiện theo các bước: (1) tìm hiểu nhu cầu giảng viên khi đánh giá bài tập C/C++; (2) khảo sát các nghiên cứu và cách tiếp cận nhận diện mã AI dựa trên đặc trưng mã nguồn; (3) xác định dữ liệu cần có và cách gán nhãn Human/AI; (4) khảo sát các nhóm đặc trưng về độ dài, cấu trúc, định danh, bình luận và token; (5) lựa chọn mô hình học máy và phương pháp đánh giá; (6) phân tích kiến trúc ứng dụng hiện tại để tích hợp pipeline; (7) xác định giới hạn và cách trình bày kết quả cho giảng viên.

### Câu 6. Dữ liệu dùng cho phần AI gồm những gì?

Mỗi mẫu dữ liệu gắn với mã bài nộp, mã bài tập, tác nhân/người nộp, ngôn ngữ, nhãn và bộ đặc trưng. Hai nhãn dùng trong huấn luyện là `human` (0) và `ai` (1); mẫu `unknown` được loại khỏi huấn luyện có giám sát. Nội dung mã được chuẩn hóa và loại trùng theo hash nội dung chuẩn hóa kết hợp nhãn.

### Câu 7. Vì sao phải chia dữ liệu theo bài tập?

Các bài trong cùng một bài tập thường có yêu cầu và cấu trúc lời giải tương tự. Nếu bài của cùng một đề xuất hiện ở cả tập huấn luyện và kiểm thử, mô hình có thể học đặc điểm riêng của đề thay vì đặc điểm nguồn gốc mã. Vì vậy, hệ thống chia nhóm theo `assignmentId`, bảo đảm một bài tập chỉ thuộc một tập dữ liệu trong lần chia đó, nhằm giảm rò rỉ dữ liệu và đánh giá khả năng khái quát tốt hơn.

### Câu 8. Em trích xuất những đặc trưng nào?

Hệ thống hiện định nghĩa 78 đặc trưng số, gồm các nhóm:

- Đặc trưng dòng và định dạng: số dòng, độ dài dòng, dòng trống, khoảng trắng, độ nhất quán thụt lề.
- Đặc trưng cấu trúc: số hàm, biến, tham số, vòng lặp, điều kiện, câu lệnh trả về, độ sâu lồng nhau và độ phức tạp.
- Đặc trưng định danh: số lượng, độ dài, mật độ, entropy và tính nhất quán tên biến/hàm.
- Đặc trưng bình luận: tỷ lệ, mật độ, số bình luận trên hàm/câu lệnh và các chỉ số liên quan.
- Đặc trưng token và C++: số token, tỷ lệ token duy nhất, độ dài token, một số cấu trúc C++ hiện đại và câu lệnh nhập/xuất.

Các đặc trưng được tính từ bộ trích xuất hiện tại; một số chỉ số cấu trúc là ước lượng dựa trên xử lý mã/regex, chưa phải toàn bộ được phân tích bằng AST.

Ghi chú về con số: mô hình hiện tại sử dụng 54 đặc trưng (chọn từ 78 đặc trưng tổng: 34 cơ sở + 29 dẫn xuất + 15 lexical). Con số 34 chỉ là số đặc trưng cơ sở hoặc số mẫu kiểm tra trong một số màn hình/ảnh chụp, không phải số đặc trưng dùng để huấn luyện. Khi đưa Hình 3 vào bài, cần ghi rõ mô hình dùng 54 đặc trưng để tránh hiểu nhầm với 34 mẫu kiểm tra.

Ghi chú về tên "PPA": PPA là tên viết tắt của ứng dụng/hệ thống được kiểm thử ở cả giao diện frontend và backend. Tên này xuất hiện trong hình như tên ứng dụng được đánh giá, không phải tên mô hình hay thuật toán.
### Câu 9. Quy trình nhận diện AI hoạt động như thế nào?

```mermaid
flowchart TD
    A[Nhận mã nguồn C/C++] --> B[Chuẩn hóa và kiểm tra dữ liệu]
    B --> C[Trích xuất 78 đặc trưng]
    C --> D[Kiểm tra đặc trưng và nhãn]
    D --> E[Chia train/test theo assignmentId]
    E --> F[Chọn đặc trưng và hiệu chỉnh ngưỡng trên validation]
    F --> G[Huấn luyện mô hình Weka Random Forest]
    G --> H[Đánh giá trên test độc lập]
    H --> I[Lưu mô hình và metadata]
    I --> J[Dự đoán AI/Con người cho bài nộp]
    J --> K[Hiển thị P(AI), nhãn, phiên bản và thông tin cần xem xét]
```

### Câu 10. Vì sao em chọn mô hình học máy này?

Trong phiên bản hệ thống, phần phân loại nguồn gốc sử dụng mô hình Random Forest triển khai bằng Weka. Random Forest kết hợp nhiều cây quyết định, có thể xử lý dữ liệu đặc trưng dạng số và học các quan hệ phi tuyến giữa các đặc trưng. Mô hình cũng cho phép xem xét mức độ đóng góp của đặc trưng trong pipeline đánh giá. Việc chọn mô hình cuối cùng cần dựa trên kết quả thực nghiệm cùng dữ liệu hiện có, không chỉ dựa trên ưu điểm lý thuyết.

### Câu 11. Em đánh giá mô hình bằng những chỉ số nào?

Em sử dụng Accuracy, Precision, Recall, F1 và AUC-ROC; đồng thời xem ma trận nhầm lẫn và tỷ lệ dự đoán nhầm Human thành AI (False Positive Rate – FPR). Với bài toán này, FPR cần được chú ý vì một dự đoán AI sai có thể khiến giảng viên hiểu nhầm bài làm của sinh viên. Ngưỡng dự đoán được hiệu chỉnh trên validation, trong đó pipeline có cơ chế tìm ngưỡng theo giới hạn FPR mục tiêu; tập test chỉ dùng để đánh giá cuối cùng.

### Câu 12. Vì sao cần validation và test riêng?

Tập validation được dùng cho các quyết định trong quá trình xây dựng mô hình, chẳng hạn chọn đặc trưng và hiệu chỉnh ngưỡng. Tập test được giữ riêng để đo hiệu năng sau khi các quyết định đó đã hoàn tất. Nếu dùng test để chọn ngưỡng hoặc đặc trưng, kết quả báo cáo sẽ lạc quan hơn thực tế vì mô hình đã gián tiếp được điều chỉnh theo test.

### Câu 13. Em xử lý trường hợp mô hình chưa sẵn sàng hoặc dự đoán không chắc chắn như thế nào?

Nếu mô hình chưa được huấn luyện, thiếu đặc trưng hoặc không thể suy luận, hệ thống trả trạng thái `unknown` thay vì tự gán AI hay Human. Khi xác suất nằm trong vùng không chắc chắn, kết quả được đánh dấu để giảng viên xem xét thận trọng. Nếu được bật cấu hình, dịch vụ LLM judge có thể được gọi trong trường hợp kết quả unknown hoặc uncertain; kết quả này được ghi nhận nguồn riêng.

## 3. Phân tích và thiết kế hệ thống – riêng phần AI

### Câu 14. Tác nhân của chức năng nhận diện AI là ai?

Tác nhân chính là **Giảng viên / Người vận hành**. Giảng viên chọn bài nộp, yêu cầu xem kết quả và đối chiếu mã nguồn. Bộ xử lý nền, mô hình Weka, cơ sở dữ liệu và các dịch vụ phân tích là thành phần nội bộ của hệ thống, không phải tác nhân bên ngoài. Sinh viên là chủ thể của bài nộp; phiên bản hiện tại chưa có chức năng để sinh viên trực tiếp thao tác nhận diện.

### Câu 15. Use Case chính của phần AI gồm những gì?

Các chức năng chính gồm: chọn bài nộp cần kiểm tra; ước lượng AI/Con người; xem xác suất AI và độ tin cậy; xem dòng mã cần chú ý; đối chiếu với mã AI tham chiếu nếu chức năng thư viện mẫu được sử dụng; xem phiên bản mô hình; và đưa ra đánh giá cuối cùng. Kết quả nhận diện là thông tin tham khảo, quyết định đánh giá thuộc giảng viên.

### Câu 16. Đặc tả Use Case “Nhận diện nguồn gốc mã nguồn AI” như thế nào?

| Thuộc tính | Mô tả |
|---|---|
| Mã | UC-AI-01 |
| Tên | Xem kết quả nhận diện AI/Con người |
| Tác nhân chính | Giảng viên / Người vận hành |
| Mục tiêu | Xem nhãn dự đoán, xác suất AI, phiên bản mô hình và các dòng cần chú ý |
| Tiền điều kiện | Bài nộp tồn tại, nội dung đọc được; mô hình và đặc trưng sẵn sàng nếu cần dự đoán |
| Kích hoạt | Giảng viên mở chức năng nhận diện cho một bài nộp |
| Luồng chính | Truy xuất bài nộp → lấy kết quả mới nhất → kiểm tra phiên bản → phân loại lại nếu cần → tạo thông tin dòng nghi vấn → trả kết quả |
| Luồng thay thế | Không tìm thấy bài hoặc nội dung rỗng: trả lỗi; mô hình chưa sẵn sàng: trả unknown; xác suất chưa rõ: đánh dấu uncertain |
| Hậu điều kiện | Kết quả được hiển thị để giảng viên xem xét; nếu phân loại online thành công, kết quả có thể được lưu vào bảng phân loại nguồn gốc |

### Câu 17. Sơ đồ tuần tự của chức năng nhận diện AI ra sao?

```mermaid
sequenceDiagram
    actor GV as Giảng viên
    participant API as AiHighlightController
    participant HS as AiHighlightService
    participant OR as CodeOriginClassificationRepository
    participant OC as AiOriginClassificationService
    participant FE as SnippetMetricsService
    participant ML as WekaClassificationService
    participant DB as Cơ sở dữ liệu

    GV->>API: GET /api/v1/ai/snippets/{codeId}/highlight
    API->>HS: highlightSnippet(codeId, threshold)
    HS->>DB: Lấy bài nộp và nội dung mã
    HS->>OR: Lấy phân loại mới nhất
    OR-->>HS: Kết quả đã lưu (nếu có)
    alt Kết quả chưa có hoặc phiên bản cũ
        HS->>OC: classifyAndSaveById(codeId)
        OC->>DB: Lấy metrics của bài nộp
        OC->>ML: predictFull(featureVector)
        ML-->>OC: nhãn và P(AI)
        OC->>DB: Lưu/cập nhật phân loại
        OC-->>HS: Kết quả phân loại
    else Kết quả hiện hành
        HS->>HS: Dùng kết quả đã lưu
    end
    HS->>HS: Phân tích dòng cần chú ý bằng heuristic
    HS-->>API: AiHighlightResponse
    API-->>GV: Nhãn, P(AI), phiên bản, dòng cần chú ý
```

### Câu 18. Sơ đồ trạng thái của một kết quả nhận diện AI như thế nào?

```mermaid
stateDiagram-v2
    [*] --> ChuaCoKetQua
    ChuaCoKetQua --> DangPhanLoai: Có yêu cầu / xử lý nền
    DangPhanLoai --> AI: P(AI) đạt ngưỡng
    DangPhanLoai --> Human: P(AI) dưới ngưỡng Human
    DangPhanLoai --> TrungGian: Nằm trong vùng không chắc chắn
    DangPhanLoai --> Unknown: Model thiếu / lỗi / thiếu feature
    AI --> CanXemXet: Giảng viên mở báo cáo
    Human --> CanXemXet: Giảng viên mở báo cáo
    TrungGian --> CanXemXet: Giảng viên mở báo cáo
    Unknown --> DangPhanLoai: Model hoặc feature đã sẵn sàng
    CanXemXet --> [*]: Giảng viên hoàn tất đối chiếu
```

Sơ đồ thể hiện trạng thái nghiệp vụ khái quát. Các nhãn cụ thể trong API phụ thuộc vào kết quả phân loại và ngưỡng của phiên bản mô hình đang dùng.

### Câu 19. Sơ đồ lớp phần AI gồm những lớp nào?

```mermaid
classDiagram
    class AiHighlightController {
      +highlightSnippet(codeId, threshold)
      +highlightCode(request)
      +highlightSnippets(codeIds, threshold)
    }
    class AiHighlightService {
      +highlightSnippet(codeId, threshold)
      +highlightCode(code, language, threshold)
      +highlightSnippets(codeIds, threshold)
    }
    class AiOriginClassificationService {
      +predict(metrics)
      +classifyAndSave(snippet, metrics)
      +classifyAndSaveById(codeId)
    }
    class MlFeatureVectorBuilder {
      +toVector(metrics, featureEngineeringService)
    }
    class WekaClassificationService {
      +predictFull(vector)
      +train(samples, featureNames)
      +evaluate(samples)
    }
    class SnippetMetricsService {
      +calculateMetrics(code, language)
    }
    class CodeFeatureMetrics
    class CodeOriginClassification
    class CodeSnippet
    class AiLineDetectionService
    AiHighlightController --> AiHighlightService
    AiHighlightService --> AiOriginClassificationService
    AiHighlightService --> SnippetMetricsService
    AiHighlightService --> AiLineDetectionService
    AiOriginClassificationService --> MlFeatureVectorBuilder
    AiOriginClassificationService --> WekaClassificationService
    AiOriginClassificationService --> CodeFeatureMetrics
    AiOriginClassificationService --> CodeOriginClassification
    CodeOriginClassification --> CodeSnippet
```

### Câu 20. ERD phần nhận diện AI có những bảng chính nào?

```mermaid
erDiagram
    CODE_SNIPPETS ||--o| CODE_FEATURE_METRICS : "có đặc trưng"
    CODE_SNIPPETS ||--o{ CODE_ORIGIN_CLASSIFICATION : "có kết quả phân loại"
    CODE_SNIPPETS {
      int code_id PK
      string assignment_id
      string language
      text normalized_content
      string status
    }
    CODE_FEATURE_METRICS {
      int feature_id PK
      int codesnippets_id FK
      string feature_version
      float feature_columns_78
    }
    CODE_ORIGIN_CLASSIFICATION {
      int classification_id PK
      int codesnippets_id FK
      string predicted_origin
      decimal confidence_score
      string model_used
      string model_version
      decimal inference_time_ms
      datetime created_at
    }
```

ERD trên tập trung vào dữ liệu phục vụ nhận diện AI. `CODE_FEATURE_METRICS` có khóa `feature_id`, liên kết một-một qua `codesnippets_id` và lưu các cột đặc trưng riêng (không phải một cột vector duy nhất). `CODE_ORIGIN_CLASSIFICATION` liên kết nhiều kết quả theo bài nộp và lưu nhãn dự đoán, P(AI), tên/phiên bản mô hình và thời gian suy luận. `feature_columns_78` trong sơ đồ là ký hiệu khái quát cho các cột đặc trưng, không phải tên cột SQL.

## 4. Câu hỏi về kiểm thử và kết quả

### Câu 21. Em kiểm thử phần AI như thế nào?

Em kiểm tra các trường hợp: dữ liệu Human và AI có nhãn hợp lệ; thiếu nhãn hoặc thiếu đặc trưng; nội dung mã rỗng; mô hình chưa được nạp; dự đoán nằm trong vùng không chắc chắn; bài nộp đã có kết quả cũ khi mô hình đổi phiên bản; và API trả đúng các trường kết quả. Với pipeline huấn luyện, em kiểm tra việc tách nhóm theo bài tập, loại trùng, kiểm tra giá trị đặc trưng và báo cáo chỉ số trên test.

### Câu 22. Hệ thống hiện có thể khẳng định mô hình tổng quát tốt chưa?

Chưa thể khẳng định rộng. Tài liệu dữ liệu hiện ghi nhận tập xuất có 3 bài tập, vì vậy kết quả chỉ phản ánh dữ liệu đã thu thập và chưa đủ cơ sở để kết luận mô hình khái quát tốt cho mọi bài tập C/C++. Cần bổ sung nhiều bài tập độc lập, nhiều nguồn sinh mã AI và đánh giá theo nhóm bài tập trước khi đưa ra kết luận mạnh hơn.

### Câu 23. Chức năng phát hiện dòng AI có phải mô hình học máy cấp dòng không?

Trong trạng thái hiện tại, phần tô sáng dòng sử dụng cơ chế heuristic để chấm điểm các dòng cần chú ý. Mô hình phân loại AI/Con người chính hoạt động ở cấp bài nộp. Vì vậy, kết quả dòng mã chỉ là dấu hiệu tham khảo, không được diễn giải là mô hình đã xác định chính xác dòng nào do AI viết.

### Câu 24. Nếu giảng viên hỏi kết quả AI cao có phải bằng chứng sinh viên dùng AI không?

Em trả lời rằng không. Xác suất AI là đầu ra của mô hình dựa trên các đặc trưng mã nguồn và dữ liệu huấn luyện. Nó có thể sai khi gặp phong cách lập trình khác, bài tập chưa có trong dữ liệu hoặc mã đã được chỉnh sửa. Giảng viên cần xem mã nguồn, yêu cầu bài tập, quá trình làm bài và trao đổi trực tiếp với sinh viên trước khi đưa ra đánh giá.

## 5. Tóm tắt quy trình để trình bày miệng

“Đối với phần nhận diện AI, em xây dựng dữ liệu mã nguồn C/C++ có nhãn Human và AI, chuẩn hóa và loại trùng, sau đó trích xuất 78 đặc trưng về dòng mã, cấu trúc, định danh, bình luận và token. Dữ liệu được chia theo bài tập để hạn chế rò rỉ. Pipeline sử dụng Weka Random Forest, chọn đặc trưng và hiệu chỉnh ngưỡng trên validation, rồi đánh giá trên test độc lập bằng Accuracy, Precision, Recall, F1, AUC và FPR. Mô hình được tích hợp vào hệ thống để trả nhãn dự đoán, xác suất AI và phiên bản mô hình. Kết quả chỉ giúp giảng viên xem xét; quyết định cuối cùng vẫn do giảng viên đưa ra.”
