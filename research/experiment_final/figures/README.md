# Bộ hình thực nghiệm

Các hình được sinh từ dữ liệu và model của lần thực nghiệm có `modelVersion=20261128185037`, `datasetHash=03311bad39b3896d3ca444be93908119a9cc7a10551f152302e0da12315b36ad`.

## Ba hình chính dùng trong bài báo

1. `workflow_experiment.svg` — **Hình 1: Quy trình thực nghiệm**. Sơ đồ thể hiện dữ liệu đầu vào, tiền xử lý, chia tập theo `assignmentId`, huấn luyện Random Forest kết hợp và đánh giá.
2. `confusion_matrix.svg` — **Hình 2: Ma trận nhầm lẫn ba trạng thái**. Bao phủ đủ 34 mẫu và giữ riêng 6 dự đoán trung gian.
3. `feature_importance.svg` — **Hình 3: Độ quan trọng đặc trưng**. Được tính bằng permutation importance ba lần hoán vị trên mỗi đặc trưng, sử dụng đúng model đã lưu và tập Test. Trong hình, 34 là số mẫu kiểm tra, còn mô hình đánh giá 54 đặc trưng. Tên "PPA" trong hình là tên ứng dụng được kiểm thử ở cả frontend và backend, không phải tên mô hình.
`roc_curve.svg` vẫn được giữ làm biểu đồ bổ sung hoặc có thể dùng thay Hình 2 nếu bài báo muốn nhấn mạnh AUC-ROC. Nếu thay, cần sửa lại số thứ tự và câu dẫn chiếu trong bản thảo.

## Tệp đầu ra

- `workflow_experiment.svg`: sơ đồ quy trình thực nghiệm.
- `confusion_matrix.svg`: ma trận nhầm lẫn 2 x 3.
- `feature_importance.svg`: biểu đồ hai đặc trưng có điểm permutation importance dương; 48 đặc trưng có điểm 0 và 4 đặc trưng có điểm âm.
- `feature_importance_all.csv`: điểm importance đầy đủ của 54 đặc trưng, xếp giảm dần.
- `roc_curve.svg`: đường cong ROC tính từ xác suất `pAI` của toàn bộ 34 mẫu.
- `roc_curve_points.csv`: tọa độ FPR/TPR và ngưỡng xác suất để kiểm tra hoặc vẽ lại ROC.
- `chart_metrics.txt`: số lượng mẫu, ma trận và AUC đã đối chiếu.
- `paper_ready_results.md`: đoạn kết quả, chú thích Hình 1–3, bảng số liệu và giới hạn phương pháp để đưa vào bài báo.

## Số liệu ma trận nhầm lẫn

| Nhãn thực tế | Dự đoán Human | Dự đoán AI | Trung gian | Tổng |
|---|---:|---:|---:|---:|
| Human | 16 | 0 | 1 | 17 |
| AI | 1 | 11 | 5 | 17 |

Khoảng trung gian là xác suất AI từ 0,40 đến dưới 0,50. Ma trận ba trạng thái thể hiện đầy đủ 34 mẫu.

## Độ quan trọng đặc trưng

Điểm được tính theo cùng cách triển khai trong `RunMlPipelineUseCase`: hoán vị một cột đặc trưng, đo mức giảm Accuracy và lấy trung bình qua ba lần lặp. Mô hình lấy trung bình xác suất của RF 300 cây và RF 150 cây. Nhãn `ai` được gán khi `pAI >= 0.50`; nhãn trung gian được quy về 0 khi tính Accuracy trong phép đo importance.

Kết quả: `modernCppFeatureCount = 0.313725490196`, `ioStatementCount = 0.166666666667`; trong 54 đặc trưng có 48 điểm 0 và 4 điểm âm. Điểm âm nghĩa là Accuracy tăng sau khi hoán vị đặc trưng. Điểm cơ sở của phép đo là Accuracy 0,8235 trên 34 mẫu. Đây là phép diễn giải chạy trên Test sau đánh giá, không dùng để chọn lại đặc trưng. Cần nêu rõ giới hạn này trong bài báo.

## Sinh lại các hình

Mở PowerShell tại thư mục gốc `ppa` và chạy theo thứ tự:

```powershell
.\research\experiment_final\generate_feature_importance.ps1
node .\research\experiment_final\draw_evaluation_charts.mjs
```

Lệnh thứ nhất đọc model đã lưu `ml/model_bundle.weka`, metadata và `presentation/Data/test.json`; kiểm tra model version/dataset hash trước khi tính importance. Lệnh này chỉ tạo CSV kết quả, không retrain, không ghi đè model và không cập nhật database. Lệnh thứ hai đối chiếu ma trận và AUC với CSV nguồn, sau đó sinh SVG.

## Giới hạn diễn giải

Tập Train có 205 mẫu thuộc hai assignment và Test có 34 mẫu thuộc hai assignment khác. Các assignment trong từng tập đều thuần một lớp. GroupCV không tạo được fold hợp lệ với hai nhóm Train nên pipeline fallback sang Stratified CV ở mức mẫu. Vì vậy, không nên xem AUC hoặc permutation importance hiện tại là bằng chứng chắc chắn về khả năng tổng quát hóa sang các bài tập mới. Kết quả chỉ nên được trình bày là đánh giá sơ bộ.
