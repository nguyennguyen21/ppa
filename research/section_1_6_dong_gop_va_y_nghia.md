# 1.6. Đóng góp và ý nghĩa của đề tài

## 1.6.1. Ý nghĩa khoa học

Đề tài có ý nghĩa khoa học trong việc nghiên cứu và ứng dụng các phương pháp phân tích mã nguồn nhằm phát hiện sự tương đồng giữa các bài tập lập trình và nhận diện những đặc điểm thường gặp ở mã nguồn do trí tuệ nhân tạo tạo sinh. Trong bối cảnh các công cụ hỗ trợ lập trình ngày càng phát triển, mã nguồn có thể được chỉnh sửa về cách đặt tên biến, định dạng, cấu trúc câu lệnh hoặc cách tổ chức chương trình. Những thay đổi này đặt ra yêu cầu sử dụng các phương pháp phân tích phù hợp để đánh giá mức độ tương đồng giữa các bài làm.

Đối với bài toán phát hiện sự tương đồng mã nguồn, đề tài nghiên cứu và kết hợp các phương pháp phân tích nhằm nhận diện những đoạn mã có nội dung hoặc cấu trúc tương tự. Kết quả phân tích giúp chỉ ra các bài nộp và đoạn mã cần được đối chiếu thêm, qua đó cung cấp cơ sở tham khảo cho việc xem xét dấu hiệu trùng lặp trong bài tập lập trình.

Bên cạnh đó, đề tài nghiên cứu phương pháp phân tích đặc trưng văn phong mã nguồn (Code Stylometry) để phân biệt mã nguồn do con người viết và mã nguồn do AI tạo ra. Từ tập 78 đặc trưng ban đầu, quy trình thực nghiệm lựa chọn 54 đặc trưng để xây dựng mô hình. Các đặc trưng phản ánh cách đặt tên, cấu trúc mã nguồn, cách sử dụng từ khóa, độ dài và những thông số thống kê liên quan; chúng được biểu diễn dưới dạng dữ liệu số để phục vụ quá trình huấn luyện và dự đoán bằng thuật toán học máy.

Đóng góp chính của đề tài là xây dựng mô hình nhận diện dựa trên tập đặc trưng văn phong mã nguồn kết hợp với thuật toán Random Forest. Mô hình sử dụng hai bộ phân loại Random Forest với cấu hình khác nhau, sau đó lấy trung bình xác suất dự đoán để đưa ra kết quả. Hệ thống phân loại mã nguồn thành ba mức: Con người khi xác suất AI dưới 0,40; Trung gian khi xác suất từ 0,40 đến dưới 0,50; và AI khi xác suất từ 0,50 trở lên. Mức Trung gian được sử dụng để đánh dấu những trường hợp mô hình chưa đưa ra dự đoán đủ rõ ràng, thay vì ép tất cả kết quả vào một trong hai nhóm.

Trên tập kiểm thử gồm 34 mẫu, mô hình đạt độ chính xác tổng thể 79,41%, Precision của lớp AI đạt 100%, Recall đạt 64,71%, F1-score đạt 78,57% và AUC-ROC đạt 0,9862. Không có mẫu Human nào bị phân loại trực tiếp thành AI; đồng thời, mô hình đưa ra kết quả thuộc một trong hai lớp Con người hoặc AI cho 82,35% số mẫu, các trường hợp còn lại được xếp vào mức Trung gian. Những kết quả này cho thấy mô hình có khả năng hạn chế cảnh báo nhầm AI đối với mẫu Human trong tập kiểm thử, nhưng vẫn bỏ sót một phần mẫu AI. Do tập dữ liệu hiện chỉ gồm bốn nhóm bài tập và các nhóm được phân chia theo nhãn, kết quả chưa đủ để khẳng định khả năng tổng quát hóa sang những dạng bài tập khác. Vì vậy, cần tiếp tục đánh giá trên dữ liệu đa dạng hơn; kết quả dự đoán chỉ có giá trị tham khảo, không thể tự nó khẳng định nguồn gốc của mã nguồn.

Các đóng góp về mặt khoa học của đề tài gồm:

- Hệ thống hóa và nghiên cứu các phương pháp phân tích, so sánh mã nguồn phục vụ việc phát hiện sự tương đồng giữa các bài tập lập trình.
- Nghiên cứu khả năng khai thác đặc trưng văn phong mã nguồn để phân biệt mã do con người viết và mã do AI tạo ra.
- Xây dựng mô hình kết hợp hai bộ phân loại Random Forest và cơ chế phân loại ba mức Con người, Trung gian, AI; đánh giá mô hình trên tập kiểm thử 34 mẫu với F1-score lớp AI đạt 78,57% và AUC-ROC đạt 0,9862.
- Phân tích các trường hợp bị bỏ sót và các trường hợp có kết quả Trung gian; chỉ ra giới hạn của tập dữ liệu và nguy cơ mô hình chưa tổng quát tốt sang những dạng bài tập khác.

## 1.6.2. Ý nghĩa thực tiễn

Đề tài có ý nghĩa thực tiễn trong việc xây dựng hệ thống hỗ trợ giảng viên quản lý, kiểm tra và đánh giá bài tập lập trình của sinh viên. Thông qua chức năng phân tích sự tương đồng mã nguồn, hệ thống giúp giảng viên xác định những bài nộp có dấu hiệu trùng lặp, xem xét các đoạn mã tương đồng và có thêm cơ sở để đánh giá mức độ giống nhau giữa các bài làm.

Chức năng nhận diện mã nguồn do AI tạo ra cung cấp thêm thông tin tham khảo trong quá trình đánh giá bài tập lập trình. Hệ thống hiển thị xác suất dự đoán và mức phân loại tương ứng, giúp giảng viên nhận biết những bài làm có đặc điểm gần với nhóm mã nguồn AI trong dữ liệu huấn luyện, đồng thời nhận diện các trường hợp có kết quả chưa rõ ràng để xem xét thêm.

Việc tích hợp chức năng phân tích sự tương đồng và nhận diện mã nguồn do AI tạo ra trên cùng một hệ thống góp phần giảm bớt thao tác kiểm tra thủ công, hỗ trợ quản lý bài nộp và nâng cao hiệu quả đánh giá bài tập lập trình. Kết quả phân tích được sử dụng làm thông tin tham khảo để giảng viên đối chiếu với yêu cầu bài tập, quá trình thực hiện và những thông tin liên quan trước khi đưa ra nhận định cuối cùng.

Ngoài ra, hệ thống có thể tiếp tục được phát triển để tích hợp vào các nền tảng quản lý học tập, môi trường đào tạo trực tuyến hoặc hệ thống quản lý bài tập lập trình tại các cơ sở giáo dục. Qua đó, đề tài góp phần nâng cao ý thức trung thực trong học tập, khuyến khích sinh viên chủ động thực hiện bài tập và cung cấp thêm công cụ giúp giảng viên trong công tác kiểm tra, đánh giá kết quả học tập.
