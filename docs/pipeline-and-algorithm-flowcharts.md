# Pipeline tổng quát và Flowchart các thuật toán của PPA

Tài liệu này mô tả luồng xử lý ở mức hệ thống và các thuật toán chính đang có trong backend. Các sơ đồ Mermaid có thể xem trực tiếp trên trình xem Markdown hỗ trợ Mermaid hoặc dùng để xuất hình đưa vào báo cáo.

> **Phạm vi:** sơ đồ được đối chiếu với mã nguồn hiện tại. Đây là tài liệu mô tả triển khai, không phải kiến trúc dự kiến. Các nhánh được đánh dấu tùy chọn chỉ chạy khi có dữ liệu, cấu hình hoặc mô hình tương ứng.

## 1. Pipeline tổng quát của hệ thống

Sơ đồ thể hiện hai nhánh phân tích chính sau khi tiếp nhận bài nộp: (1) so sánh tương đồng giữa các bài trong cùng bài tập; (2) ước lượng nguồn gốc AI/Con người ở cấp bài nộp. Huấn luyện mô hình là quy trình riêng do người vận hành khởi chạy.

```mermaid
flowchart TD
    A([Giảng viên tải mã nguồn]) --> B[Upload API tiếp nhận tệp và assignmentId]
    B --> C{Tệp hợp lệ và lưu thành công?}
    C -- Không --> C1[Trả trạng thái lỗi theo từng tệp]
    C -- Có --> D[Lưu CodeSnippet và thông tin người nộp]
    D --> E[Tiền xử lý và trích xuất metrics / token / fingerprint]
    E --> F{Đã có model phân loại AI?}
    F -- Có --> G[Tạo dự đoán nguồn gốc cấp snippet và lưu kết quả]
    F -- Chưa --> G1[Giữ trạng thái unknown, không tự gán nhãn]
    G --> H[Giảng viên tạo Analysis Job]
    G1 --> H
    H --> I[Worker lấy job từ hàng đợi]
    I --> J{Loại tác vụ}
    J -- SIMILARITY --> K[So sánh từng cặp snippet]
    J -- TOKEN_CLONE --> L[Phát hiện đoạn token trùng]
    J -- AST --> M[Phân tích AST và so sánh cấu trúc]
    K --> N[Lưu kết quả và các đoạn trùng]
    L --> N
    M --> N
    N --> O[Trả trạng thái / kết quả qua API và SSE]
    O --> P[Giảng viên xem báo cáo tương đồng]
    P --> Q[API AI Highlight truy xuất dự đoán và dòng nghi vấn]
    Q --> R[Hiển thị nhãn, xác suất AI và vị trí dòng cần xem xét]
    R --> S([Giảng viên tự đánh giá cuối cùng])

    T([Người vận hành chạy ML Pipeline]) --> U[Export dữ liệu có nhãn Human / AI]
    U --> V[Kiểm tra dữ liệu và chia train / test theo nhóm]
    V --> W[Chọn đặc trưng và hiệu chỉnh threshold trên validation]
    W --> X[Huấn luyện Random Forest và đánh giá trên test]
    X --> Y[Lưu model, metadata và cập nhật phân loại]
    Y -. Model mới dùng cho dự đoán tiếp theo .-> F
```

**Diễn giải:** Upload không đồng nghĩa với việc so sánh tất cả bài nộp ngay trong cùng request. Hệ thống tiếp nhận bài nộp trước; tác vụ `SIMILARITY`, `TOKEN_CLONE` hoặc `AST` được tạo riêng và worker xử lý nền. Nhánh nhận diện AI cấp snippet phụ thuộc mô hình đã được huấn luyện và nạp thành công.

## 2. Flowchart tiếp nhận và xử lý nền

```mermaid
flowchart TD
    A([Bắt đầu]) --> B[Nhận multipart files và assignmentId]
    B --> C{Có tệp mã nguồn?}
    C -- Không --> X[Trả lỗi yêu cầu]
    C -- Có --> D[Lặp qua từng tệp]
    D --> E[Kiểm tra tên, phần mở rộng và nội dung]
    E --> F{Tệp hợp lệ?}
    F -- Không --> G[Ghi nhận lỗi của tệp]
    F -- Có --> H[Nhận diện ngôn ngữ và thông tin Actor]
    H --> I[Lưu CodeSnippet]
    I --> J[Đưa snippet vào quy trình xử lý / cập nhật trạng thái]
    G --> K{Còn tệp khác?}
    J --> K
    K -- Có --> D
    K -- Không --> L[Trả BatchUploadResponse]
    L --> M([Kết thúc upload])

    N([Yêu cầu phân tích]) --> O[Tạo AnalysisJob: QUEUED]
    O --> P[Worker polling hàng đợi]
    P --> Q{Có job và còn slot xử lý?}
    Q -- Chưa --> P
    Q -- Có --> R[Claim job và chuyển RUNNING]
    R --> S{SIMILARITY / TOKEN_CLONE / AST}
    S --> T[Chạy Use Case tương ứng]
    T --> U{Thành công?}
    U -- Có --> V[Lưu kết quả, COMPLETED]
    U -- Không --> W[Ghi lỗi, FAILED hoặc retry theo chính sách]
    V --> Z[Phát sự kiện trạng thái qua SSE]
    W --> Z
    Z --> AA([Kết thúc job])
```

Worker hiện polling theo chu kỳ cấu hình, mặc định 1.000 ms; số job đồng thời mặc định là 1. Job `RUNNING` quá thời gian giới hạn có thể được đưa lại hàng đợi để phục hồi.

## 3. Flowchart thuật toán so sánh tương đồng tổng hợp

Với mỗi cặp bài nộp, hệ thống lấy fingerprint đã lưu, nội dung đã chuẩn hóa và các chỉ số cấu trúc. Ba điểm thành phần được kết hợp theo trọng số cấu hình mặc định: Winnowing 0,60; Cosine 0,25; Structural 0,15.

```mermaid
flowchart TD
    A([Nhận cặp CodeSnippet]) --> B[Đọc fingerprint và metrics của hai snippet]
    B --> C[Tính Winnowing similarity bằng Jaccard]
    B --> D[Tokenize nội dung chuẩn hóa và tính Cosine]
    B --> E[So sánh 6 chỉ số cấu trúc]
    C --> F[Tổng hợp điểm có trọng số]
    D --> F
    E --> F
    F --> G[Truy vết các fingerprint trùng và dòng tương ứng]
    G --> H[Phân mức severity]
    H --> I{Điểm tổng >= threshold?}
    I -- Có --> J[Đánh dấu cặp đạt ngưỡng]
    I -- Không --> K[Đánh dấu cặp dưới ngưỡng]
    J --> L[Lưu điểm, điểm thành phần, cấu hình và thời gian]
    K --> L
    L --> M([Trả kết quả cặp mã nguồn])
```

Công thức triển khai:

\[
S_{overall}=0.60S_{win}+0.25S_{cos}+0.15S_{struct}
\]

Trong đó trọng số có thể thay đổi bằng cấu hình `similarity.weights.*`. Ngưỡng kết luận cặp đạt hay không đạt được truyền vào bước lưu kết quả; mức `severity` hiện được phân theo các mốc 0,40; 0,60; 0,75 và 0,90.

## 4. Flowchart thuật toán Winnowing

Tham số mặc định trong `WinnowingService`: (k=30), (w=64). Tiền xử lý xóa khoảng trắng và chuyển ký tự về chữ thường, đồng thời lưu ánh xạ vị trí ký tự về số dòng gốc.

```mermaid
flowchart TD
    A([Mã nguồn]) --> B{Rỗng?}
    B -- Có --> Z[Trả danh sách fingerprint rỗng]
    B -- Không --> C[Xóa whitespace, lowercase và lưu line mapping]
    C --> D{Độ dài sau tiền xử lý >= k?}
    D -- Không --> Z
    D -- Có --> E[Tạo các k-gram liên tiếp]
    E --> F[Tính rolling hash Rabin-Karp cho từng k-gram]
    F --> G[Đưa hash vào cửa sổ trượt kích thước w]
    G --> H[Dùng monotonic deque tìm hash nhỏ nhất mỗi cửa sổ]
    H --> I{Hash được chọn khác hash đã chọn trước?}
    I -- Có --> J[Lưu fingerprint và số dòng gốc]
    I -- Không --> K[Bỏ qua fingerprint lặp liên tiếp]
    J --> L{Còn cửa sổ?}
    K --> L
    L -- Có --> G
    L -- Không --> M([Danh sách fingerprint])
```

Đầu ra của bước này là tập fingerprint `(hash, lineNumber, kgram)`. Các fingerprint được lưu để tái sử dụng khi so sánh, thay vì phải tính lại toàn bộ cho mỗi cặp.

## 5. Flowchart Jaccard Similarity

Jaccard được dùng để so sánh hai tập hash fingerprint. Với hai tập rỗng, hàm Jaccard trả 100%; nếu chỉ một tập rỗng, trả 0%. Riêng `WinnowingService.calculateSimilarity()` kiểm tra fingerprint rỗng trước và trả 0 cho trường hợp này.

```mermaid
flowchart TD
    A([Hai tập fingerprint A, B]) --> B{A hoặc B null?}
    B -- Có --> Z[Trả 0]
    B -- Không --> C{Cả hai tập rỗng?}
    C -- Có --> Y[Trả 100%]
    C -- Không --> D{Một tập rỗng?}
    D -- Có --> Z
    D -- Không --> E[Sắp xếp hai tập hash]
    E --> F[Khởi tạo i, j và intersection = 0]
    F --> G{Còn phần tử ở cả hai tập?}
    G -- Không --> H[Tính union = |A| + |B| - intersection]
    G -- Có --> I[So sánh A[i] và B[j]]
    I -- A[i] < B[j] --> J[Tăng i]
    I -- A[i] > B[j] --> K[Tăng j]
    I -- Bằng nhau --> L[Tăng intersection, i và j]
    J --> G
    K --> G
    L --> G
    H --> M[Tính intersection / union x 100%]
    M --> N([Điểm Jaccard])
```

## 6. Flowchart Cosine trên vector tần suất token

**Lưu ý thuật ngữ:** hàm trong `SimilarityCalculationService` có tên `calculateTfidfSimilarity`, nhưng phần cài đặt hiện tại đếm Term Frequency (TF) và tính Cosine trên vector tần suất; chưa thấy bước tính Inverse Document Frequency (IDF). Vì vậy, khi mô tả đúng mã nguồn nên gọi là **Cosine Similarity trên vector tần suất token**, không khẳng định đây là TF-IDF đầy đủ.

```mermaid
flowchart TD
    A([Hai đoạn mã đã chuẩn hóa]) --> B[Tokenize bằng CLexerParse]
    B --> C[Loại COMMENT, EOF, PREPROCESSOR và WHITESPACE]
    C --> D{Lexer lỗi hoặc không khả dụng?}
    D -- Có --> E[Fallback tách token bằng biểu thức đơn giản]
    D -- Không --> F[Giữ token hợp lệ và chuyển lowercase]
    E --> G[Đếm tần suất từng token TF]
    F --> G
    G --> H[Tạo hợp từ vựng chung]
    H --> I[Tạo hai vector tần suất trên cùng thứ tự từ vựng]
    I --> J{Một vector có norm bằng 0?}
    J -- Có --> K[Trả 0]
    J -- Không --> L[Tính tích vô hướng và hai chuẩn vector]
    L --> M[Cosine = dot / normA x normB]
    M --> N([Điểm Cosine từ 0 đến 1])
```

## 7. Flowchart Structural Similarity

Điểm cấu trúc hiện được tính bằng trung bình độ tương đồng của sáu thuộc tính: số dòng, số hàm, số vòng lặp, số điều kiện, độ phức tạp Cyclomatic và số định danh duy nhất. Với mỗi thuộc tính, công thức là `min(x1,x2) / max(x1,x2)`; hai giá trị cùng bằng 0 được xem là giống nhau hoàn toàn.

```mermaid
flowchart TD
    A([Metrics của hai snippet]) --> B{Có đủ cả hai bộ metrics?}
    B -- Không --> Z[Trả 0]
    B -- Có --> C[Đọc 6 thuộc tính cấu trúc]
    C --> D[So sánh số dòng]
    D --> E[So sánh số hàm]
    E --> F[So sánh số vòng lặp]
    F --> G[So sánh số điều kiện]
    G --> H[So sánh Cyclomatic Complexity]
    H --> I[So sánh số định danh duy nhất]
    I --> J[Tính min / max cho từng thuộc tính]
    J --> K[Lấy trung bình 6 điểm]
    K --> L([Structural Similarity])
```

## 8. Flowchart AST-CC

AST-CC so sánh đa tập chữ ký cây con (subtree signature) của hai AST. Chữ ký bao gồm hash và kích thước cây con; các kết quả khớp nhỏ hơn 3 nút không được đưa vào danh sách đoạn khớp hiển thị.

```mermaid
flowchart TD
    A([Hai AST]) --> B{Cả hai AST null?}
    B -- Có --> C[Điểm 100%]
    B -- Không --> D{Một AST null?}
    D -- Có --> E[Điểm 0%]
    D -- Không --> F[Duyệt đệ quy từng cây]
    F --> G[Tính subtree hash và subtree size]
    G --> H[Đếm tần suất từng chữ ký hash + size]
    H --> I[Hợp nhất tập chữ ký của hai cây]
    I --> J[Tính intersection = tổng min(count1,count2)]
    J --> K[Tính union = tổng max(count1,count2)]
    K --> L[Thu thập subtree trùng có size >= 3]
    L --> M[Sắp xếp giảm dần theo kích thước]
    M --> N[Loại các kết quả con nằm trong subtree lớn đã chọn]
    N --> O{Union > 0?}
    O -- Có --> P[Similarity = intersection / union]
    O -- Không --> Q[Giữ điểm mặc định 0]
    P --> R([Điểm AST-CC và danh sách subtree khớp])
    Q --> R
    C --> R
    E --> R
```

AST-CC chỉ chạy khi luồng phân tích AST đã tạo được cây hợp lệ. Đây là nhánh phân tích cấu trúc riêng, không đồng nhất với ba thành phần điểm trong công thức similarity tổng hợp ở mục 3.

## 9. Flowchart trích xuất đặc trưng cho nhận diện AI

Quy trình kết hợp metrics mã nguồn đã tính, các đặc trưng dẫn xuất và đặc trưng stylometry. `MlFeatureVectorBuilder` tạo vector đầy đủ theo schema; khi huấn luyện, pipeline chỉ chọn các feature ứng viên và loại các feature proxy kích thước theo danh sách cấu hình trong mã nguồn.

```mermaid
flowchart TD
    A([Mã nguồn / CodeFeatureMetrics]) --> B[Phân tích metrics cơ bản]
    B --> C[Đặc trưng cấu trúc: dòng, hàm, vòng lặp, điều kiện, độ phức tạp]
    B --> D[Đặc trưng phong cách: comment, naming, indentation, token]
    B --> E[Đặc trưng lexical / stylometry]
    C --> F[Tính derived features]
    D --> F
    E --> G[StylometryFeatureExtractor]
    F --> H[Chuẩn hóa giá trị thiếu và ghép vector]
    G --> H
    H --> I[Ánh xạ theo FEATURE_NAMES và model schema]
    I --> J([Vector đặc trưng đầu vào ML])
```

Nhóm stylometry hiện có các đặc trưng như identifier entropy, naming pattern, phương sai độ dài định danh, comment language score, token entropy, operator entropy, phân bố statement và độ nhất quán thụt lề.

## 10. Flowchart huấn luyện và đánh giá Random Forest

```mermaid
flowchart TD
    A([Người vận hành chạy ML Pipeline]) --> B[Export dữ liệu có nhãn Human / AI]
    B --> C[Loại unknown, loại bản ghi trùng và chia nhóm assignment / actor]
    C --> D[Kiểm tra rò rỉ assignment giữa train và test]
    D --> E{Có dữ liệu train hợp lệ?}
    E -- Không --> X[Dừng pipeline và báo lỗi dữ liệu]
    E -- Có --> F[Tách train thành fit và validation theo nhóm]
    F --> G[Loại feature phương sai bằng 0 trên fit]
    G --> H{Đủ mẫu cho chọn feature?}
    H -- Có --> I[Train tạm và permutation importance trên validation]
    H -- Không --> J[Dùng toàn bộ feature candidate]
    I --> K[Chọn tối đa 20 feature]
    J --> K
    K --> L[Train tạm trên fit và hiệu chỉnh threshold bằng validation với FPR mục tiêu]
    L --> M[Train mô hình cuối trên toàn bộ train]
    M --> N[Group-aware Cross Validation trên train]
    N --> O[Đánh giá một lần trên test độc lập]
    O --> P[Tính Accuracy, Precision, Recall, F1, AUC, FPR và Confusion Matrix]
    P --> Q[Lưu model và model metadata]
    Q --> R[Phân loại lại các snippet có nhãn]
    R --> S([Hoàn tất])
```

Mô hình cấp snippet hiện dùng Random Forest trong Weka: baseline 100 cây, final model 300 cây và ensemble partner 150 cây. Việc hiệu chỉnh threshold được thực hiện trên validation; test chỉ dùng để đánh giá cuối, không dùng chọn đặc trưng hoặc threshold.

## 11. Flowchart dự đoán AI / Con người ở cấp snippet

```mermaid
flowchart TD
    A([Yêu cầu phân loại snippet]) --> B{Model đã train và nạp?}
    B -- Không --> C[Trả unknown, không tự gán nhãn]
    B -- Có --> D{Có CodeFeatureMetrics?}
    D -- Không --> C
    D -- Có --> E[Tạo vector bằng MlFeatureVectorBuilder]
    E --> F[Chọn đúng feature theo schema của model]
    F --> G[Random Forest dự đoán phân phối xác suất]
    G --> H[Lấy P(AI) và P(Human)]
    H --> I{P(AI) nằm trong vùng không chắc chắn?}
    I -- Có --> J[Gán nhãn trung gian]
    I -- Không --> K{P(AI) >= threshold?}
    K -- Có --> L[Gán nhãn AI]
    K -- Không --> M[Gán nhãn Human]
    J --> N[Lưu nhãn, P(AI), model version và inference time]
    L --> N
    M --> N
    N --> O([Trả kết quả cho ứng dụng])
```

## 12. Flowchart phát hiện dòng mã nghi vấn

Điểm dòng có thể kết hợp xác suất từ line-level model (nếu bật và đã nạp) với heuristic. Nếu không có dự đoán từ line model, hệ thống dùng heuristic; nếu có xác suất AI cấp file thì kết hợp xác suất đó với heuristic.

```mermaid
flowchart TD
    A([Mã nguồn và P(AI) cấp file nếu có]) --> B[Tách mã thành các dòng và trích đặc trưng dòng]
    B --> C{Dòng rỗng?}
    C -- Có --> D[Bỏ qua khi lập danh sách nghi vấn]
    C -- Không --> E[Tính điểm heuristic: identifier, naming, indentation, comment, literal và cấu trúc dòng]
    E --> F{Line model được bật và dự đoán hợp lệ?}
    F -- Có --> G[Điểm = 0.7 x P(AI dòng) + 0.3 x heuristic]
    F -- Không --> H{Có P(AI) cấp file?}
    H -- Có --> I[Điểm = 0.3 x P(AI file) + 0.7 x heuristic]
    H -- Không --> J[Điểm = heuristic]
    G --> K{Điểm >= threshold?}
    I --> K
    J --> K
    K -- Có --> L[Thêm dòng, điểm và lý do vào danh sách]
    K -- Không --> M[Không đưa vào danh sách nghi vấn]
    L --> N{Còn dòng?}
    M --> N
    D --> N
    N -- Có --> B
    N -- Không --> O([Trả danh sách dòng nghi vấn])
```

**Lưu ý cấu hình:** `ppa.ml.line-model-enabled` mặc định là `false`. Quan trọng hơn, `RunMlPipelineUseCase.trainLineModel()` hiện chủ động trả trạng thái *disabled* vì chưa có dữ liệu gán nhãn từng dòng đáng tin cậy. Vì vậy pipeline huấn luyện thông thường hiện không huấn luyện line-level model; nhánh heuristic là đường chạy mặc định. Chỉ mô tả nhánh model như một khả năng có điều kiện khi mô hình được cung cấp và bật cấu hình.

## 13. Flowchart phát hiện Token Clone (STSC)

Thuật toán dùng `CLexerParse` để tách token. Identifier, number, string literal và char literal được chuẩn hóa thành `$p`; keyword, toán tử và dấu phân cách được giữ nguyên. Một đoạn được ghi nhận khi có ít nhất 20 token liên tiếp giống nhau.

```mermaid
flowchart TD
    A([Hai snippet cùng ngôn ngữ tương thích]) --> B[Tokenize bằng CLexerParse]
    B --> C[Loại TOKEN_EOF và PREPROCESSOR]
    C --> D[Chuẩn hóa identifier / number / string / char thành placeholder]
    D --> E{Danh sách token hai bên đều có dữ liệu?}
    E -- Không --> Z[Không có clone]
    E -- Có --> F[Tạo index hash token của snippet 2 theo vị trí]
    F --> G[Duyệt từng token của snippet 1]
    G --> H[Tìm vị trí ứng viên cùng hash trong snippet 2]
    H --> I[So sánh token thực tế để xác nhận]
    I --> J[Mở rộng hai dãy token liên tiếp giống nhau]
    J --> K{Độ dài đoạn >= 20 token?}
    K -- Có --> L[Lưu vị trí dòng, độ dài và preview đoạn clone]
    K -- Không --> M[Bỏ qua đoạn ngắn]
    L --> N{Còn ứng viên / token?}
    M --> N
    N -- Có --> G
    N -- Không --> O[Tính maxMatch và tổng số token khớp]
    O --> P[Tính điểm STSC bằng Dice với maxMatch]
    P --> Q[Tính điểm tổng PlagiarismMatch bằng Dice với tổng token khớp]
    Q --> R[Lưu kết quả cặp và từng MatchedSegment]
    R --> S([Báo cáo đoạn token trùng])
    Z --> S
```

Trong nhánh này có hai mức điểm cần phân biệt: `StscIlcsResult.similarityScore` dùng độ dài đoạn khớp dài nhất (`maxMatch`), còn `PlagiarismMatch` tổng hợp dùng tổng số token thuộc các đoạn khớp (`totalMatchedTokens`). Cả hai đều dùng Sørensen–Dice: `2 × sốTokenKhớp / (totalTokens1 + totalTokens2)`. Không nhầm công thức này với điểm Jaccard của Winnowing.

## 14. Flowchart phân tích và tạo AST

```mermaid
flowchart TD
    A([Snippet đã có nội dung chuẩn hóa]) --> B{Có AstParserService?}
    B -- Có --> C[Gọi parser C/C++ có kiểm soát]
    C --> D{Tạo được AST?}
    D -- Có --> E[Lưu AST JSON và thông tin parser]
    D -- Không --> F{Ngôn ngữ không được hỗ trợ?}
    F -- Có --> X[Bỏ qua fallback]
    F -- Không --> G[Thử parser C++ thực thi ngoài]
    B -- Không --> G
    G --> H{Có executable parser?}
    H -- Không --> I[Tạo Pseudo-AST bằng Java Regex]
    H -- Có --> J[Ghi mã nguồn tạm và chạy parser]
    J --> K{Exit code thành công và có JSON?}
    K -- Có --> L[Đọc JSON và dựng AstNode]
    K -- Không --> I
    E --> M[Tính số node, độ sâu, node nhánh và node lá]
    L --> M
    I --> M
    M --> N[Lưu AstAnalysis và quan hệ cha-con AstNode]
    N --> O([AST sẵn sàng cho bước so sánh])
    X --> P([Không tạo AST cho snippet])
```

AstProcessingService ưu tiên parser được cung cấp qua `AstParserService`; nếu không tạo được cây và không thuộc trường hợp ngôn ngữ không hỗ trợ, hệ thống thử executable parser. Khi executable không có hoặc chạy lỗi, hệ thống có thể tạo Pseudo-AST bằng Regex. Pseudo-AST là fallback, không tương đương AST đầy đủ từ parser C/C++.

## 15. Flowchart so sánh các cặp AST trong bài tập

```mermaid
flowchart TD
    A([Nhận assignmentId và threshold]) --> B[Lấy các snippet đã processed]
    B --> C{Có ít nhất hai snippet?}
    C -- Không --> Z[Trả báo cáo rỗng]
    C -- Có --> D[Đọc AstAnalysis và dựng lại cây AstNode]
    D --> E{Có ít nhất hai AST hợp lệ?}
    E -- Không --> Z
    E -- Có --> F[Sinh tất cả cặp AST i < j]
    F --> G[AST-CC tính similarity và subtree khớp]
    G --> H{Similarity >= threshold?}
    H -- Có --> I[Chọn tối đa 5 subtree khớp lớn nhất]
    I --> J[Thêm cặp vào báo cáo]
    H -- Không --> K[Không đưa cặp vào danh sách kết quả]
    J --> L{Còn cặp chưa so sánh?}
    K --> L
    L -- Có --> G
    L -- Không --> M[Sắp xếp kết quả giảm dần theo similarity]
    M --> N([Trả AST report])
    Z --> N
```

Luồng này so sánh mọi cặp AST hợp lệ trong cùng assignment, do đó số cặp tối đa với (n) cây là (n(n-1)/2). Ngưỡng mặc định của `DetectAstPlagiarismUseCase` là 0,40 nếu request không truyền ngưỡng khác.

## 16. Bảng liên kết thuật toán với mã nguồn

| Thành phần / thuật toán | Lớp triển khai tiêu biểu |
|---|---|
| Điều phối job nền | `AnalysisJobWorker`, `AnalysisJobService` |
| Tính tương đồng tổng hợp | `SimilarityCalculationService` |
| Winnowing | `WinnowingService` |
| Jaccard | `JaccardSimilarityService` |
| Cosine trên tần suất token | `SimilarityCalculationService.calculateTfidfSimilarity()` |
| Structural Similarity | `SimilarityCalculationService.calculateStructuralSimilarity()` |
| AST-CC | `ASTCCSimilarityService` |
| Tạo vector đặc trưng ML | `MlFeatureVectorBuilder`, `FeatureEngineeringService` |
| Stylometry | `StylometryFeatureExtractor` |
| Huấn luyện / đánh giá ML | `RunMlPipelineUseCase`, `WekaClassificationService`, `MlExportService` |
| Dự đoán AI / Con người | `AiOriginClassificationService`, `WekaClassificationService` |
| Highlight dòng nghi vấn | `AiHighlightService`, `AiLineDetectionService`, `LineFeatureExtractor` |
| Token Clone / STSC | `TokenCloneDetectionService`, `DetectTokenClonesUseCase` |
| Tạo và lưu AST | `AstProcessingService`, `AstParserService` |
| So sánh các cặp AST | `DetectAstPlagiarismUseCase`, `ASTCCSimilarityService` |

## 17. Lưu ý khi đưa vào báo cáo

1. Dùng mục 1 làm hình pipeline tổng quát ở đầu phần phương pháp đề xuất / thiết kế giải pháp.
2. Dùng mục 2 để giải thích trình tự tiếp nhận bài nộp và xử lý bất đồng bộ.
3. Chọn các flowchart từ mục 3 đến mục 15 theo đúng thuật toán thực sự trình bày trong phần phương pháp; không nhất thiết đưa tất cả vào một trang.
4. Mỗi hình nên có chú thích tên thuật toán, đầu vào, đầu ra và mã nguồn triển khai tương ứng.
5. Giữ rõ sự khác biệt giữa **so sánh tương đồng mã nguồn** và **nhận diện nguồn gốc AI/Con người**: đây là hai nhánh phân tích khác mục tiêu và không dùng chung một điểm kết luận.

