# Thử tách "AI viết đoạn ngắn" khỏi "người viết đoạn ngắn"

Ngày: 2026-12-14. Mục tiêu: điểm mù đã ghi ở [`../course/README.md`](../course/README.md)
§5 — model cấp file bắt 98,6% file AI giáo trình nhưng chỉ **29,5%** mảnh hàm
Gemini (195 mẫu), vì mảnh 13 dòng giống code người viết.

Hai cách đã thử, đúng như hai hướng đề xuất:

1. **Feature cấp snippet** — cắt mọi thứ về đơn vị "hàm, không main, không include"
   rồi train lại ở cấp snippet (58 feature sẵn có).
2. **Dữ liệu human ngắn thật** — bổ sung 299 hàm cắt từ chương trình CodeNet
   ≤ 60 dòng (người thật, có kiểm chứng biên dịch ở CodeNet) làm negative.

Kết quả: **cả hai đều không cứu được**. Chi tiết và bằng chứng ở §4–§5.

## 1. Bộ dữ liệu snippet

`build_snippet_set.py` + `build_snippet_human_extra.py` → `snippet/*.jsonl`,
`FeatureDump` → `snippet/feat_*.jsonl`. Mỗi dòng vẫn là 1 mẫu code + 78 feature
(dùng đúng `FeatureMetricsCalculationService`, không thêm feature mới).

| Tệp | Đơn vị | Nhãn | Tổng | train/test | Nguồn |
|---|---|---|---:|---:|---|
| `snip_lc` | hàm sau khi bỏ vỏ `class Solution` | human | 3.744 | 3.015/729 | LeetCode (doocs) |
| `snip_cn` | hàm còn lại sau khi bỏ `main` | human | 299 | 241/58 | CodeNet ≤ 60 dòng |
| `snip_ppa` | hàm sau khi bỏ `main` | human | 34 | 23/5 | PPA sạch |
| `snip_sv` | hàm sau khi bỏ `main` | human | 20 | 11/4 | 50 file SV (chỉ 20 có hàm ngoài `main`) |
| `snip_ai` | hàm sau khi bỏ `main` | AI | 280 | 201/38 | course chatgpt/claude/gemini/qwen |
| `snip_hf` | hàm sau khi bỏ `main` | AI | 1.037 | 835/102 | AI thật ChatGPT-4/3.5 |
| `snip_frag` | nguyên mảnh | AI | 195 | 137/28 | mảnh Gemini — **generator chưa từng học** |

Gộp trùng theo skeleton trong từng tệp. Chú ý: chỉ 34/137 file PPA human và
20/50 file SV còn hàm sau khi bỏ `main` — phần lớn code sinh viên dồn hết vào
`main`, nên "human ngắn cấp hàm" trong miền PPA gần như không có.

## 2. Kết quả (ngưỡng 0,50, RF 500+250 cây, đúng cấu hình hệ thống)

`SnippetEval.java` → `snippet/run_snippet_eval.log`.

| # | Train | LC test FPR | CodeNet-short FPR | SV FPR | AI course R | AI thật R | **Mảnh Gemini R** |
|---|---|---:|---:|---:|---:|---:|---:|
| N1 | 1.234: LC human vs AI course | 0% | 24,1% | 25% | 50,0% | 14,7% | **0,5%** |
| N2 | 4.056: LC+SV+PPA human vs AI course+AI thật | 1,2% | **69,0%** | 25% | 60,5% | 94,1% | **27,2%** |
| N3 | N2 + 137 mảnh Gemini trong train | 1,2% | 72,4% | 50% | 65,8% | 95,1% | **96,4%** |
| N4 | N2 + 241 hàm CodeNet ngắn | 0,7% | **5,2%** | 25% | 60,5% | 94,1% | **15,9%** |
| N5 | human SV+PPA+CodeNet, bỏ LC | **77,0%** | 3,4% | 75% | 92,1% | 38,2% | **80,0%** |
| N6 | chỉ CodeNet ngắn vs AI course | **87,1%** | 3,4% | 100% | 92,1% | 51,0% | **90,8%** |

Đọc bảng:

- **N1**: học human LeetCode rồi đem bắt mảnh Gemini → 0,5%. Tức là học "kiểu
  LeetCode" không chuyển sang "kiểu bài giáo trình".
- **N3**: cho mảnh Gemini vào train → 96,4%. Học thuộc, không phải học dấu hiệu.
- **N5/N6**: bỏ LeetCode khỏi human → mảnh Gemini 80–91%, nhưng human LeetCode bị
  gắn nhãn AI 77–87%. Đây là **thiên lệch miền bài**, không phải phát hiện AI.
- **N4**: thêm human ngắn thật (CodeNet) sửa được lỗi báo nhầm human ngắn
  (69% → 5,2%) nhưng làm recall mảnh Gemini **giảm** 27,2% → 15,9%.

Kiểm tra chéo để chắc chắn là thiên lệch miền bài:

| Train | Test | Kết quả |
|---|---|---:|
| chỉ PPA human vs AI | LeetCode human | FPR **99,5%** |
| chỉ PPA human vs AI | mảnh Gemini | R 99,5% |
| chỉ LeetCode human vs AI | mảnh Gemini | R 0,5% |

Cùng một model, đổi miền human là kết quả đảo hoàn toàn → feature hiện tại đo
"văn phong của miền bài", không đo "do AI viết".

## 3. Đường đổi ngưỡng của N4 (bộ cân bằng nhất)

| Ngưỡng | Mảnh Gemini R | LC FPR | AI course R | AI thật R | CodeNet-short FPR |
|---:|---:|---:|---:|---:|---:|
| 0,15 | 87,7% | 7,3% | 89,5% | 100% | 48,3% |
| 0,20 | **74,9%** | **5,1%** | 84,2% | 100% | **41,4%** |
| 0,30 | 57,9% | 2,7% | 78,9% | 97,1% | 29,3% |
| 0,35 | 49,2% | 1,9% | 71,1% | 97,1% | 24,1% |
| 0,45 | 26,7% | 1,1% | 60,5% | 94,1% | 6,9% |
| 0,50 | 15,9% | 0,7% | 60,5% | 94,1% | 5,2% |

Không có ngưỡng nào cho "recall cao mà FPR thấp": muốn 75% mảnh Gemini thì phải
chấp nhận 41% chương trình human ngắn bị báo nhầm. Ở ngưỡng an toàn (0,45–0,50)
thì recall 16–27%, **không hơn model cấp file hiện tại (29,5%)**.

## 4. Feature đơn lẻ mạnh nhất (để biết còn đường nào không)

AUC đơn biến (một feature, không train):

| So sánh | Feature mạnh nhất | AUC |
|---|---|---:|
| mảnh Gemini vs LeetCode human | `indentationConsistency` (0,55 vs 0,62) | 0,901 |
| AI course vs SV human (cùng bộ bài) | `whitespaceRatio` (0,29 vs 0,37) | 0,809 |
| AI course vs CodeNet ngắn | `namingQualityScore` (0,85 vs 0,75) | 0,959 |

Hai dòng đầu là **nhiễu miền bài**: LeetCode không có dòng trống, không có
`main`, thụt lề 4 space; mảnh Gemini có dòng trống và thụt lề khác. Dòng thứ ba
là khác biệt có thật nhưng chỉ đúng với CodeNet (tên biến kiểu thi đấu `n, a, i`),
không đúng với sinh viên.

Kết luận: 58 feature hiện có (độ dài, comment, thụt lề, đặt tên, độ phức tạp)
**không chứa tín hiệu "AI viết"** ở cấp đoạn ngắn. Cần feature khác loại:
token-level (dùng `std::`/`auto`/`range-for` có hệ thống), cách viết comment
("Bước 1:", "Gợi ý:"), cặp API lặp lại, hoặc so khớp với kho lời giải AI đã biết.

## 5. Khuyến nghị

1. **Không dùng `snippet/model_bundle_snippet.weka` thay model cấp file.** Ở
   ngưỡng an toàn nó không hơn gì (26,7% vs 29,5%), ở ngưỡng mạnh nó báo nhầm
   human ngắn 24–41%.
2. **Nếu muốn phân tích mảnh hàm trong production: dùng cổng "đủ bằng chứng",
   không dùng model.** Code không có `int main(` thì trả về
   *chưa đủ bằng chứng* thay vì kết luận human/AI. Đo trên dữ liệu thật:

   | Tập | Có `main` | Bị cổng giữ lại |
   |---|---:|---:|
   | PPA (239) | 100% | 0% |
   | AI thật HF (2.467) | 96,4% | 3,6% |
   | CodeNet (1.619) | 97,2% | 2,8% |
   | course AI+SV (539) | 100% | 0% |
   | LeetCode (3.744) | 0% | 100% |
   | mảnh Gemini (200) | 0% | 100% |

   (Số lấy từ `GateAudit.java` chạy trên chính lớp production.)

   Đây là thay đổi **chỉ thêm** (một nhánh if trước khi gọi classifier), không
   sửa model, không đụng dữ liệu; đổi lại công cụ không còn gắn nhãn sai cho
   mảnh hàm — nhưng cũng không phát hiện được AI viết mảnh hàm. Đã code:
   `CodeEvidenceGate.java` + 8 dòng trong `AiOriginClassificationService`,
   **mặc định bật**, tắt bằng `-Dppa.classify.require-complete-program=false`;
   8 test trong `CodeEvidenceGateTest` (pass).
3. **Muốn bắt AI viết đoạn ngắn thật thì phải có dữ liệu đúng miền**: bài tập
   PPA thật + lời giải AI viết trên chính bài đó, dạng mảnh hàm, ≥ 100 mẫu/nguồn.
   Bộ Gemini 195 mảnh hiện tại không đủ để vừa train vừa test.
4. Giữ `snip_cn` (299 hàm CodeNet ngắn): đây là negative human ngắn thật duy nhất
   hiện có, dùng được cho mọi thí nghiệm sau này.

## 5b. Thêm 18 feature "văn phong tác giả" — vẫn không được

`extra_features.py` thêm 18 feature không phụ thuộc độ dài: banner chia mục
(`// ===`), comment kiểu "Bước 1 / Gợi ý / Trả về", comment tiếng Việt có dấu,
số từ mỗi comment, `std::`, `<bits/stdc++.h>`, `using namespace std`, range-for,
`auto`, `endl`, `cout` vs `printf`, tỉ lệ dấu `=` có khoảng trắng, tab vs 2/4
space, dòng có khoảng trắng cuối. Tổng 96 feature, chạy lại toàn bộ N1–N6
(`snippet_plus/run_plus.log`).

| # | Mảnh Gemini R | LC FPR | AI course R | AI thật R | CodeNet-short FPR |
|---|---:|---:|---:|---:|---:|
| N4 cũ (78 feature) @0,50 | 15,9% | 0,7% | 60,5% | 94,1% | 5,2% |
| N4 mới (96 feature) @0,50 | 7,2% | 0,0% | 55,3% | 100% | 5,2% |
| N4 mới @0,15 | 76,4% | 4,5% | 86,8% | 100% | 43,1% |
| N4 cũ @0,15 (để so) | 87,7% | 7,3% | 89,5% | 100% | 48,3% |

AUC frag-vs-LeetCode: 0,961 (cũ) → 0,965 (mới) — không đổi trong nhiễu. Đường
đổi ngưỡng dịch lên một chút nhưng cùng hình dạng: muốn recall cao vẫn phải hy
sinh human ngắn. Feature "kiểu viết" vẫn bị nhiễu miền bài (comment tiếng Việt
có cả ở SV, banner có cả ở SV).

Kết luận không đổi: **thiếu tín hiệu, không thiếu feature dạng này**.

## 6. Tái lập

```powershell
python ppa\ml\codenet_cpp\build_snippet_set.py          # -> snippet/snip_*.jsonl
python ppa\ml\codenet_cpp\build_snippet_human_extra.py  # -> snippet/snip_cn.jsonl
java -Xss16m -cp "<classpath>" FeatureDump snippet\snip_lc.jsonl  snippet\feat_snip_lc.jsonl
# ... lặp cho sv, ppa, ai, hf, frag, cn
javac -encoding UTF-8 -cp "<classpath>" -d "<classes>" ppa\ml\codenet_cpp\SnippetEval.java
java -Xmx6g -cp "<classpath>" SnippetEval ppa\ml\codenet_cpp
java -Xmx6g -cp "<classpath>" CourseBundleCheck snippet\model_bundle_snippet.weka snippet\feat_snip_frag.jsonl
```

## 7. Hạn chế

- Đơn vị "hàm" làm mất 3/4 file PPA human và 3/5 file SV (code dồn vào `main`)
  → human trong miền PPA/SV chỉ còn 54 mẫu, chia test 9 mẫu.
- Mảnh Gemini đến từ cùng bộ 6 chương với AI trong train (khác generator, có thể
  trùng bài) → N4 có thể vẫn là "nhớ bài", không phải "nhớ công cụ".
- Không có compiler: không kiểm chứng snippet chạy đúng.
- Test human ngắn thật (CodeNet) chỉ 58 mẫu → mỗi mẫu 1,7 điểm phần trăm.
