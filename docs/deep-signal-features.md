# 6 đặc trưng nghiên cứu bổ sung (Deep Signals)

Tài liệu này mô tả phần **bổ sung**, không thay thế 54 đặc trưng đang dùng của mô hình.

## Nguyên tắc

- `DeepSignalFeatureExtractor` là module **độc lập**, trích xuất on-the-fly từ chuỗi mã nguồn C/C++.
- **Không** nối vào `MlFeatureVectorBuilder.FEATURE_NAMES` (vẫn 78 chiều), **không** ghi database, **không** đổi entity/schema/model hiện tại.
- Đây là ứng viên cần đánh giá bằng ablation + huấn luyện thử nghiệm riêng, rồi mới so sánh với mô hình 54 đặc trưng.

## Danh sách

| # | Feature | Cách đo | Mục đích |
|---:|---|---|---|
| 1 | `commentCodeRedundancy` | Tỷ lệ token comment trùng với 3 dòng code ngay sau | Phát hiện comment chỉ diễn giải lại câu lệnh |
| 2 | `commentSemanticConsistency` | Jaccard token có nghĩa giữa comment và code kế tiếp | Proxy tương đồng comment/code (không phải ngữ nghĩa thật) |
| 3 | `edgeCaseHandlingScore` | Số dấu hiệu kiểm tra biên (`<= 0`, `.empty()`, `nullptr`, `if (!...)`) trên số block | Đo mức độ xử lý trường hợp biên |
| 4 | `redundantExpressionRatio` | Số mẫu dư thừa (`== true`, `?: true:false`, `+0`, `*1`) trên số câu lệnh | Đo biểu thức thừa |
| 5 | `functionResponsibilityScore` | Mỗi block đếm số loại công việc (loop/condition/IO/alloc/return/STL); ít loại hơn → điểm cao hơn | Đo mức độ tập trung trách nhiệm của hàm |
| 6 | `algorithmPatternConsistency` | Jaccard của 3-gram token-shape giữa các block | Đo tính lặp lại của pattern triển khai |

Tất cả giá trị nằm trong `[0,1]`; `null`/rỗng trả về 0.

## Giới hạn cần nhớ

- `commentSemanticConsistency` **chỉ là proxy từ vựng**, không phải phân tích ngữ nghĩa đáng tin cậy. Không dùng làm bằng chứng độc lập.
- Không có feature nào là "luật cố định của AI": comment đầy đủ, tên biến dài, dùng STL hay cấu trúc đẹp **không** đồng nghĩa với code AI.
- Cần đánh giá riêng Recall AI, FPR, F1, tỷ lệ vùng "trung gian" và kết quả theo từng nhóm biến đổi.

## Tối ưu đã áp dụng

- Mọi `Pattern` được biên dịch sẵn (`static final`).
- Giới hạn `MAX_CODE_CHARS = 100_000` và `MAX_BLOCKS = 80`; vòng lặp so cặp bị chặn ở 5.000 cặp.
- Một lượt quét để tách comment và block; không truy cập DB; không lưu trạng thái giữa các lần gọi.

## Cách dùng thử nghiệm

```java
DeepSignalFeatureExtractor.DeepSignals s =
        DeepSignalFeatureExtractor.extract(code);
Map<String, Double> researchFeatures = s.toMap();   // 6 feature
```

Chỉ nên đưa 6 giá trị này vào một **bản mô hình thử nghiệm** riêng, sau đó so sánh với mô hình 54 đặc trưng hiện tại trước khi quyết định tích hợp.
