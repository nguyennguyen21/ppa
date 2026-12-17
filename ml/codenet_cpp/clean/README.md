# Bộ dữ liệu PPA sạch + thử nghiệm dữ liệu AI thật

Ngày: 2026-12-13. Thư mục này chứa bộ dữ liệu đã sửa theo 5 khuyến nghị trong
`../DATA_AUDIT.md`, cùng toàn bộ số liệu đo lại. **Không ghi đè dữ liệu hay model
production.**

## 1. Đã sửa gì

| Vấn đề | Cách sửa | Bằng chứng |
|---|---|---|
| DB có 2.205 dòng nhưng chỉ 289 digest (import lặp) | `build_clean_dataset.py` gộp 1 dòng/digest trước khi chia | 2.205 → 289 → 239 mẫu có nhãn |
| Chia theo assignment làm cùng sinh viên/bài nằm 2 phía | Nhóm = union-find(`sinh viên`, `skeleton`), chia theo **nhóm** | 69 nhóm, **0 nhóm** cắt qua train/val/test |
| 21/34 mẫu test cũ có bản gần trùng trong train | Chia lại; kiểm tra lại bằng skeleton | 0 rò ri; test 47 mẫu (20 AI / 27 human) |
| Nhãn chỉ gán theo assignment, không kiểm chứng | `label_audit.csv`: bằng chứng từng file (cặp AI↔human, độ giống, header) | 102/102 file AI có file human cùng sinh viên, giống 0,918–1,000 |
| Chỉ có 85 mẫu AI, không đa dạng | Thêm 1.065 mẫu AI thật (ChatGPT-4/3.5, 790 bài) từ `HumanVsAI_CodeDataset.csv` | train 853 / val 106 / test 106 |
| CodeNet vẫn giữ vai trò human đa dạng | E2/E5/E7 đều có CodeNet 1.221 train | FPR trên LeetCode 17,3% → 0,7% |
| LeetCode chỉ thêm khi cần, phải hiệu chỉnh ngưỡng | E6/E7 + ngưỡng chọn trên validation | LeetCode FPR 32,5% → 0%; PPA recall 0,90 sau hiệu chỉnh |

## 2. Bộ chia sạch

```
239 mẫu = 102 AI + 137 human, 120 sinh viên, 69 nhóm
train 156 (67 AI / 89 human)
val    36 (15 AI / 21 human)   <- dùng để chọn ngưỡng, không đụng test
test   47 (20 AI / 27 human)
```

- `person` = token đầu của `student_name` (`CaoGiaUyen GK2 H05` → `caogiauyen`),
  vì DB lưu cùng một người dưới nhiều tên lớp khác nhau.
- `skeleton` = bỏ comment/string/số/tên biến, bỏ whitespace.
- Kiểm tra sau chia: không `person` nào, không `skeleton` nào xuất hiện ở 2 split.
- Chi tiết: `summary.json`, `split.json`, `raw_clean.jsonl`.

## 3. Kiểm chứng nhãn ở cấp file

`label_audit.csv` (239 dòng) ghi cho từng file: người, file cặp, độ giống token,
header `Họ tên/MSSV`, nhãn gốc, nhãn kiểm chứng.

| Nhãn kiểm chứng | Số file | Nghĩa |
|---|---:|---|
| `ai_rewrite` | 102 | File AI **luôn** có file human cùng sinh viên; giống nhau 0,918–1,000 (median 0,952) |
| `human_original` | 101 | File human gốc, có bản AI viết lại từ nó |
| `human_unpaired` | 36 | Human không có bản AI |

Hệ quả quan trọng: lớp "AI" hiện tại **không phải AI viết từ đầu**, mà là bản
AI sửa lại gần như nguyên văn bài của chính sinh viên đó (đổi `NULL`→`nullptr`,
thụt lề, bỏ `using namespace std`, thêm `std::`). Vì vậy:

- Model đạt AUC 0,998 trên test sạch **không có nghĩa là nhận diện AI tốt**, mà là
  nhận diện "bản đã được làm sạch định dạng".
- 90/102 file AI và 125/137 file human đều có header `MSSV` → header không phải
  tín hiệu phân biệt; đừng dùng header làm nhãn.
- Muốn đo "AI viết từ đầu", phải dùng nguồn AI độc lập (mục 4).

## 4. Dữ liệu AI thật (mới)

Nguồn: `HumanVsAI_CodeDataset.csv` (bộ NCKH/KLTN có sẵn trên máy), lọc C++:

| Tập | AI (ChatGPT-4/3.5) | Human (CodeNet) |
|---|---:|---:|
| train | 853 (596 GPT-4 / 257 GPT-3.5) | 1.122 |
| val | 106 (79 / 27) | 140 |
| test | 106 (97 / 9) | 140 |

- 1.065 mẫu AI trên **790 bài khác nhau**; `problem_id` của AI và human **không
  trùng nhau** → không rò ri giữa 2 lớp.
- Chia theo `problem_id`, giữ cùng bài ở một phía; đã lọc ngoặc lệch (113), quá
  ngắn (6), gần trùng trong cùng lớp (52).
- Đây là AI viết từ đầu trên bài CodeNet, khác hẳn lớp "AI" của PPA.

## 5. Kết quả đo lại

Cùng cấu hình production: RandomForest 500 cây (seed 42) + 250 cây (seed 7),
trung bình xác suất; dải "chưa chắc" 0,40–0,50.

### 5.1 Test PPA sạch (20 AI / 27 human, không rò ri)

| Thí nghiệm | Train | Recall @0,50 | FPR @0,50 | Recall @ngưỡng cal | FPR @cal | AUC |
|---|---:|---:|---:|---:|---:|---:|
| E1 PPA sạch | 156 | 0,950 | 3,7% | 1,000 (thr 0,42) | 3,7% | 0,998 |
| E2 PPA + CodeNet | 1.377 | 0,850 | 0% | 0,950 (thr 0,32) | 3,7% | 0,995 |
| E3 PPA + AI thật | 2.131 | 0,900 | 0% | 0,900 (thr 0,64) | 0% | 0,989 |
| E4 chỉ AI thật | 1.975 | 0,950 | **92,6%** | 0,450 (thr 0,77) | 18,5% | 0,732 |
| E5 PPA + AI thật + CodeNet | 3.352 | 0,900 | 0% | 0,900 (thr 0,57) | 0% | 0,986 |
| E6 PPA + AI thật + LeetCode | 5.146 | 0,850 | 0% | 0,900 (thr 0,47) | 0% | 0,980 |
| E7 PPA + CodeNet + LeetCode | 4.392 | 0,800 | 0% | 0,950 (thr 0,19) | 7,4% | 0,994 |

`thr cal` = ngưỡng tối đa hoá F1 trên tập **val 36 mẫu** (không dùng test).

### 5.2 Test AI thật (106 AI / 140 human, cùng miền)

| Thí nghiệm | Recall/FPR @0,50 | Recall/FPR @ngưỡng val | AUC |
|---|---|---|---:|
| E1 | 98,1% / 40,0% | 89,6% / 3,6% (thr 0,59) | 0,970 |
| E2 | 2,8% / 0% | 91,5% / 2,1% (thr 0,01) | 0,969 |
| E3 | 100% / 0% | 100% / 1,4% (thr 0,23) | 1,000 |
| E4 | 100% / 0% | 100% / 1,4% (thr 0,21) | 1,000 |
| E5 | 99,1% / 0% | 100% / 2,1% (thr 0,12) | 1,000 |
| E6 | 100% / 0% | 100% / 2,9% (thr 0,17) | 1,000 |
| E7 | 0% / 0% | 84,9% / 2,9% (thr 0,01) | 0,956 |

E7 lệch calibration mạnh: thêm LeetCode kéo ranh giới về human, ngưỡng 0,50 bỏ
sót toàn bộ AI thật; phải hiệu chỉnh lại mới dùng được.

### 5.3 FPR trên code human ngoài miền (ngưỡng 0,50)

| Thí nghiệm | LeetCode (729) | CodeNet (279) |
|---|---:|---:|
| E1 PPA sạch | 17,3% | 44,1% |
| E2 PPA + CodeNet | **0,7%** | **0%** |
| E3 PPA + AI thật | 32,5% | 2,2% |
| E4 chỉ AI thật | 56,0% | 2,9% |
| E5 PPA + AI thật + CodeNet | 32,1% | 1,1% |
| E6 PPA + AI thật + LeetCode | **0%** | 1,8% |
| E7 PPA + CodeNet + LeetCode | **0%** | **0%** |

## 6. Đọc kết quả

1. **CodeNet vẫn là thứ giữ FPR thấp.** PPA-only báo nhầm 44% code CodeNet và 17%
   code LeetCode; thêm CodeNet kéo xuống 0–0,7%. Đúng như khuyến nghị trước.
2. **AI thật giúp PPA recall 0,85 → 0,90 ở ngưỡng 0,5** và giữ FPR 0%, nhưng không
   phá trần: E1 (chỉ PPA) đã 0,95. Trần bị giới hạn bởi nhãn PPA (bản viết lại),
   không phải bởi số mẫu.
3. **Chỉ train trên AI thật thì không dùng được cho PPA**: FPR 92,6% vì code sinh
   viên "bẩn" bị coi là AI. Vẫn phải có dữ liệu cùng miền PPA.
4. **LeetCode chỉ nên thêm nếu sản phẩm chấm snippet `class Solution`.** Khi thêm,
   bắt buộc hiệu chỉnh ngưỡng trên validation: E6 sau hiệu chỉnh vẫn 0,90 recall /
   0% FPR trên PPA, đồng thời 0% FPR trên LeetCode. Nếu không hiệu chỉnh, E7 tụt
   recall AI thật xuống 0 ở ngưỡng 0,5.
5. **Đừng trích AUC 0,99 của PPA như bằng chứng "nhận diện AI"**: cặp AI/human
   giống nhau 0,92–1,00 token. Con số đúng để báo cáo là kết quả trên bộ AI thật
   (E3/E5: AUC ~1,0 cùng miền; E1 cross-domain 0,970) **kèm** cảnh báo miền dữ liệu.

## 7. Tái lập

```powershell
python ppa\ml\codenet_cpp\build_clean_dataset.py     # DB -> clean/raw_clean.jsonl + split + audit
python ppa\ml\codenet_cpp\extract_ai_csv.py          # CSV -> clean/hf_raw.jsonl
java -Xss16m -cp "<classpath>" FeatureDump ppa\ml\codenet_cpp\clean\raw_clean.jsonl ppa\ml\codenet_cpp\clean\features_clean.jsonl
java -Xss16m -cp "<classpath>" FeatureDump ppa\ml\codenet_cpp\clean\hf_raw.jsonl  ppa\ml\codenet_cpp\clean\features_hf.jsonl
javac -encoding UTF-8 -cp "<classpath>" -d "<classes>" ppa\ml\codenet_cpp\CleanEval.java
java -Xmx6g -Xss16m -cp "<classpath>" CleanEval ppa\ml\codenet_cpp
python ppa\ml\codenet_cpp\prepare_candidate.py       # -> clean/candidate/*.json
```

`<classpath>` giống các lần trước: `newclasses` (bản đã sửa) đứng trước
`application/build/classes/java/main`, `domain`, `common`, `infrastructure`, và
`%TEMP%\opencode\ppa_libs\*`.

## 8. Cách áp dụng vào hệ thống (chưa làm, để tránh đổi production)

`clean/candidate/` đã có đúng schema:

```
candidate/train.json (156)  candidate/val.json (36)  candidate/test.json (47)
candidate/split_manifest.json  candidate/dataset_meta.json
```

Thứ tự áp dụng an toàn:

1. Backup `presentation/Data/{data,split_manifest,train,test,dataset_meta}.json`.
2. Copy 5 file trong `candidate/` vào `presentation/Data/` (thêm `val.json`).
3. Chạy `SnippetMetricsBackfillService` để DB có feature theo code đã sửa
   (feature trong `candidate/` đã tính bằng code mới).
4. Retrain và **hiệu chỉnh ngưỡng trên `val.json`**, rồi mới thay bundle.
5. Model đang chạy vẫn dùng `ml/model_bundle.weka` cũ cho tới bước 4 → không bị ảnh
   hưởng.

Lưu ý: `dataset_meta.json` mới có `datasetHash` khác model cũ; nếu quy trình deploy
kiểm tra hash thì phải retrain trước khi deploy.

## 9. Hạn chế còn lại

- 239 mẫu vẫn quá ít; test 47 mẫu → mỗi mẫu = 2,1 điểm phần trăm, khoảng tin cậy rộng.
- Nhãn PPA là "AI viết lại bài human", không đại diện AI viết từ đầu. Cần bộ AI
  viết từ đầu trên chính 4 bài của PPA (hoặc gán nhãn lại theo nguồn gốc).
- Mới có C++; chưa có Python/Java, snippet ngắn, code không `main`.
- Bộ AI thật là ChatGPT-4/3.5 (2023); chưa có Claude/Gemini/Codex, chưa có code AI
  đã bị người sửa.
- Ngưỡng hiệu chỉnh trên 36 mẫu val còn nhiễu; nên gom thêm val hoặc dùng repeated CV.

## 10. Bổ sung 2026-12-14: bộ dữ liệu giáo trình trong `Data_code_url_internet`

Đã kiểm tra 8 bộ dữ liệu (5 model AI + bộ SV/AI 50 bài + CodeNet + LeetCode) và
train thử. Kết luận: chatgpt/claude/gemini/qwen dùng được nhưng **chỉ khi** thêm
LeetCode human vào train; deepseek là khung bài tập rỗng (loại). Model hiện tại
chỉ bắt 33,8% bộ AI mới (AUC 0,491). Ứng viên tốt nhất (C7) đạt PPA 0,95 recall /
3,7% FPR, LeetCode FPR 0%, nhưng **khuyến nghị chưa deploy**. Số liệu, bảng thí
nghiệm và bundle ứng viên: [`course/README.md`](course/README.md).
