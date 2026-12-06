# Đặc tả các ca sử dụng chính của hệ thống PPA

## 1. Mục đích và phạm vi

Tài liệu này trình bày sơ đồ Use Case tổng quát và đặc tả năm ca sử dụng tiêu biểu của hệ thống PPA – ứng dụng hỗ trợ giảng viên phân tích bài tập lập trình, phát hiện mức độ tương đồng giữa các bài nộp và ước lượng khả năng mã nguồn được tạo bởi AI.

Sơ đồ tổng quát được lưu tại [`use-case-overview.drawio`](use-case-overview.drawio). Sơ đồ đầy đủ các chức năng được trình bày riêng tại [`use-case-diagram.drawio`](use-case-diagram.drawio).

## 2. Tác nhân

| Tác nhân | Mô tả và trách nhiệm |
|---|---|
| Giảng viên / Người vận hành | Tải bài nộp, yêu cầu phân tích, xem kết quả, theo dõi trạng thái xử lý và vận hành mô hình học máy. Đây là tác nhân tương tác chính trong phiên bản hiện tại. |
| Sinh viên | Là người nộp bài được ghi nhận trong dữ liệu. Phiên bản hiện tại chưa có luồng đăng nhập, tự nộp bài hoặc tự xem kết quả dành cho sinh viên. |
| Bộ xử lý nền của hệ thống | Thành phần nội bộ tự xử lý các bài nộp đang chờ, trích xuất đặc trưng và thực hiện phân loại khi mô hình sẵn sàng. Đây không phải tác nhân bên ngoài. |

## 3. Danh sách Use Case được đặc tả

| Mã | Tên Use Case | Mục tiêu |
|---|---|---|
| UC01 | Tiếp nhận bài nộp | Nhận một hoặc nhiều tệp mã nguồn và lưu thông tin bài nộp. |
| UC02 | Xử lý và trích xuất đặc trưng mã nguồn | Xử lý bài nộp đã lưu, phân tích mã và tạo dữ liệu đặc trưng phục vụ các bước đánh giá. |
| UC03 | Phân tích độ tương đồng giữa các bài nộp | So sánh các bài trong cùng bài tập và trả về các cặp có mức độ tương đồng. |
| UC04 | Xem kết quả nhận diện AI hoặc Con người | Xem nhãn dự đoán, xác suất AI và các dòng mã có dấu hiệu cần chú ý. |
| UC05 | Huấn luyện và đánh giá mô hình học máy | Chạy quy trình huấn luyện, đánh giá và cập nhật mô hình phân loại. |

---

## 4. Đặc tả chi tiết các Use Case

### 4.1. UC01 – Tiếp nhận bài nộp

| Thuộc tính | Nội dung |
|---|---|
| Mã Use Case | UC01 |
| Tên Use Case | Tiếp nhận bài nộp |
| Tác nhân chính | Giảng viên / Người vận hành |
| Mục tiêu | Tải một hoặc nhiều tệp mã nguồn lên hệ thống và lưu chúng theo bài tập, đợt nộp và thông tin người nộp. |
| Kích hoạt | Giảng viên chọn chức năng tải mã nguồn và gửi yêu cầu tải lên. |
| Tiền điều kiện | Người dùng truy cập được chức năng tải lên; có ít nhất một tệp được chọn; mã bài tập được cung cấp theo yêu cầu của API hiện tại. |
| Hậu điều kiện thành công | Các tệp hợp lệ được lưu thành các bài nộp; hệ thống trả về tổng số tệp thành công, thất bại và chi tiết từng tệp. Bài nộp mới được đặt ở trạng thái chờ xử lý. |

**Luồng sự kiện chính**

1. Giảng viên mở chức năng tải bài nộp.
2. Giảng viên chọn một hoặc nhiều tệp mã nguồn hoặc tệp ZIP chứa mã nguồn.
3. Giảng viên cung cấp mã bài tập và có thể nhập thêm tên người nộp, đợt nộp, ngôn ngữ, loại tác nhân hoặc tùy chọn gán nhãn theo tên tệp.
4. Hệ thống tiếp nhận danh sách tệp và kiểm tra tệp rỗng, phần mở rộng và giới hạn dung lượng.
5. Với tệp ZIP, hệ thống giải nén và kiểm tra từng tệp mã nguồn bên trong.
6. Hệ thống xác định ngôn ngữ lập trình, chuẩn hóa nội dung và tạo thông tin bài nộp.
7. Hệ thống lưu bài nộp cùng thông tin tác nhân/người nộp; mã đợt nộp được tự sinh nếu không được cung cấp.
8. Hệ thống trả kết quả tải lên, bao gồm số lượng thành công và thất bại.

**Luồng thay thế / ngoại lệ**

- 4a. Danh sách tệp rỗng: hệ thống từ chối yêu cầu và thông báo dữ liệu đầu vào không hợp lệ.
- 4b. Tệp có phần mở rộng không được hỗ trợ hoặc vượt giới hạn dung lượng: tệp đó được ghi nhận thất bại; hệ thống tiếp tục xử lý các tệp còn lại nếu có.
- 5a. Không đọc hoặc giải nén được tệp ZIP: hệ thống ghi nhận lỗi xử lý tệp ZIP.
- 6a. Không xác định được ngôn ngữ: hệ thống lưu kết quả nhận diện theo cơ chế dự phòng hiện có; việc phân tích sâu có thể không thực hiện được nếu định dạng không phù hợp.
- 7a. Một tệp không lưu được: hệ thống ghi nhận trạng thái thất bại cho tệp đó và tiếp tục xử lý các tệp khác.

**Dữ liệu đầu vào chính:** tệp mã nguồn, mã bài tập, đợt nộp, tên người nộp, ngôn ngữ, loại tác nhân và tùy chọn gán nhãn theo tên tệp.

**Kết quả đầu ra chính:** danh sách kết quả tải từng tệp, mã bài nộp được tạo, số tệp thành công và số tệp thất bại.

**Tham chiếu triển khai:** `UploadCodeFileController` (`POST /api/v1/snippets/upload`) và `UploadCodeFileUseCase`.

### 4.2. UC02 – Xử lý và trích xuất đặc trưng mã nguồn

| Thuộc tính | Nội dung |
|---|---|
| Mã Use Case | UC02 |
| Tên Use Case | Xử lý và trích xuất đặc trưng mã nguồn |
| Tác nhân chính | Giảng viên / Người vận hành (khởi phát gián tiếp thông qua thao tác tải bài nộp) |
| Thành phần nội bộ liên quan | Bộ lập lịch và bộ xử lý nền của hệ thống; đây không phải tác nhân bên ngoài |
| Mục tiêu | Phân tích bài nộp đang chờ xử lý, tạo dữ liệu chuẩn hóa và các đặc trưng cần thiết cho so sánh, phân loại. |
| Kích hoạt | Hệ thống phát hiện bài nộp ở trạng thái chờ xử lý trong hàng đợi xử lý nền. |
| Tiền điều kiện | Bài nộp đã được lưu; nội dung mã nguồn có thể đọc được; hệ thống có cấu hình bộ phân tích phù hợp. |
| Hậu điều kiện thành công | Bài nộp được cập nhật trạng thái xử lý; thông tin phân tích và đặc trưng được lưu để các chức năng tiếp theo sử dụng. Nếu mô hình phân loại sẵn sàng, hệ thống có thể lưu kết quả nhận diện nguồn gốc. |

**Luồng sự kiện chính**

1. Bộ xử lý nền tìm bài nộp đang ở trạng thái chờ xử lý.
2. Hệ thống lấy nội dung mã nguồn và thông tin ngôn ngữ của bài nộp.
3. Hệ thống chuẩn hóa nội dung và thực hiện phân tích mã nguồn theo các bước xử lý hiện có.
4. Hệ thống phân tích token, cấu trúc mã và các chỉ số đặc trưng liên quan.
5. Hệ thống lưu kết quả phân tích và bộ đặc trưng gắn với bài nộp.
6. Nếu mô hình nhận diện AI/Con người đã sẵn sàng và dữ liệu đặc trưng hợp lệ, hệ thống thực hiện dự đoán và lưu kết quả phân loại.
7. Hệ thống cập nhật trạng thái xử lý của bài nộp.

**Luồng thay thế / ngoại lệ**

- 2a. Không đọc được nội dung hoặc nội dung không hợp lệ: hệ thống ghi nhận lỗi xử lý theo cơ chế hiện có.
- 3a. Bộ phân tích không xử lý được ngôn ngữ hoặc cú pháp: hệ thống sử dụng kết quả phân tích dự phòng nếu được hỗ trợ; nếu không thể tiếp tục, bài nộp không được đánh dấu xử lý thành công.
- 5a. Không tạo được đặc trưng: hệ thống ghi nhận lỗi; các chức năng phụ thuộc đặc trưng không thể sử dụng đầy đủ cho bài nộp đó.
- 6a. Mô hình chưa được huấn luyện hoặc chưa sẵn sàng: hệ thống không ép gán nhãn dự đoán, kết quả nguồn gốc có thể ở trạng thái chưa xác định.

**Dữ liệu đầu vào chính:** nội dung mã nguồn, tên tệp, ngôn ngữ và thông tin bài nộp.

**Kết quả đầu ra chính:** trạng thái xử lý, dữ liệu token/cấu trúc và các chỉ số đặc trưng được lưu trong hệ thống; kết quả phân loại nguồn gốc nếu mô hình sẵn sàng.

**Tham chiếu triển khai:** `SnippetProcessingScheduler`, `SnippetProcessingOrchestrator`, `ProcessSingleSnippetUseCase` và các dịch vụ phân tích đặc trưng trong module `application`.

### 4.3. UC03 – Phân tích độ tương đồng giữa các bài nộp

| Thuộc tính | Nội dung |
|---|---|
| Mã Use Case | UC03 |
| Tên Use Case | Phân tích độ tương đồng giữa các bài nộp |
| Tác nhân chính | Giảng viên / Người vận hành |
| Mục tiêu | So sánh các bài nộp thuộc cùng một bài tập để tìm các cặp có mức độ tương đồng đáng chú ý. |
| Kích hoạt | Giảng viên yêu cầu tính độ tương đồng trực tiếp hoặc gửi một tác vụ phân tích loại `SIMILARITY`. |
| Tiền điều kiện | Mã bài tập hợp lệ; bài tập có bài nộp đã được xử lý và có dữ liệu đặc trưng cần thiết. |
| Hậu điều kiện thành công | Hệ thống trả về danh sách cặp bài nộp, điểm tương đồng tổng hợp, các điểm thành phần và mức độ nghiêm trọng tương ứng. Kết quả có thể được lưu trong kết quả tác vụ hoặc bộ nhớ đệm phục vụ truy vấn. |

**Luồng sự kiện chính**

1. Giảng viên chọn bài tập cần phân tích.
2. Giảng viên yêu cầu tính độ tương đồng giữa các bài nộp.
3. Hệ thống kiểm tra mã bài tập và truy xuất các bài nộp thuộc bài tập đó.
4. Hệ thống lấy dữ liệu đặc trưng của từng bài nộp.
5. Hệ thống lần lượt so sánh các cặp bài nộp trong cùng bài tập.
6. Hệ thống tính điểm tương đồng tổng hợp và các thành phần tương đồng được triển khai.
7. Hệ thống tổng hợp danh sách cặp kết quả, số lượt so sánh và số trường hợp vượt ngưỡng cảnh báo.
8. Hệ thống trả kết quả để giảng viên xem xét.

**Luồng thay thế / ngoại lệ**

- 3a. Không tìm thấy bài nộp: hệ thống trả thông báo không có dữ liệu để so sánh.
- 4a. Một trong hai bài nộp không có dữ liệu đặc trưng: cặp tương ứng bị bỏ qua và hệ thống ghi nhận cảnh báo; các cặp còn lại vẫn được xử lý.
- 5a. Lỗi khi so sánh một cặp: hệ thống ghi log lỗi của cặp đó và tiếp tục các cặp còn lại.
- 2a. Nếu gửi qua hàng đợi tác vụ bất đồng bộ, hệ thống trả mã tác vụ và trạng thái ban đầu; giảng viên theo dõi trạng thái qua API truy vấn hoặc luồng sự kiện SSE trước khi xem kết quả cuối cùng.

**Dữ liệu đầu vào chính:** mã bài tập; loại tác vụ; ngưỡng cấu hình nếu loại phân tích yêu cầu.

**Kết quả đầu ra chính:** danh sách cặp bài nộp, điểm tương đồng tổng hợp và thành phần, mức độ cảnh báo, tổng số lượt so sánh.

**Tham chiếu triển khai:** `SimilarityCalculationController`, `CalculateSimilarityUseCase`, `AnalysisJobController` và `AnalysisJobService`.

### 4.4. UC04 – Xem kết quả nhận diện AI hoặc Con người

| Thuộc tính | Nội dung |
|---|---|
| Mã Use Case | UC04 |
| Tên Use Case | Xem kết quả nhận diện AI hoặc Con người |
| Tác nhân chính | Giảng viên / Người vận hành |
| Thành phần nội bộ liên quan | Dịch vụ phân loại nguồn gốc mã nguồn và dịch vụ tô sáng dòng nghi vấn |
| Mục tiêu | Xem ước lượng nguồn gốc bài nộp, xác suất AI, phiên bản mô hình và các dòng mã có dấu hiệu cần chú ý. |
| Kích hoạt | Giảng viên mở chức năng phân tích AI hoặc yêu cầu xem chi tiết một bài nộp. |
| Tiền điều kiện | Bài nộp tồn tại và có nội dung mã nguồn; để có dự đoán từ mô hình, cần có đặc trưng hợp lệ và mô hình phân loại sẵn sàng. |
| Hậu điều kiện thành công | Hệ thống trả kết quả nguồn gốc hiện có hoặc thực hiện phân loại theo yêu cầu; thông tin tô sáng dòng nghi vấn được hiển thị nếu có. |

**Luồng sự kiện chính**

1. Giảng viên chọn một bài nộp và mở chức năng xem kết quả nhận diện AI.
2. Hệ thống truy xuất nội dung mã nguồn và kết quả phân loại mới nhất của bài nộp.
3. Hệ thống kiểm tra phiên bản mô hình được dùng cho kết quả đã lưu.
4. Nếu chưa có kết quả phù hợp hoặc kết quả cũ không còn khớp phiên bản mô hình, hệ thống thử phân loại lại theo yêu cầu.
5. Khi cần phân loại, hệ thống lấy hoặc tính dữ liệu đặc trưng và kiểm tra trạng thái sẵn sàng của mô hình.
6. Mô hình thực hiện dự đoán; hệ thống nhận nhãn, xác suất AI và thông tin phiên bản.
7. Hệ thống tổng hợp kết quả nguồn gốc và phân tích các dòng mã có dấu hiệu cần chú ý theo ngưỡng được chọn.
8. Hệ thống trả kết quả để giảng viên xem xét và đối chiếu với nội dung bài làm.

**Luồng thay thế / ngoại lệ**

- 2a. Không tìm thấy bài nộp hoặc nội dung rỗng: hệ thống không thể tạo báo cáo chi tiết và trả trạng thái không tìm thấy dữ liệu.
- 4a. Mô hình chưa sẵn sàng hoặc không có dữ liệu đặc trưng: kết quả nguồn gốc có thể là `unknown`; hệ thống không tự gán nhãn AI/Con người.
- 5a. Không thể tính đặc trưng hoặc suy luận: hệ thống ghi nhận trạng thái chưa xác định.
- 6a. Kết quả nằm trong vùng không chắc chắn: hệ thống đánh dấu cần thận trọng khi diễn giải.

**Dữ liệu đầu vào chính:** mã bài nộp, nội dung mã nguồn, dữ liệu đặc trưng (nếu đã có), ngưỡng tô sáng và mô hình phân loại hiện hành.

**Kết quả đầu ra chính:** nhãn dự đoán AI/Con người/Trung gian/Chưa xác định, xác suất AI, phiên bản mô hình, thời gian suy luận và danh sách dòng nghi vấn (nếu có).

**Tham chiếu triển khai:** `AiHighlightController`, `AiHighlightService`, `AiOriginClassificationService` và `WekaClassificationService`.

**Lưu ý nghiệp vụ:** kết quả là ước lượng hỗ trợ giảng viên, không phải bằng chứng tuyệt đối và không tự động thay thế quyết định đánh giá của giảng viên.

**Lưu ý kỹ thuật:** phần tô sáng dòng nghi vấn hiện sử dụng cơ chế phát hiện theo đặc trưng/heuristic; không mô tả đây là mô hình học máy cấp dòng đang hoạt động. Trạng thái mô hình cấp dòng được API phân biệt riêng với trạng thái mô hình phân loại nguồn gốc ở cấp bài nộp.

### 4.5. UC05 – Huấn luyện và đánh giá mô hình học máy

| Thuộc tính | Nội dung |
|---|---|
| Mã Use Case | UC05 |
| Tên Use Case | Huấn luyện và đánh giá mô hình học máy |
| Tác nhân chính | Giảng viên / Người vận hành |
| Mục tiêu | Huấn luyện mô hình từ dữ liệu đã gán nhãn, đánh giá chất lượng và cập nhật mô hình được sử dụng để nhận diện nguồn gốc mã nguồn. |
| Kích hoạt | Người vận hành yêu cầu chạy quy trình huấn luyện hoặc kích hoạt huấn luyện lại khi dữ liệu đáp ứng điều kiện. |
| Tiền điều kiện | Dữ liệu huấn luyện có nhãn hợp lệ; cấu hình tập huấn luyện/kiểm tra và môi trường chạy mô hình sẵn sàng. |
| Hậu điều kiện thành công | Mô hình và thông tin phiên bản được cập nhật; hệ thống trả về các chỉ số đánh giá và thông tin dữ liệu dùng trong lần chạy. |

**Luồng sự kiện chính**

1. Người vận hành mở chức năng quản lý mô hình.
2. Người vận hành yêu cầu chạy quy trình huấn luyện và đánh giá.
3. Hệ thống kiểm tra dữ liệu có thể sử dụng, nhãn và cấu hình tỷ lệ tập kiểm tra.
4. Hệ thống chuẩn bị dữ liệu và thực hiện các bước tiền xử lý/biến đổi đặc trưng theo pipeline.
5. Hệ thống chia dữ liệu thành tập huấn luyện và tập kiểm tra theo cấu hình.
6. Hệ thống huấn luyện mô hình phân loại.
7. Hệ thống đánh giá mô hình trên dữ liệu kiểm tra và tổng hợp các chỉ số được hỗ trợ.
8. Hệ thống lưu mô hình, phiên bản, thông tin tập dữ liệu và kết quả đánh giá.
9. Hệ thống trả kết quả cho người vận hành.

**Luồng thay thế / ngoại lệ**

- 3a. Không đủ dữ liệu có nhãn hoặc dữ liệu không hợp lệ: hệ thống dừng quy trình và trả thông báo nguyên nhân.
- 4a. Dữ liệu không đồng nhất hoặc thiếu đặc trưng bắt buộc: hệ thống báo lỗi kiểm tra dữ liệu; người vận hành cần xử lý dữ liệu trước khi chạy lại.
- 6a. Huấn luyện thất bại: hệ thống trả lỗi; không được xem lần chạy đó là mô hình mới đã sẵn sàng.
- 7a. Kết quả đánh giá không đạt yêu cầu: hệ thống vẫn cần hiển thị chỉ số để người vận hành xem xét, không nên mặc định triển khai mô hình chỉ vì quy trình chạy hoàn tất.
- 2a. Người vận hành kích hoạt huấn luyện lại trong khi một lần huấn luyện khác đang chạy hoặc chưa đủ dữ liệu: hệ thống từ chối khởi chạy và trả trạng thái tương ứng.

**Dữ liệu đầu vào chính:** dữ liệu mã nguồn đã gán nhãn, đặc trưng, tỷ lệ tập kiểm tra và cấu hình pipeline.

**Kết quả đầu ra chính:** mô hình đã huấn luyện, phiên bản mô hình, thông tin dữ liệu, các chỉ số đánh giá và danh sách đặc trưng quan trọng (nếu có).

**Tham chiếu triển khai:** `MlPipelineController`, `RunMlPipelineUseCase`, `WekaClassificationService` và `MlRetrainScheduler`.

---

## 5. Quy tắc và lưu ý khi sử dụng kết quả

1. Các kết quả tương đồng và phân loại AI chỉ có vai trò cảnh báo, cung cấp thêm thông tin cho quá trình đánh giá.
2. Không đồng nhất mức độ tương đồng cao giữa hai bài nộp với kết luận chắc chắn về hành vi sao chép.
3. Không đồng nhất xác suất AI cao với bằng chứng chắc chắn rằng sinh viên đã sử dụng AI.
4. Giảng viên cần xem nội dung mã nguồn, ngữ cảnh bài tập và các thông tin giải thích trước khi đưa ra kết luận.
5. Sinh viên hiện chỉ được ghi nhận trong dữ liệu bài nộp; không mô tả sinh viên là tác nhân thao tác trên hệ thống nếu giao diện tương ứng chưa được triển khai.

## 6. Đối chiếu với sơ đồ tổng quát

| Use Case | Nhóm chức năng trong sơ đồ chi tiết | Thành phần triển khai chính |
|---|---|---|
| UC01 | Tiếp nhận bài nộp | `UploadCodeFileController`, `UploadCodeFileUseCase` |
| UC02 | Phân tích mã nguồn | `SnippetProcessingScheduler`, `SnippetProcessingOrchestrator`, `ProcessSingleSnippetUseCase` |
| UC03 | Phân tích độ tương đồng | `SimilarityCalculationController`, `CalculateSimilarityUseCase`, `AnalysisJobService` |
| UC04 | Xem kết quả nhận diện AI/Con người | `AiHighlightController`, `AiHighlightService`, `AiOriginClassificationService`, `WekaClassificationService` |
| UC05 | Vận hành mô hình | `MlPipelineController`, `RunMlPipelineUseCase`, `MlRetrainScheduler` |


## Sơ đồ Use Case theo chức năng

Ngoài sơ đồ tổng quát và sơ đồ đầy đủ ở trên, bộ sơ đồ phân rã theo chức năng được lưu tại [use-case-mermaid/README.md](use-case-mermaid/README.md), gồm tiếp nhận/xử lý bài nộp, phân tích tương đồng, nhận diện AI, quản lý dữ liệu/mô hình và xem xét kết quả/thư viện mẫu.