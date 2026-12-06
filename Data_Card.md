# Data Card - PPA AI Code Detection

## 1. Tổng quan

| Thông tin | Kết quả |
|---|---|
| Bài toán | Phân loại mã nguồn C/C++ theo nhãn AI/Human |
| Ngôn ngữ | C/C++ |
| Tổng số mẫu sau tiền xử lý | 239 |
| Mẫu mang nhãn AI | 102 (42,68%) |
| Mẫu mang nhãn Human | 137 (57,32%) |
| Số nhóm bài tập | 4 |
| Số mẫu trùng đã loại bỏ | 427 |
| Số đặc trưng trích xuất ban đầu | 78 |
| Số đặc trưng kích thước bị loại | 20 |
| Số đặc trưng có phương sai bằng 0 bị loại | 4 |
| Số đặc trưng còn lại đưa vào mô hình | 54 |
| Tập huấn luyện | 205 mẫu (85 AI, 120 Human) |
| Tập kiểm thử | 34 mẫu (17 AI, 17 Human) |
| Tỷ lệ kiểm thử thực tế | 14,23% (34/239) |
| Phương pháp chia dữ liệu | Theo `assignmentId`, giữ nguyên nhóm bài tập giữa các tập |
| Thuật toán | Random Forest (Weka) |
| Cấu hình dự đoán cuối | Trung bình xác suất của Random Forest 300 cây (seed 42) và 150 cây (seed 7) |
| Mô hình baseline | Random Forest 100 cây (seed 42), không tham gia dự đoán cuối |
| Ngưỡng phân loại AI | 0,50 |
| Khoảng dự đoán chưa chắc chắn | [0,40; 0,50) |
| Phiên bản mô hình | `20261128185037` |
| Hash bộ dữ liệu | `03311bad39b3896d3ca444be93908119a9cc7a10551f152302e0da12315b36ad` |

Nguồn xác minh: `presentation/Data/dataset_meta.json`, `research/experiment_final/04_model_configuration.json` và `research/experiment_final/00_AUDIT_SUMMARY.txt` (bản chạy ngày 28/11/2026).

## 2. Nguồn dữ liệu và nhãn

- Nhãn được sử dụng trong tập dữ liệu: `ai` (1) và `human` (0); nhãn `unknown` không được đưa vào huấn luyện.
- Các bản ghi xuất dữ liệu hiện có các trường `codeId`, `language`, `assignmentId`, `actorId`, `actorType`, `label`, vector đặc trưng, `rawContentHash` và `contentHash`.
- Dữ liệu được khử trùng lặp theo nội dung mã nguồn đã chuẩn hóa và nhãn; snapshot hiện tại ghi nhận 427 mẫu trùng đã loại bỏ.
- Dữ liệu được chia theo `assignmentId`; không có giao nhau về `assignmentId`, `codeId`, `rawContentHash` hoặc `contentHash` giữa Train và Test.
- Nhãn AI/Human có trong dữ liệu, nhưng nguồn gốc của từng mẫu chưa được xác minh độc lập. Vì vậy, trong mô tả phương pháp nên dùng cách gọi “mẫu mang nhãn AI” và “mẫu mang nhãn Human” khi chưa có chứng từ nguồn gốc đầy đủ.
- Metadata hiện chưa lưu nhà cung cấp, tên/phiên bản mô hình sinh mã, prompt cụ thể theo từng mẫu, thời điểm sinh hoặc nguồn tệp gốc có thể kiểm chứng.

## 3. Prompt và quy tắc tạo mã

Nghiên cứu hiện có một prompt mẫu do người dùng cung cấp để sinh tệp `.cpp` hoàn chỉnh từ đề bài C/C++. Prompt nhận các tham số:

- `STYLE`: `human` hoặc `ai`.
- `EXAM`: tên đề thi, ví dụ `De giua ki 2` hoặc `De cuoi ki 1`.
- `STUDENT_NAME`, `MSSV`, `CLASS`: thông tin sinh viên/lớp được điền vào phần đầu tệp.
- `PROBLEM`: nội dung đề bài, có thể gồm nhiều câu.

Các quy tắc chung gồm: tạo một tệp C++17 hoàn chỉnh; chỉ include thư viện cần thiết; sử dụng `using namespace std;`; dùng `NULL` thay cho `nullptr`; tổ chức mỗi câu hỏi thành một hàm riêng có chú thích; `main()` gọi các hàm, in kết quả và kết thúc bằng thông báo `Done`.

Hai phong cách được mô tả trong prompt:

| Phong cách | Quy tắc |
|---|---|
| AI | Thụt lề 4 dấu cách, định dạng nhất quán, tên biến mô tả, mã nguồn rõ ràng và xử lý trường hợp biên |
| Human | Mô phỏng cách trình bày không đồng nhất của sinh viên qua thụt lề, khoảng trắng, vị trí dấu ngoặc và tên biến ngắn/viết tắt; vẫn phải biên dịch và chạy đúng |

**Giới hạn provenance:** prompt trên xác nhận nội dung của một prompt mẫu, không xác nhận rằng mọi mẫu AI trong 239 mẫu đều được sinh bằng đúng prompt này. Chưa có log tham số đầu vào cho từng mẫu, tên/phiên bản mô hình hoặc nhà cung cấp thực tế. Không suy diễn nhà cung cấp hay phiên bản mô hình từ phong cách mã nguồn.

## 4. Tiền xử lý và đặc trưng

- Vector ban đầu gồm 78 đặc trưng: 34 đặc trưng cơ sở, 29 đặc trưng dẫn xuất và 15 đặc trưng từ vựng/văn phong.
- Loại 20 đặc trưng đại diện kích thước/quy mô mã nguồn (size proxies) để hạn chế mô hình dựa vào độ dài hoặc số lượng cấu trúc thay vì văn phong.
- Loại 4 đặc trưng có phương sai bằng 0 trên tập huấn luyện: `interpolatedStringCount`, `noBlankLines`, `inlineCommentRatio`, `docCommentRatio`.
- Còn lại 54 đặc trưng được đưa vào mô hình.
- **Không mô tả 54 đặc trưng là tập đặc trưng tối ưu được chọn bằng Permutation Importance.** Bước Feature Selection/hiệu chỉnh cần tập Fit/Validation tách theo nhóm; Train chỉ có hai nhóm bài tập nên Validation có 0 mẫu và pipeline giữ lại toàn bộ 54 đặc trưng ứng viên.
- Danh sách 78 đặc trưng ban đầu được mô tả tại `Feature_Metadata.md`.

## 5. Phân chia dữ liệu theo nhóm bài tập

| assignmentId | Tập | Tổng mẫu | AI | Human |
|---|---|---:|---:|---:|
| `ASSIGNMENT_1795856785848` | Train | 85 | 85 | 0 |
| `ASSIGNMENT_1795857382337` | Test | 17 | 0 | 17 |
| `ASSIGNMENT_1795858083027` | Train | 120 | 0 | 120 |
| `ASSIGNMENT_1795858565384` | Test | 17 | 17 | 0 |
| **Tổng** | | **239** | **102** | **137** |

Tỷ lệ Test được yêu cầu là 20%, nhưng tỷ lệ thực tế là 34/239 = 14,23% do giữ nguyên toàn bộ nhóm `assignmentId`. Mỗi nhóm hiện chỉ chứa một loại nhãn (AI hoặc Human). Đây là nguy cơ nhiễu do đặc điểm đề bài/nhóm bài tập (assignment confounding), dù không có giao nhau trực tiếp giữa các nhóm Train và Test. Kết quả vì vậy chưa đủ để khẳng định khả năng tổng quát hóa sang đề bài mới.

## 6. Cấu hình và đánh giá mô hình

- Mô hình cuối lấy trung bình xác suất dự đoán từ hai Random Forest: 300 cây, seed 42 và 150 cây, seed 7.
- Random Forest 100 cây, seed 42 là baseline, không tham gia dự đoán cuối.
- Ngưỡng AI là 0,50; khoảng [0,40; 0,50) được ghi nhận là chưa chắc chắn.
- Các siêu tham số Weka khác sử dụng mặc định; không tìm thấy cấu hình ghi đè `maxDepth` hoặc `numFeatures`.

Kết quả trên 34 mẫu Test:

| Chỉ số | Giá trị | Ghi chú |
|---|---:|---|
| Precision (AI) | 1,0000 | 11/11 dự đoán AI là đúng |
| Recall (AI) | 0,6471 | 11/17; 5 mẫu AI thuộc vùng chưa chắc chắn được tính là chưa phát hiện |
| F1 (AI) | 0,7857 | Tính trên toàn bộ 17 mẫu AI |
| FPR | 0,0000 | Không có mẫu Human bị phân loại nhầm thành AI |
| ROC-AUC | 0,9862 | Tính trên xác suất AI của 34 mẫu |
| Accuracy nghiêm ngặt | 0,7941 | Kết quả chưa chắc chắn được tính là không đúng |
| Coverage | 0,8235 | 28/34 mẫu nhận nhãn AI hoặc Human |

Ma trận kết quả có ba trạng thái:

| Nhãn thực tế | Dự đoán AI | Dự đoán Human | Chưa chắc chắn |
|---|---:|---:|---:|
| AI (17) | 11 | 1 | 5 |
| Human (17) | 0 | 16 | 1 |

GroupCV không tạo được fold hợp lệ vì hai nhóm Train đều chỉ chứa một loại nhãn. Pipeline chuyển sang stratified 5-fold CV ở cấp mẫu, sử dụng một Random Forest 100 cây; các giá trị CV Accuracy/F1/AUC = 0,9268/0,9268/0,9890 **không phải GroupCV** và không được dùng làm bằng chứng tổng quát hóa sang nhóm bài tập chưa thấy. Ngoài ra, permutation importance hiện được tính trên Test sau huấn luyện; chỉ nên xem là phân tích thăm dò, không dùng để chọn đặc trưng hoặc điều chỉnh mô hình.

Hai lần refit độc lập cho xác suất dự đoán giống nhau trên cả 34 mẫu Test (sai khác lớn nhất bằng 0), theo kiểm tra tái lập trong `research/experiment_final/09_reproducibility_check.csv`.

## 7. Thông tin còn thiếu và giới hạn

| Nội dung | Tình trạng |
|---|---|
| Nhà cung cấp mô hình sinh mã AI | Chưa xác minh |
| Tên và phiên bản mô hình sinh mã | Chưa xác minh |
| Prompt và tham số thực tế của từng mẫu AI | Chưa có log theo từng mẫu; hiện chỉ có prompt mẫu |
| Nguồn gốc độc lập của từng mẫu Human | Chưa xác minh đầy đủ |
| Phân bố Bloom của 239 mẫu | Chưa có nhãn Bloom gắn với từng mẫu |
| Group-aware validation/CV | Chưa thực hiện thành công do thiếu nhóm bài tập có đủ hai nhãn |
| Khả năng tổng quát hóa sang đề bài mới | Chưa đủ bằng chứng để kết luận |

Để hoàn thiện provenance, cần bổ sung cho từng mẫu các trường như `sourceType`, `provider`, `modelName`, `modelVersion`, `promptId` hoặc bản prompt, `generatedAt`/`collectedAt`, `sourceFile`, `verificationMethod`, `verifiedBy` và `verificationStatus`. Cần bổ sung nhãn Bloom ở cấp đề bài/mẫu nếu muốn báo cáo phân bố Bloom.

## 8. Tệp bằng chứng chính

- `presentation/Data/dataset_meta.json`: số lượng mẫu, tỷ lệ chia, hash dữ liệu và danh sách nhóm Train/Test.
- `research/experiment_final/01_dataset_statistics_by_assignment.csv`: phân bố theo nhóm bài tập.
- `research/experiment_final/04_model_configuration.json`: phiên bản và cấu hình mô hình.
- `research/experiment_final/00_AUDIT_SUMMARY.txt`: tóm tắt kiểm toán và chỉ số.
- `research/experiment_final/06_confusion_matrix_3_outcomes.csv`: ma trận dự đoán ba trạng thái.
- `research/experiment_final/07_evaluation_metrics_all_34.csv`: chỉ số đánh giá trên Test.
- `research/experiment_final/08_cross_validation_audit.md`: giới hạn GroupCV và cách fallback.
- `research/experiment_final/09_reproducibility_check.csv`: kiểm tra tái lập.
- `research/experiment_final/11_dataset_provenance_limitations.md`: giới hạn truy xuất nguồn gốc.

**Lưu ý phiên bản:** Data Card này mô tả snapshot 239 mẫu và mô hình `20261128185037`; không sử dụng số liệu của snapshot cũ 176 mẫu hoặc mô hình `20261115193948`.
