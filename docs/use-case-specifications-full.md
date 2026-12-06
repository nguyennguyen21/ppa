# ĐẶC TẢ USE CASE ĐẦY ĐỦ – HỆ THỐNG PPA

## 1. Phạm vi và tác nhân

Tài liệu đặc tả 15 ca sử dụng theo sơ đồ `use-case-diagram.md`. Tác nhân chính là **Giảng viên / Người vận hành**. Sinh viên là chủ thể được ghi nhận trong dữ liệu bài nộp, chưa phải tác nhân tương tác trực tiếp. Bộ xử lý nền là thành phần nội bộ, không phải tác nhân bên ngoài.

Kết quả tương đồng và nhận diện AI chỉ có ý nghĩa tham khảo; giảng viên xem xét nội dung và ngữ cảnh trước khi kết luận.

## 2. Danh sách Use Case

| Mã | Tên Use Case | Mục tiêu |
|---|---|---|
| UC01 | Tải lên mã nguồn | Tiếp nhận tệp mã nguồn để phân tích. |
| UC02 | Ghi nhận thông tin bài nộp | Gắn bài nộp với bài tập, đợt nộp và người nộp. |
| UC03 | Phân tích và trích xuất đặc trưng | Tạo dữ liệu phân tích phục vụ các chức năng tiếp theo. |
| UC04 | Tính độ tương đồng mã nguồn | So sánh các bài nộp thuộc cùng bài tập. |
| UC05 | Phát hiện đoạn mã tương đồng | Xác định các đoạn mã có mức tương đồng đáng chú ý. |
| UC06 | Nhận diện nguồn gốc AI / Con người | Ước lượng khả năng mã nguồn do AI hoặc con người tạo. |
| UC07 | Xem kết quả phân tích | Tra cứu kết quả theo bài tập hoặc bài nộp. |
| UC08 | Xem tô sáng dòng nghi do AI | Xem các dòng mã có dấu hiệu cần chú ý. |
| UC09 | So sánh với mã nguồn tham chiếu AI | Đối chiếu bài nộp với mã tham chiếu AI có sẵn. |
| UC10 | Xem quan hệ và cụm bài nộp | Quan sát các nhóm bài có quan hệ tương đồng. |
| UC11 | Quản lý nhãn người viết / AI | Gán hoặc cập nhật nhãn nguồn gốc dữ liệu. |
| UC12 | Theo dõi tiến trình tác vụ phân tích | Theo dõi trạng thái và tiến trình tác vụ chạy nền. |
| UC13 | Quản lý thư viện mã nguồn mẫu AI | Duyệt và sử dụng mã nguồn mẫu làm dữ liệu tham chiếu. |
| UC14 | Huấn luyện và đánh giá mô hình ML | Huấn luyện, đánh giá và cập nhật mô hình phân loại. |
| UC15 | Xem trạng thái mô hình | Kiểm tra tình trạng và thông tin mô hình hiện hành. |

## 3. Đặc tả chi tiết

### UC01 – Tải lên mã nguồn

| Thuộc tính | Nội dung |
|---|---|
| Tác nhân chính | Giảng viên / Người vận hành |
| Mục tiêu | Đưa một hoặc nhiều tệp mã nguồn vào hệ thống. |
| Kích hoạt | Người dùng mở chức năng tải lên và chọn tệp. |
| Tiền điều kiện | Người dùng truy cập được chức năng; có tệp được chọn và mã bài tập hợp lệ theo yêu cầu. |
| Hậu điều kiện | Tệp hợp lệ được tiếp nhận; hệ thống trả kết quả thành công/thất bại theo từng tệp. |
| Luồng chính | 1. Người dùng chọn tệp mã nguồn hoặc ZIP. 2. Nhập mã bài tập và thông tin cần thiết. 3. Gửi yêu cầu tải lên. 4. Hệ thống kiểm tra định dạng, dung lượng và nội dung. 5. Hệ thống chuyển tệp hợp lệ sang bước ghi nhận bài nộp. 6. Hệ thống trả kết quả tải lên. |
| Luồng thay thế / ngoại lệ | Không chọn tệp hoặc thiếu mã bài tập: từ chối yêu cầu. Tệp sai định dạng, vượt giới hạn hoặc ZIP lỗi: ghi nhận lỗi cho tệp đó; tiếp tục xử lý tệp khác nếu có. |
| Đầu vào | Tệp mã nguồn/ZIP, mã bài tập, thông tin đợt nộp và người nộp nếu có. |
| Đầu ra | Kết quả tiếp nhận từng tệp, số lượng thành công/thất bại và thông tin bài nộp được tạo. |

### UC02 – Ghi nhận thông tin bài nộp

| Thuộc tính | Nội dung |
|---|---|
| Tác nhân chính | Giảng viên / Người vận hành; được thực hiện trong quy trình UC01. |
| Mục tiêu | Lưu thông tin định danh và phân loại bài nộp để truy xuất, nhóm và đánh giá. |
| Kích hoạt | Tệp đã qua bước kiểm tra tiếp nhận. |
| Tiền điều kiện | Có tệp mã nguồn hợp lệ và mã bài tập. |
| Hậu điều kiện | Bản ghi bài nộp được tạo với thông tin liên kết và trạng thái ban đầu. |
| Luồng chính | 1. Hệ thống nhận thông tin tệp. 2. Xác định bài tập và đợt nộp. 3. Ghi nhận tên người nộp hoặc mã định danh nếu được cung cấp. 4. Ghi nhận ngôn ngữ và nhãn tác nhân nếu có. 5. Tạo mã bài nộp. 6. Lưu nội dung và metadata. 7. Đặt bài nộp ở trạng thái chờ xử lý. |
| Luồng thay thế / ngoại lệ | Thiếu trường bắt buộc: trả lỗi xác thực. Metadata tùy chọn không có: lưu giá trị mặc định hoặc để trống theo thiết kế dữ liệu. Không lưu được bản ghi: trả lỗi và không báo thành công cho tệp đó. |
| Đầu vào | Tên tệp, nội dung, mã bài tập, đợt nộp, người nộp, ngôn ngữ, nhãn nguồn gốc nếu có. |
| Đầu ra | Mã bài nộp và bản ghi metadata đã lưu. |

### UC03 – Phân tích và trích xuất đặc trưng

| Thuộc tính | Nội dung |
|---|---|
| Tác nhân chính | Bộ xử lý nền (thành phần nội bộ); giảng viên khởi phát gián tiếp qua tải lên hoặc yêu cầu phân tích. |
| Mục tiêu | Chuẩn hóa và trích xuất dữ liệu mã nguồn cho các chức năng so sánh, phân loại. |
| Kích hoạt | Bài nộp ở trạng thái chờ xử lý hoặc có yêu cầu phân tích. |
| Tiền điều kiện | Bài nộp đã được lưu; nội dung có thể đọc được. |
| Hậu điều kiện | Kết quả phân tích và đặc trưng được lưu; trạng thái bài nộp được cập nhật. |
| Luồng chính | 1. Bộ xử lý lấy bài nộp chờ. 2. Đọc nội dung và ngôn ngữ. 3. Chuẩn hóa nội dung. 4. Phân tích token, cấu trúc và các chỉ số đặc trưng được hỗ trợ. 5. Lưu kết quả. 6. Nếu mô hình sẵn sàng, chuyển dữ liệu cho UC06. 7. Cập nhật trạng thái xử lý. |
| Luồng thay thế / ngoại lệ | Nội dung không đọc được hoặc cú pháp không hỗ trợ: ghi nhận lỗi hoặc dùng phương án dự phòng nếu có. Không tạo được đặc trưng: đánh dấu không hoàn tất; chức năng phụ thuộc dữ liệu này có thể không thực hiện được. |
| Đầu vào | Nội dung mã nguồn, ngôn ngữ và metadata bài nộp. |
| Đầu ra | Dữ liệu đã chuẩn hóa, token/cấu trúc, vector đặc trưng và trạng thái xử lý. |

### UC04 – Tính độ tương đồng mã nguồn

| Thuộc tính | Nội dung |
|---|---|
| Tác nhân chính | Giảng viên / Người vận hành |
| Mục tiêu | Tính mức độ tương đồng giữa các bài nộp thuộc cùng bài tập. |
| Kích hoạt | Người dùng yêu cầu phân tích tương đồng hoặc tạo tác vụ SIMILARITY. |
| Tiền điều kiện | Bài tập tồn tại; có bài nộp và dữ liệu cần thiết để so sánh. |
| Hậu điều kiện | Kết quả so sánh được trả về hoặc lưu trong kết quả tác vụ. |
| Luồng chính | 1. Chọn bài tập. 2. Gửi yêu cầu tính tương đồng. 3. Hệ thống truy xuất các bài nộp cùng bài tập. 4. Lấy dữ liệu phân tích. 5. So sánh các cặp bài. 6. Tính điểm tổng hợp và các thành phần được hỗ trợ. 7. Xếp kết quả và trả danh sách cặp đáng chú ý. |
| Luồng thay thế / ngoại lệ | Không có bài nộp: trả danh sách rỗng/thông báo. Thiếu đặc trưng ở một bài: bỏ qua cặp liên quan và ghi cảnh báo. Tác vụ chạy nền: trả mã tác vụ để theo dõi qua UC12. |
| Đầu vào | Mã bài tập, tùy chọn cấu hình/ngưỡng và loại phân tích. |
| Đầu ra | Danh sách cặp bài, điểm tương đồng, thành phần điểm và thông tin cảnh báo. |

### UC05 – Phát hiện đoạn mã tương đồng

| Thuộc tính | Nội dung |
|---|---|
| Tác nhân chính | Giảng viên / Người vận hành |
| Mục tiêu | Xác định các vùng mã có mức tương đồng đáng chú ý để giảng viên đối chiếu. |
| Kích hoạt | Người dùng mở chi tiết kết quả tương đồng hoặc yêu cầu phân tích đoạn mã. |
| Tiền điều kiện | Hai bài nộp tồn tại, nội dung đọc được và có dữ liệu token/cấu trúc phù hợp. |
| Hậu điều kiện | Các đoạn mã tương đồng và thông tin vị trí được hiển thị nếu thuật toán tìm thấy. |
| Luồng chính | 1. Người dùng chọn cặp bài nộp. 2. Hệ thống lấy nội dung và dữ liệu đã phân tích. 3. Thực hiện đối sánh đoạn mã theo phương pháp được cấu hình. 4. Xác định các vùng trùng/tương đồng và vị trí dòng. 5. Tổng hợp kết quả. 6. Hiển thị hai đoạn mã để giảng viên so sánh. |
| Luồng thay thế / ngoại lệ | Không tìm thấy đoạn vượt ngưỡng: hiển thị không có đoạn tương đồng đáng chú ý. Thiếu dữ liệu hoặc thuật toán không hỗ trợ: thông báo không thể phân tích chi tiết. |
| Đầu vào | Mã hai bài nộp, ngưỡng đối sánh và dữ liệu token/cấu trúc. |
| Đầu ra | Danh sách đoạn tương đồng, vị trí dòng và điểm/mức tương đồng nếu có. |

### UC06 – Nhận diện nguồn gốc AI / Con người

| Thuộc tính | Nội dung |
|---|---|
| Tác nhân chính | Giảng viên / Người vận hành; mô hình ML là thành phần xử lý nội bộ. |
| Mục tiêu | Ước lượng khả năng bài nộp thuộc nhóm AI hoặc Con người. |
| Kích hoạt | Người dùng yêu cầu nhận diện hoặc bài nộp được xử lý tự động khi mô hình sẵn sàng. |
| Tiền điều kiện | Bài nộp có đặc trưng hợp lệ; mô hình phân loại đã được nạp và sẵn sàng. |
| Hậu điều kiện | Kết quả dự đoán, xác suất và phiên bản mô hình được trả về/lưu lại. |
| Luồng chính | 1. Hệ thống lấy vector đặc trưng. 2. Kiểm tra mô hình và phiên bản. 3. Đưa vector vào bộ phân loại. 4. Nhận xác suất các lớp. 5. Áp dụng ngưỡng phân loại và vùng không chắc chắn nếu cấu hình có. 6. Lưu nhãn, xác suất và thông tin mô hình. 7. Trả kết quả cho người dùng. |
| Luồng thay thế / ngoại lệ | Mô hình chưa sẵn sàng hoặc thiếu đặc trưng: trả trạng thái chưa xác định. Xác suất nằm vùng không chắc chắn: đánh dấu cần xem xét, không tự kết luận. Lỗi suy luận: ghi nhận lỗi và không tạo kết quả giả. |
| Đầu vào | Mã bài nộp, vector đặc trưng, mô hình hiện hành và ngưỡng phân loại. |
| Đầu ra | Nhãn AI/Con người/Trung gian/Chưa xác định, xác suất, thời gian suy luận và phiên bản mô hình. |

### UC07 – Xem kết quả phân tích

| Thuộc tính | Nội dung |
|---|---|
| Tác nhân chính | Giảng viên / Người vận hành |
| Mục tiêu | Tra cứu và xem tổng hợp kết quả phân tích của bài tập hoặc bài nộp. |
| Kích hoạt | Người dùng mở trang kết quả và chọn bài tập/bài nộp. |
| Tiền điều kiện | Có dữ liệu bài tập hoặc bài nộp trong hệ thống. |
| Hậu điều kiện | Kết quả phù hợp với bộ lọc được hiển thị. |
| Luồng chính | 1. Người dùng mở trang kết quả. 2. Chọn bài tập hoặc tiêu chí lọc. 3. Hệ thống truy xuất bài nộp và kết quả đã lưu. 4. Tổng hợp trạng thái xử lý, tương đồng và kết quả AI nếu có. 5. Hiển thị danh sách và thông tin chi tiết. 6. Người dùng chọn một bài để xem sâu hơn. |
| Luồng thay thế / ngoại lệ | Không có dữ liệu phù hợp: hiển thị danh sách rỗng. Kết quả chưa sẵn sàng: hiển thị trạng thái đang xử lý/chưa có kết quả. |
| Đầu vào | Mã bài tập, mã bài nộp, bộ lọc và phân trang nếu có. |
| Đầu ra | Danh sách bài nộp, trạng thái, điểm phân tích và chi tiết kết quả. |

### UC08 – Xem tô sáng dòng nghi do AI

| Thuộc tính | Nội dung |
|---|---|
| Tác nhân chính | Giảng viên / Người vận hành |
| Mục tiêu | Làm nổi bật dòng mã có dấu hiệu cần chú ý để phục vụ việc xem xét. |
| Kích hoạt | Người dùng mở chi tiết bài nộp và chọn chức năng tô sáng. |
| Tiền điều kiện | Bài nộp có nội dung mã nguồn; cơ chế đánh dấu dòng có thể chạy. |
| Hậu điều kiện | Các dòng nghi vấn và thông tin điểm/nhãn liên quan được hiển thị nếu có. |
| Luồng chính | 1. Người dùng mở bài nộp. 2. Chọn xem tô sáng dòng. 3. Hệ thống lấy nội dung và tính điểm theo cơ chế hiện hành. 4. Áp dụng ngưỡng hiển thị. 5. Đánh dấu các dòng phù hợp. 6. Hiển thị mã nguồn và dòng được đánh dấu. |
| Luồng thay thế / ngoại lệ | Không có dòng vượt ngưỡng: hiển thị không phát hiện dòng cần tô sáng. Không thể phân tích: hiển thị thông báo. |
| Đầu vào | Mã bài nộp, nội dung mã, ngưỡng tô sáng. |
| Đầu ra | Nội dung mã nguồn có đánh dấu dòng và thông tin điểm nghi vấn nếu có. |

### UC09 – So sánh với mã nguồn tham chiếu AI

| Thuộc tính | Nội dung |
|---|---|
| Tác nhân chính | Giảng viên / Người vận hành |
| Mục tiêu | Đối chiếu bài nộp với mã nguồn AI tham chiếu đã được lưu trong hệ thống. |
| Kích hoạt | Người dùng chọn bài nộp và yêu cầu xem mã tham chiếu AI. |
| Tiền điều kiện | Bài nộp tồn tại; thư viện có mẫu tham chiếu phù hợp hoặc đã được lựa chọn. |
| Hậu điều kiện | Bài nộp và mẫu tham chiếu được hiển thị cùng kết quả đối chiếu nếu có. |
| Luồng chính | 1. Người dùng mở bài nộp. 2. Chọn chức năng so sánh tham chiếu AI. 3. Hệ thống tìm hoặc nhận mẫu tham chiếu được chọn. 4. Lấy nội dung hai mã. 5. Tính/đọc kết quả tương đồng theo chức năng hiện có. 6. Hiển thị nội dung và điểm đối chiếu. |
| Luồng thay thế / ngoại lệ | Không có mẫu phù hợp: thông báo chưa có tham chiếu. Mẫu không đọc được: không thực hiện đối chiếu. Điểm tương đồng không có: chỉ hiển thị hai nội dung để xem thủ công nếu khả dụng. |
| Đầu vào | Mã bài nộp, mã mẫu tham chiếu hoặc tiêu chí tìm mẫu. |
| Đầu ra | Mã tham chiếu, nội dung đối chiếu và kết quả tương đồng nếu có. |

### UC10 – Xem quan hệ và cụm bài nộp

| Thuộc tính | Nội dung |
|---|---|
| Tác nhân chính | Giảng viên / Người vận hành |
| Mục tiêu | Quan sát mối quan hệ tương đồng và nhóm bài nộp có đặc điểm gần nhau. |
| Kích hoạt | Người dùng mở chức năng quan hệ/cụm bài nộp. |
| Tiền điều kiện | Có kết quả tương đồng hoặc dữ liệu đặc trưng đủ để tạo quan hệ. |
| Hậu điều kiện | Đồ thị/nhóm bài nộp được hiển thị theo dữ liệu có sẵn. |
| Luồng chính | 1. Người dùng chọn bài tập. 2. Hệ thống truy xuất bài nộp và kết quả tương đồng. 3. Tạo hoặc lấy cấu trúc quan hệ/cụm đã tính. 4. Hiển thị các nút bài nộp và liên kết. 5. Người dùng chọn nút/cụm để xem thông tin chi tiết. |
| Luồng thay thế / ngoại lệ | Chưa có kết quả tương đồng: yêu cầu chạy UC04 trước hoặc hiển thị trạng thái chưa có dữ liệu. Không tạo được cụm: hiển thị danh sách bài nộp thay thế nếu có. |
| Đầu vào | Mã bài tập, kết quả tương đồng, tham số nhóm/cụm nếu được hỗ trợ. |
| Đầu ra | Quan hệ giữa bài nộp, các cụm và thông tin thành viên. |

### UC11 – Quản lý nhãn người viết / AI

| Thuộc tính | Nội dung |
|---|---|
| Tác nhân chính | Giảng viên / Người vận hành |
| Mục tiêu | Gán hoặc điều chỉnh nhãn dữ liệu để quản lý và chuẩn bị dữ liệu huấn luyện. |
| Kích hoạt | Người dùng mở chức năng quản lý nhãn hoặc cập nhật nhãn bài nộp. |
| Tiền điều kiện | Bài nộp tồn tại; người dùng có quyền cập nhật dữ liệu nhãn. |
| Hậu điều kiện | Nhãn mới được lưu và có thể được sử dụng trong pipeline dữ liệu. |
| Luồng chính | 1. Người dùng tìm bài nộp/bài tập. 2. Chọn bản ghi cần gán nhãn. 3. Chọn nhãn Người viết/AI/không xác định theo danh mục hệ thống. 4. Xác nhận cập nhật. 5. Hệ thống kiểm tra giá trị nhãn. 6. Lưu nhãn và trả kết quả. |
| Luồng thay thế / ngoại lệ | Bài nộp không tồn tại: thông báo lỗi. Nhãn không hợp lệ: từ chối cập nhật. Cập nhật hàng loạt: các bản ghi lỗi được báo riêng, không làm mất kết quả các bản ghi hợp lệ nếu xử lý từng bản ghi. |
| Đầu vào | Mã bài nộp hoặc mã bài tập, nhãn mới, tùy chọn quy tắc gán hàng loạt. |
| Đầu ra | Nhãn đã lưu và trạng thái cập nhật từng bản ghi. |

### UC12 – Theo dõi tiến trình tác vụ phân tích

| Thuộc tính | Nội dung |
|---|---|
| Tác nhân chính | Giảng viên / Người vận hành |
| Mục tiêu | Theo dõi trạng thái tác vụ phân tích chạy nền và nhận kết quả khi hoàn tất. |
| Kích hoạt | Người dùng gửi tác vụ bất đồng bộ hoặc mở trang theo dõi tác vụ. |
| Tiền điều kiện | Có mã tác vụ hợp lệ hoặc người dùng vừa tạo tác vụ. |
| Hậu điều kiện | Trạng thái và tiến trình mới nhất được hiển thị; kết quả được mở khi tác vụ hoàn tất. |
| Luồng chính | 1. Người dùng gửi yêu cầu phân tích. 2. Hệ thống tạo mã tác vụ và trạng thái ban đầu. 3. Giao diện đăng ký theo dõi trạng thái. 4. Hệ thống cập nhật tiến trình khi xử lý. 5. Giao diện nhận cập nhật qua cơ chế hiện có (ví dụ SSE) hoặc truy vấn trạng thái. 6. Khi hoàn tất, người dùng mở kết quả. |
| Luồng thay thế / ngoại lệ | Mã tác vụ không tồn tại: thông báo không tìm thấy. Kết nối theo dõi bị ngắt: giao diện có thể truy vấn lại trạng thái. Tác vụ thất bại: hiển thị trạng thái và thông tin lỗi được phép cung cấp. |
| Đầu vào | Loại tác vụ, tham số phân tích và mã tác vụ khi truy vấn. |
| Đầu ra | Mã tác vụ, trạng thái, tiến trình, thời điểm cập nhật và kết quả/lỗi cuối cùng. |

### UC13 – Quản lý thư viện mã nguồn mẫu AI

| Thuộc tính | Nội dung |
|---|---|
| Tác nhân chính | Giảng viên / Người vận hành |
| Mục tiêu | Duyệt và sử dụng các mã nguồn mẫu AI làm dữ liệu tham chiếu trong phân tích. |
| Kích hoạt | Người dùng mở thư viện mã nguồn mẫu AI. |
| Tiền điều kiện | Thư viện hoặc dữ liệu mẫu có thể truy cập. |
| Hậu điều kiện | Danh sách mẫu được hiển thị; mẫu được chọn có thể dùng trong UC09 nếu tương thích. |
| Luồng chính | 1. Người dùng mở thư viện. 2. Hệ thống tải danh sách mẫu. 3. Người dùng tìm kiếm/lọc theo bài tập, ngôn ngữ hoặc metadata nếu có. 4. Chọn một mẫu. 5. Hệ thống hiển thị nội dung và thông tin mẫu. 6. Người dùng chọn dùng mẫu để đối chiếu. |
| Luồng thay thế / ngoại lệ | Thư viện rỗng: hiển thị chưa có mẫu. Mẫu không đọc được: thông báo lỗi mẫu đó. Bộ lọc không có kết quả: hiển thị danh sách rỗng. |
| Đầu vào | Tiêu chí tìm kiếm/lọc và mã mẫu nếu chọn cụ thể. |
| Đầu ra | Danh sách mẫu, metadata và nội dung mẫu được chọn. |

### UC14 – Huấn luyện và đánh giá mô hình ML

| Thuộc tính | Nội dung |
|---|---|
| Tác nhân chính | Giảng viên / Người vận hành |
| Mục tiêu | Huấn luyện mô hình từ dữ liệu có nhãn, đánh giá hiệu năng và cập nhật mô hình khi phù hợp. |
| Kích hoạt | Người vận hành yêu cầu chạy pipeline huấn luyện/đánh giá. |
| Tiền điều kiện | Có dữ liệu nhãn hợp lệ; cấu hình pipeline và môi trường ML sẵn sàng. |
| Hậu điều kiện | Kết quả đánh giá được lưu; mô hình mới chỉ được đánh dấu sẵn sàng khi hoàn thành và qua các bước kiểm tra cần thiết. |
| Luồng chính | 1. Người vận hành mở trang pipeline ML. 2. Chọn cấu hình và yêu cầu chạy. 3. Hệ thống kiểm tra dữ liệu, nhãn và cấu hình. 4. Chuẩn bị dữ liệu và đặc trưng. 5. Chia dữ liệu theo cấu hình đánh giá. 6. Huấn luyện mô hình. 7. Đánh giá trên tập kiểm tra. 8. Tính các chỉ số được hỗ trợ. 9. Lưu mô hình, phiên bản và báo cáo. 10. Trả kết quả cho người vận hành. |
| Luồng thay thế / ngoại lệ | Thiếu dữ liệu hoặc nhãn: dừng và báo nguyên nhân. Huấn luyện thất bại: không đánh dấu mô hình mới sẵn sàng. Chỉ số không đạt yêu cầu: hiển thị kết quả để người vận hành quyết định, không tự động khẳng định mô hình tốt. |
| Đầu vào | Dữ liệu đã gán nhãn, cấu hình pipeline, tham số huấn luyện/đánh giá. |
| Đầu ra | Mô hình (nếu thành công), phiên bản, chỉ số đánh giá, thông tin dữ liệu và trạng thái pipeline. |

### UC15 – Xem trạng thái mô hình

| Thuộc tính | Nội dung |
|---|---|
| Tác nhân chính | Giảng viên / Người vận hành |
| Mục tiêu | Kiểm tra mô hình hiện hành có sẵn sàng sử dụng hay không và xem thông tin cấu hình cơ bản. |
| Kích hoạt | Người dùng mở trang trạng thái mô hình hoặc yêu cầu truy vấn trạng thái. |
| Tiền điều kiện | Hệ thống có thể truy cập thông tin cấu hình và trạng thái mô hình. |
| Hậu điều kiện | Thông tin trạng thái mô hình được hiển thị. |
| Luồng chính | 1. Người dùng mở trang trạng thái. 2. Hệ thống kiểm tra model artifact và metadata. 3. Xác định trạng thái nạp/sẵn sàng. 4. Lấy phiên bản và ngưỡng hiện hành nếu có. 5. Hiển thị thông tin cho người dùng. |
| Luồng thay thế / ngoại lệ | Không tìm thấy model artifact: hiển thị chưa có mô hình. Không đọc được metadata: hiển thị trạng thái lỗi/không đầy đủ. Mô hình chưa nạp: hiển thị chưa sẵn sàng. |
| Đầu vào | Yêu cầu xem trạng thái; mã/loại mô hình nếu hệ thống có nhiều mô hình. |
| Đầu ra | Trạng thái sẵn sàng, phiên bản, thời điểm cập nhật và ngưỡng/cấu hình được công bố. |

## 4. Quy tắc nghiệp vụ chung

1. Bài nộp phải được liên kết với mã bài tập để đảm bảo việc nhóm và so sánh đúng phạm vi.
2. Chỉ thực hiện phân loại khi dữ liệu đặc trưng và mô hình hợp lệ, sẵn sàng.
3. Kết quả chưa xác định hoặc nằm trong vùng không chắc chắn không được tự động chuyển thành nhãn AI hay Con người.
4. Tương đồng cao không đồng nghĩa chắc chắn có sao chép; xác suất AI cao không đồng nghĩa chắc chắn mã do AI tạo.
5. Giảng viên là người xem xét cuối cùng dựa trên mã nguồn, yêu cầu bài tập và ngữ cảnh.
6. Các luồng chi tiết có thể thay đổi theo phiên bản triển khai; nội dung cần được đối chiếu với API/UI thực tế trước khi đưa vào bản nghiệm thu cuối cùng.

## 5. Ghi chú đưa vào Word

Có thể sao chép từng bảng vào Word. Nếu bảng vượt lề trang, chọn bảng → **Layout (Bố trí) → AutoFit (Tự động điều chỉnh) → AutoFit to Window (Điều chỉnh theo cửa sổ)**. Nên đặt tiêu đề mỗi UC bằng Heading 3 để tạo mục lục tự động.
