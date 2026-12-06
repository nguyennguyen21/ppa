# Giai đoạn 3 – thử nghiệm model riêng (research only)

## Nguyên tắc

- `ResearchFeatureVectorBuilder` tạo vector **99 chiều** = 78 feature gốc + 15 AST + 6 deep signal.
- **Không** ghi vào `MlFeatureVectorBuilder.FEATURE_NAMES` (vẫn 78), **không** ghi đè `ml/model_bundle.weka`, **không** đụng database.
- Model thử nghiệm do `WekaClassificationService` tạo trong bộ nhớ; chỉ dùng để so sánh.

## Chạy

```powershell
.\gradlew.bat :application:test --tests '*ResearchModelTrialTest'
```

Báo cáo: `application/build/reports/research_model/trial_summary.csv`.

## Giới hạn quan trọng

Smoke test dùng mã mẫu tự dựng và **AST = 0** (không có mã nguồn trong `train.json`/`test.json`, cũng không dùng parser DB trong test). Vì vậy:

- Kết quả accuracy/recall/FPR trong báo cáo **chỉ chứng minh pipeline chạy được**.
- **Không** được dùng để kết luận 15 feature AST có cải thiện mô hình hay không.

## Để đánh giá thật

1. Lấy mã nguồn theo `codeId` từ DB (chỉ đọc).
2. Parse AST bằng `AstParserService`, gọi `MlFeatureVectorBuilder.extractAstFeatures(root, valid)`.
3. Truyền `double[] ast15` vào `ResearchFeatureVectorBuilder.build(m, fe, ast15, code)`.
4. Huấn luyện model research và baseline trên **cùng** tập train/test có nhãn, so sánh Recall AI, FPR, F1 và tỷ lệ vùng trung gian.
5. Chỉ tích hợp vào sản phẩm khi có bằng chứng cải thiện mà không tăng False Positive.
