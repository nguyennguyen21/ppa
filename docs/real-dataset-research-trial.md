# Đánh giá thật trên dataset 239 mẫu (research only)

`RealDatasetResearchTrialTest` nằm ở module `infrastructure` (nơi có parser C/C++ và driver MySQL).

## Phạm vi

- **Chỉ đọc** DB (`code_snippets`) để lấy mã nguồn theo `codeId`; không INSERT/UPDATE/DELETE, không đổi schema.
- Không ghi đè `ml/model_bundle.weka`; hai model được train trong bộ nhớ.
- Dataset: `presentation/Data/train.json` (205) + `test.json` (34); danh sách 54 feature lấy từ `ml/model_metadata.json`.
- Nếu MySQL không chạy, test bị skip (assumption), không fail.

## So sánh

| Model | Feature | Train | Test |
|---|---|---:|---:|
| Baseline | 54 (đang dùng) | 205 | 34 |
| Research | 99 (78 + 15 AST + 6 deep) | 205 | 34 |

AST chỉ lấy từ cây parse **hợp lệ**; trong lần chạy hiện tại có 21/205 mẫu có AST (phần còn lại là 0).

## Chạy

```powershell
.\gradlew.bat :infrastructure:test --tests '*RealDatasetResearchTrialTest'
```

Báo cáo: `infrastructure/build/reports/real_dataset_trial/comparison.csv`.

## Cách đọc kết quả

- Baseline Recall AI cao nhưng FPR cũng cao → mô hình nghiêng về predict AI.
- Research giảm FPR và tạo vùng trung gian, nhưng Recall AI giảm mạnh trong lần chạy này.
- **Không** kết luận AST làm xấu mô hình: AST khả dụng chỉ 21/205, nên phần lớn 15 chiều bằng 0. Cần parse lại/toàn bộ dữ liệu hoặc dùng dataset có mã nguồn đầy đủ trước khi đánh giá.

Đây là thử nghiệm nghiên cứu; chưa đủ bằng chứng để tích hợp vào sản phẩm.
