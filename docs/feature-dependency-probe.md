# Probe phụ thuộc feature trên model hiện tại

`FeatureDependencyProbeTest` là phần bổ sung cho Giai đoạn 2. **Không training lại model**, không đổi 78 feature, không đụng database.

## Khác với `AblationStudyService`

| | AblationStudyService | FeatureDependencyProbeTest |
|---|---|---|
| Cách | Huấn luyện lại 4 model (Full / bỏ từng nhóm) | Giữ nguyên model, chỉ zero-out giá trị đầu vào |
| Câu hỏi | Nhóm feature có cần cho hiệu năng không? | Model đang **dựa vào** nhóm feature nào khi dự đoán? |
| Kết quả | F1 macro theo model | Độ dịch `deltaP = P(baseline) - P(ablated)` |

Hai cách bổ trợ cho nhau, không thay thế.

## Nhóm bị zero-out

| Nhóm | Feature |
|---|---|
| `comment` | `commentRatio`, `commentDensity`, `commentPerFunction`, `commentPerStatement`, `commentNamingSynergy`, `commentComplexityRatio`, `hasAnyComment`, `commentWordDensity` |
| `naming` | 13 feature đặt tên/độ dài/nhất quán (xem trong test) |
| `formatting` | `averageLineLength`, `blankLineRatio`, `whitespaceRatio`, `lineLengthStdDev`, `maxLineLength`, `indentationVariance` |

## Chạy

```powershell
.\gradlew.bat :application:test --tests '*FeatureDependencyProbeTest'
```

Báo cáo: `application/build/reports/feature_ablation/feature_dependency.csv` với các cột `sample, scenario, pAI, deltaP, result`.

## Cách đọc

- `deltaP > 0`: zero-out làm **giảm** P(AI) → model đang dùng nhóm đó để đẩy về phía AI.
- `deltaP < 0`: zero-out làm **tăng** P(AI) → nhóm đó đang kéo dự đoán về phía Human.
- So sánh `human_clean` để xem việc bỏ formatting có làm tăng false positive hay không.

Đây là mã mẫu tự dựng, dùng để phát hiện thiên lệch — không phải kết luận chung về dataset 239 mẫu.
