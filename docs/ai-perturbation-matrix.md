# Ma trận kiểm thử biến đổi 30 ca (Giai đoạn 1)

File `AiPerturbationMatrixTest.java` dựng 30 ca từ mã mẫu C/C++, **giữ nguyên** mô hình 54 đặc trưng và ngưỡng 0,5. Không đụng database, không đổi model.

## Nhóm ca

| Nhóm | Số ca | Nội dung | Nhãn kỳ vọng |
|---|---:|---|---|
| A | 5 | AI nguyên bản: có comment, không comment, ngắn gọn, nhiều hàm, dùng STL | AI |
| B | 10 | AI bị biến đổi: xóa comment, đổi tên, định dạng, for→while, đệ quy, điều kiện, tách/gộp hàm, khai báo, tên a/b/i/j, phong cách không đồng nhất | AI |
| C | 5 | AI + người chỉnh sửa một phần | AI (nguồn gốc) |
| D | 5 | Người viết dễ bị nhận nhầm | Human |
| E | 5 | Tổng quát hóa: model khác, bài DSA khác, lỗi cú pháp, thiếu chức năng | AI |

Tổng 30 ca (bảng checkbox gốc liệt kê 28; 2 ca cuối được bổ sung từ bảng rủi ro: tên biến ngắn và phong cách không đồng nhất).

## Cách chạy

```powershell
.\gradlew.bat :application:test --tests '*AiPerturbationMatrixTest'
```

Kết quả ghi tại:
- `application/build/reports/ai_perturbation/matrix_results.csv`
- `application/build/reports/ai_perturbation/summary.txt`

Mỗi dòng CSV ghi: `id, group, expected, note, pAI, result, correct, maxDeepSignal`.

## Chỉ số

- `aiRecall`: tỷ lệ ca AI được dự đoán là AI.
- `humanFPR`: tỷ lệ ca Human bị dự đoán nhầm thành AI.
- `uncertainCount`: số ca rơi vào vùng [0,4; 0,5).
- `meanP` theo từng nhóm: xác suất AI trung bình — so sánh A/B/C/D/E để thấy nhóm biến đổi nào làm xác suất dịch chuyển.

## Lưu ý khi đọc kết quả

- Đây là **mã mẫu tự dựng**, không phải dữ liệu thực nghiệm của dataset 239 mẫu. Kết quả dùng để phát hiện thiên lệch, không để kết luận chung về hệ thống.
- Không yêu cầu 4 biến thể A→B→C→D phải có cùng P(AI); cần nhìn sự duy trì khả năng phân biệt.
- `commentSemanticConsistency` và các deep signal khác là proxy; không dùng làm bằng chứng độc lập.
- Nếu model chưa nạp được, test vẫn pass nhưng cột `pAI` để trống và `result = MODEL_UNAVAILABLE`.
