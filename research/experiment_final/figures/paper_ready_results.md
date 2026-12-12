# Kết quả thực nghiệm và chú thích hình

## Đoạn mô tả có thể đưa vào bài báo

Quy trình thực nghiệm gồm các bước thu thập và tiền xử lý mã nguồn C/C++, trích xuất đặc trưng, chia tập theo `assignmentId`, huấn luyện mô hình và đánh giá trên tập kiểm tra, như minh họa ở **Hình 1**. Tập dữ liệu sau xử lý gồm 239 mẫu có nhãn, trong đó 205 mẫu được dùng để huấn luyện và 34 mẫu được giữ lại để kiểm tra. Mô hình dự đoán cuối cùng lấy trung bình xác suất AI của hai bộ phân loại Random Forest gồm 300 và 150 cây.

Trên tập kiểm tra gồm 34 mẫu (17 Human và 17 AI), mô hình đạt AUC-ROC = 0,9862. Với ngưỡng AI là 0,50, hệ thống nhận diện đúng 11/17 mẫu AI, không gán nhầm mẫu Human thành AI và đưa 6/34 mẫu vào vùng chưa chắc chắn. Tính trên toàn bộ tập kiểm tra, Precision của lớp AI đạt 1,0000, Recall đạt 0,6471, F1-score đạt 0,7857, Accuracy nghiêm ngặt đạt 0,7941 và độ bao phủ dự đoán đạt 0,8235. Ma trận nhầm lẫn ba trạng thái được trình bày ở **Hình 2**.

Để khảo sát mức đóng góp của từng đặc trưng, nghiên cứu sử dụng permutation importance với ba lần hoán vị trên mỗi đặc trưng. Kết quả ở **Hình 3** cho thấy `modernCppFeatureCount` có mức giảm Accuracy trung bình 0,3137 và `ioStatementCount` có mức giảm 0,1667. Trong 54 đặc trưng được đánh giá, 48 đặc trưng có điểm bằng 0 và 4 đặc trưng có điểm âm. Điểm âm cho biết Accuracy tăng sau khi hoán vị đặc trưng trong phép đo này. Đây là kết quả diễn giải trên tập kiểm tra, không được sử dụng để lựa chọn lại đặc trưng hoặc huấn luyện mô hình.

## Chú thích hình

**Hình 1.** Quy trình thực nghiệm nhận diện mã nguồn do AI sinh ra. Dữ liệu được chia theo `assignmentId`; mô hình cuối cùng kết hợp xác suất từ hai bộ phân loại Random Forest gồm 300 và 150 cây.

**Hình 2.** Ma trận nhầm lẫn ba trạng thái của mô hình Random Forest trên tập kiểm tra gồm 34 mẫu. Trạng thái trung gian biểu thị xác suất AI từ 0,40 đến dưới 0,50.

**Hình 3.** Độ quan trọng đặc trưng theo phương pháp permutation importance trên tập kiểm tra. Giá trị thể hiện mức giảm Accuracy khi hoán vị giá trị của đặc trưng; điểm càng lớn cho thấy mô hình càng nhạy với đặc trưng đó trong phép đo này.

Ghi chú về con số trong Hình 3: mô hình đang đánh giá **54 đặc trưng** được lưu trong metadata (`featureCount = 54`), không phải 34. Con số 34 trong hình là số mẫu kiểm tra (`34 mẫu`), không phải số đặc trưng hay số chỉ số mô hình. Nếu giao diện hoặc ảnh chụp màn hình có ghi "ước lượng thống kê từ 34 chỉ số", cần hiểu 34 là số mẫu kiểm tra/số chỉ số cơ sở được hiển thị, không phải số đặc trưng dùng để huấn luyện. Trong bài, chỉ nên nói mô hình dùng 54 đặc trưng để tránh hiểu nhầm.

Ghi chú về tên "PPA": PPA là tên viết tắt của ứng dụng/hệ thống được kiểm thử trong cả giao diện frontend và backend (PPA – Hệ thống phân tích mã nguồn C/C++). Tên này xuất hiện trong hình như tên ứng dụng được đánh giá, không phải tên mô hình học máy hay tên thuật toán.
## Bảng số liệu đánh giá

| Chỉ số | Giá trị |
|---|---:|
| Số mẫu kiểm tra | 34 |
| Precision (AI) | 1,0000 |
| Recall (AI) | 0,6471 |
| F1-score (AI) | 0,7857 |
| FPR | 0,0000 |
| Accuracy nghiêm ngặt | 0,7941 |
| Coverage | 0,8235 |
| AUC-ROC | 0,9862 |

## Giải thích và giới hạn cần nêu

Ma trận ở Hình 2 có hàng là nhãn thực tế (Human, AI), cột là trạng thái dự đoán (Human, AI, trung gian). Sáu mẫu trung gian được giữ thành một trạng thái riêng. Khi tính Accuracy nghiêm ngặt, các mẫu này được tính là dự đoán chưa đúng. ROC sử dụng xác suất `pAI` liên tục của cả 34 mẫu và thay đổi ngưỡng phân loại; biểu đồ ROC đã được xuất riêng trong `roc_curve.svg` nếu bài báo muốn dùng ROC thay cho ma trận ở Hình 2.

Điểm permutation importance ở Hình 3 được tính theo đúng cách triển khai trong hệ thống: nhãn dự đoán AI được gán khi `pAI` đạt ngưỡng 0,50; nhãn trung gian được quy về 0 khi tính Accuracy phục vụ phép đo. Accuracy cơ sở của phép đo này là 0,8235. Trong 54 đặc trưng, có 2 điểm dương, 48 điểm bằng 0 và 4 điểm âm. Vì điểm được tính sau huấn luyện trên chính tập Test gồm 34 mẫu, kết quả chỉ nên dùng để diễn giải thăm dò, không dùng để khẳng định quan hệ nhân quả hay lựa chọn đặc trưng.

Tập Train có 205 mẫu thuộc hai assignment và tập Test có 34 mẫu thuộc hai assignment khác. Các assignment trong mỗi tập đều thuần một lớp: Train gồm một assignment AI và một assignment Human; Test cũng gồm một assignment AI và một assignment Human. Vì vậy, dù không có trùng `assignmentId` giữa Train và Test, kết quả vẫn có nguy cơ bị ảnh hưởng bởi đặc điểm riêng của từng đề bài. GroupCV không tạo được fold hợp lệ do chỉ có hai assignment trong Train; quy trình chuyển sang Stratified CV thông thường ở mức mẫu. Cấu hình hiện tại chỉ huấn luyện các biến thể Random Forest (100, 300 và 150 cây); kết quả này chưa phải phép so sánh Random Forest với KNN, Decision Tree hoặc SVM. Cần xem các chỉ số là kết quả sơ bộ của tập kiểm tra hiện tại, chưa đủ để khẳng định khả năng tổng quát hóa sang nhiều đề bài mới.

## Nguồn và khả năng tái tạo

- Dữ liệu dự đoán: `../05_test_predictions_34.csv`.
- Ma trận tham chiếu: `../06_confusion_matrix_3_outcomes.csv`.
- Chỉ số đánh giá: `../07_evaluation_metrics_all_34.csv`.
- Độ quan trọng đầy đủ 54 đặc trưng: `feature_importance_all.csv`.
- Model dùng để tính importance: `ml/model_bundle.weka`, phiên bản `20261128185037`; dataset hash được kiểm tra khớp với `presentation/Data/dataset_meta.json`.

Từ thư mục gốc `ppa`, chạy `.\research\experiment_final\generate_feature_importance.ps1` để tính lại permutation importance từ model đã lưu và tập `presentation/Data/test.json`. Sau đó chạy `node .\research\experiment_final\draw_evaluation_charts.mjs` để sinh lại bốn hình SVG và các tệp tọa độ/số liệu. Quy trình này không gọi API retrain, không ghi đè model và không cập nhật cơ sở dữ liệu.
