# Giai đoạn 4/5 – tổng quát hóa và quét ngưỡng

`GeneralizationThresholdProbeTest` là phần bổ sung, **không train lại model**, không đổi 78 feature, không đụng DB.

## Bộ ca (20)

| Nhóm | Số ca | Nội dung | Nhãn |
|---|---:|---|---|
| `AI_DSA` | 8 | Bài DSA khác: sort, binary search, factorial, fibonacci/DP, matrix, gcd, primes, reverse string | AI |
| `AI_EDITED` | 6 | AI bị người sửa tên/thụt lề/comment | AI |
| `HUMAN` | 6 | Người viết: scanf/printf, comment tiếng Việt, template, STL, tìm kiếm | Human |

## Quét ngưỡng

Gọi `setThresholds(t, 0.40, t)` trên cùng một model (không ghi file model), với `t = 0.40, 0.45, 0.50, 0.55, 0.60`. Với mỗi ngưỡng ghi lại AI Recall, Human FPR, F1 của lớp AI, tỷ lệ vùng trung gian và accuracy nghiêm ngặt.

## Chạy

```powershell
.\gradlew.bat :application:test --tests '*GeneralizationThresholdProbeTest'
```

Báo cáo: `application/build/reports/generalization/cases.csv` và `threshold_sweep.csv`.

## Cách đọc

- Nếu FPR không giảm khi tăng ngưỡng → **ngưỡng không phải là nút thắt**; cần cải thiện dữ liệu/đặc trưng, không chỉ chỉnh `0.5`.
- `uncertainRate` tăng nhanh khi ngưỡng tiến về 0.6 → nhiều ca rơi vào vùng chưa chắc chắn, coverage giảm.
- Đây là mã mẫu tự dựng: dùng để thấy xu hướng, không kết luận chung về dataset 239 mẫu.

Khuyến nghị từ tài liệu gốc vẫn áp dụng: hiệu chỉnh ngưỡng phải dùng tập validation độc lập và ưu tiên kiểm soát False Positive trước khi tăng Recall.
