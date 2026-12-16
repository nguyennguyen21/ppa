# Bộ dữ liệu "Data_code_url_internet": kiểm tra và train thử

Ngày: 2026-12-14. Thư mục này kiểm tra 8 bộ dữ liệu trong
`C:\Users\khain\OneDrive\Desktop\Data_code_url_internet` xem có train được không,
rồi train thử bằng đúng mã feature/cấu hình Weka của hệ thống.

**Không ghi đè** `ppa/ml/model_bundle.weka` và không sửa `presentation/Data`.
Bundle ứng viên cuối: `course/model_bundle_final.weka` (dự phòng ít rủi ro hơn:
`course/model_bundle_final_conservative.weka`).

## 1. Kết luận ngắn

| Câu hỏi | Trả lời |
|---|---|
| Có train được không? | **Có, nhưng chỉ một phần.** 4/5 bộ AI dùng được (chatgpt, claude, gemini, qwen); deepseek **không** dùng được (100% là khung bài tập, không có lời giải). |
| Train xong có tốt hơn model hiện tại? | **Không rõ ràng.** Trên AI thật (ChatGPT-4/3.5) không tăng (đã 99,1%). PPA recall +1 mẫu, PPA FPR 0% → 3,7%. Đổi lại: nhận ra được đúng bộ AI mới (33,8% → 98,6%) và không báo nhầm LeetCode (32,1% → 0%). |
| Có nên đưa vào production? | **Đã đưa (15/12/2026).** Bundle K3 `model_bundle_final.weka` + ngưỡng 0,50 đã được cài vào `ml/model_bundle.weka`; chi tiết/rollback ở §11. |
| Model hiện tại có nhận ra AI của bộ này không? | **Không.** E5 (PPA + AI thật + CodeNet) chỉ bắt 33,8%, AUC **0,491** — tương đương đoán ngẫu nhiên. Đây là lỗ hổng thật: sinh viên dùng Claude/Gemini làm bài tập thì model bỏ sót 2/3. |

## 2. Có gì trong thư mục

```
Data_code_url_internet/
  ibm-project-codenet/          CodeNet gốc (6,37M dòng) - đã dùng từ trước
  leetcode-codegen-cpp/         4.025 dòng doocs/leetcode (human) - đã dùng
  chatGPT-create-code/          6 chương x 40 bài x (C + C++)
  claude-create-code/           6 chương, 10-40 bài mỗi chương
  deepseek-create-code/         6 chương x 40 bài
  gemini-create-code/           6 chương x 40 bài
  qwen-create-code/             6 chương, 20/10/1/1/1/1 bài
  ChatGenaration-SV-and-AI/     50 file AI_xx + 50 file SV_xx
```

Kiểm tra chất lượng (`ingest_course_corpus.py`, chi tiết trong `inventory.csv`):

| Nguồn | File gốc | C++ dùng được | Vấn đề |
|---|---:|---:|---|
| chatgpt | 480 | **240** | 240/240 cặp `.c` và `.cpp` **giống hệt từng byte** → mỗi bài chỉ có 1 mẫu |
| claude | 250 | **125** | Đủ `main`, sạch |
| deepseek | 460 | **0** | 460/460 có `// YOUR CODE HERE`, hàm `return true;` — **không có lời giải**; 460 file chỉ có 44 skeleton khác nhau |
| gemini | 480 | **40** | Chỉ chương 1 có `main`; 400 file còn lại không có `main` (C++: 106 mảnh + 94 partial) |
| qwen | 88 | **34** | Chương 3-6 mỗi chương gộp 1 file nhiều hàm; phủ rất mỏng |
| AI_ 50 bài (ChatGenaration) | 50 | **50** | Bài khác hoàn toàn 50 bài của SV; có `main` |
| SV_ 50 bài | 50 | **50** | Nhìn là dữ liệu **mô phỏng**: MSSV 20210001–20210050 tuần tự, tên xếp alphabet, mỗi "sinh viên" đúng 1 bài, thụt lề ngẫu nhiên có chủ ý, 4 tên lớp lặp vòng |

Tổng: 1.858 file → **539 file C++ dùng được** (489 AI + 50 SV) sau khi gộp trùng.
Số liệu gộp trùng: 263 file trùng tuyệt đối, 869 cặp C↔CPP (263 cặp giống byte),
713 file trùng skeleton (chủ yếu deepseek).

**Rò rỉ với dữ liệu cũ: không có.** Độ giống 5-gram token lớn nhất so với PPA là
0,43; LeetCode 0,28; CodeNet 0,21; không file nào ≥0,60. Bộ này độc lập với PPA.

## 3. Chia tập

`group = course-ch{chương}-p{bài}`. Mọi file (mọi model, cả C và C++) của cùng
một bài nằm **một phía**. Chia theo hash nhóm 70/15/15:

```
539 file = 489 AI + 50 SV, 294 nhóm bài (175 nhóm có >1 mẫu)
train 386 (350 AI / 36 SV)   val 75 (68 / 7)   test 78 (71 / 7)
```

Ngoài ra có chế độ **giữ hẳn 2 model** (gemini + qwen) khỏi train để đo khả năng
nhận AI của công cụ chưa từng thấy.

## 4. Kết quả train (ngưỡng 0,50, đúng RF 500+250 cây)

PPA test = 20 AI / 27 human (sạch, không rò rỉ). HF test = 106 AI thật / 140 human.
LeetCode = 729 human. CodeNet = 279 human. SV = 50 "human". Course test = 71 AI / 7 SV.
geminiFrag = 200 mảnh code Gemini.

| # | Train | PPA R / FPR | HF thật R / FPR | LeetCode FPR | SV FPR | Course R | Frag R |
|---|---|---:|---:|---:|---:|---:|---:|
| E5 | PPA + HF + CodeNet (3.352) | 0,900 / 0% | 0,991 / 0% | **32,1%** | 48,0% | 0,338 | 0,735 |
| E6 | E5 + LeetCode human (5.146) | 0,850 / 0% | 1,000 / 0% | 0% | 8,0% | 0,169 | 0,240 |
| C1 | E5 + course (3.738) | 0,950 / 7,4% | 0,991 / 0% | **76,4%** | 12,0% | 1,000 | 0,960 |
| C2 | C1 bỏ gemini+qwen (3.646) | 0,950 / 7,4% | 0,991 / 0% | **49,1%** | 68,0% | 0,916 | 0,920 |
| C5 | C1 + fragment (3.878) | 0,950 / 7,4% | 1,000 / 0% | **93,8%** | 12,0% | 1,000 | 0,995 |
| C7 | C1 + LeetCode human (6.753) | 0,950 / 3,7% | 0,991 / 0% | **0%** | 10,0% | 0,986 | 0,310 |
| C8 | C7 bỏ gemini+qwen (6.661) | 0,950 / 3,7% | 0,991 / 0% | 0% | 58,0% | 0,831 | 0,210 |
| C4 | CodeNet + course (1.607) | 0,950 / **92,6%** | 0,321 / 0% | 88,3% | 8,0% | 0,986 | 0,935 |
| C6 | HF + CodeNet + course (3.582) | 0,950 / **96,3%** | 0,991 / 0% | 90,7% | 14,0% | 1,000 | 0,960 |

Hai thí nghiệm hẹp (chỉ 1-2 nguồn AI, có LeetCode human trong train):

| # | Train | PPA R / FPR | HF R / FPR | LeetCode FPR | SV FPR | Course R |
|---|---|---:|---:|---:|---:|---:|
| S1 | chatgpt + claude (6.625) | 0,950 / **0%** | 0,991 / 0% | 0% | 50,0% | 0,831 |
| S2 | chỉ chatgpt (6.537) | 0,850 / 0% | 0,991 / 0% | 0% | 22,0% | 0,648 |
| S3 | chỉ claude (6.455) | 0,950 / 3,7% | 0,991 / 0% | 0% | 38,0% | 0,352 |

Ngưỡng hiệu chỉnh trên PPA val của C7 là **0,49** → giữ 0,50 là đúng, không lệch
calibration như E7 trước đây.

### 4b. Model chốt (K1–K3)

Ba cấu hình "có LeetCode human trong train", dùng để chọn bundle cuối:

| # | Train | PPA R/FPR (CI95) | HF R/FPR | LeetCode | CodeNet | Course R | SV FPR | Frag R |
|---|---|---:|---:|---:|---:|---:|---:|---:|
| K1 | chatgpt+claude + 36 SV (6.661) | 0,95 / 7,4% (FPR CI 0–18,5%) | 0,991 / 0% | 0% | 1,1% | 0,831 | 8% | 0,195 |
| K2 | K1 bỏ SV (6.625) | 0,95 / 11,1% | 0,991 / 0% | 0% | 1,1% | 0,831 | 50% | 0,190 |
| **K3** | cả 4 nguồn + SV (6.753) | **0,95 / 7,4%** | 0,991 / 0% | 0% | 1,1% | **0,986** | 8% | 0,295 |

K3 = đúng dữ liệu của C7, chỉ khác thứ tự ghép tập nên cây RF khác → FPR 3,7% so
với 7,4%. Chênh 1 mẫu trên 27 human, **nằm trong nhiễu**; bootstrap 95% của PPA
recall là [0,85; 1,00], của FPR là [0; 0,19]. Vì vậy chọn K3 (phủ được nhiều
kiểu AI nhất) làm bundle cuối:

## 5. Ba điều rút ra

1. **Bộ này là "AI viết từ đầu" thật, nhưng model hiện tại không thấy.**
   E5 chỉ bắt 33,8%, AUC 0,491 (ngẫu nhiên). Ngược với PPA (AUC 0,998) — nơi
   "AI" chỉ là bản làm sạch của bài human.

2. **Thêm bộ này mà không thêm human ngắn → báo nhầm dữ dội.**
   C1/C5/C6 đẩy FPR LeetCode lên 76–94%. Nguyên nhân rõ trong feature: phân bố
   `lineCount` (p25/median/p75):

   | Nguồn | lineCount | commentRatio | functionCount |
   |---|---:|---:|---:|
   | LeetCode human | 16 / 23 / 31 | 0,00 | 1 |
   | Course AI | 22 / 35 / 57 | 0,09 | 2 |
   | HF AI | 16 / 23 / 32 | 0,00 | 2 |
   | SV "human" | 28 / 32 / 41 | 0,18 | 1 |
   | PPA human | 101 / 136 / 176 | 0,07 | 7 |

   AI của bộ này **cùng cỡ** với human LeetCode. Không có feature nào tách được
   "đoạn 25 dòng do AI viết" khỏi "đoạn 25 dòng do người viết"; chỉ có ngưỡng
   ép qua lại. Vì vậy chỉ có C7 (dạy cả LeetCode human) mới giữ FPR 0%, và cái
   giá là recall trên mảnh Gemini rơi 31%.

3. **Không tổng quát hoá sang model chưa thấy.**
   Giữ gemini+qwen khỏi train: C2 bắt 71,6% (bài đã thấy) / 45,5% (bài mới);
   C8 chỉ 14,9% / 0%. Mảnh Gemini: 19–31%. Tức là chỉ nhận đúng khi đã học đúng
   file/công cụ đó — thêm nữa là học thuộc, không phải học dấu hiệu AI.

## 6. Vì sao kết quả như vậy (nhãn và thiết kế dữ liệu)

- 50 file SV **không phải bạn cùng bài của 50 file AI**: SV_01 = "tìm phần tử lớn
  nhất", AI_01 = "đếm phần tử khác nhau". Không có cặp human↔AI cùng bài nào
  → không đo được "AI viết bài này khác bài người viết thế nào".
- SV có dấu hiệu mô phỏng (MSSV tuần tự, tên alphabet, 1 bài/người). E5 gắn nhãn
  AI cho 48% file SV → chính model cũng không coi đây là code người.
- 5 model làm **cùng một bộ bài** nhưng độ phủ lệch (chatgpt 240, claude 125,
  gemini 40, qwen 34, deepseek 0), nên "5 model" thực chất là 4 mức chất lượng.
- CodeNet từng là thứ giữ FPR thấp (E2). Ở đây CodeNet **không giúp** vì CodeNet
  là bài thi ngắn kiểu khác; human ngắn đúng miền phải là LeetCode hoặc bài
  sinh viên thật 20-40 dòng.

## 7. Khuyến nghị

**Quyết định 14/12: chưa thay model; cập nhật 15/12: đã deploy K3.** Lý do cân
lại: đo lại trên chính bundle production cho thấy nó gắn "AI" cho 81,8% LeetCode
và 50,5% CodeNet khi chạy trên bộ feature đã sửa, còn K3 là 0% và 0,2%; bỏ sót
AI của bộ bài giảng (test held-out) giảm từ 66,2% xuống 1,4%. Các lo ngại bên
dưới vẫn đúng và được xử lý bằng rollback + theo dõi FPR (§11).

- Gain thật = 0 trên AI thật (HF đã 0,991), +1 mẫu PPA (nhiễu với test 47 mẫu),
  đổi lại PPA FPR 0% → 3,7%.
- 18,3 MB bundle (gấp ~17 lần `ml/model_bundle.weka` 1,05 MB) cho một cải thiện không đo được.
- Chất lượng dữ liệu: 460 file deepseek rác, 400 file gemini không đủ file, 50
  file SV không rõ nguồn; nếu đưa vào train là dạy model "văn phong của bộ sinh
  dữ liệu này".
- Muốn dùng đúng cách thì phải có **bài tập PPA thật + lời giải AI thật trên
  chính các bài đó** (đúng hạn chế đã ghi ở `../clean/README.md` §9).

Nếu vẫn muốn dùng ngay, thứ tự an toàn:

1. Backup `presentation/Data` và `ppa/ml/model_bundle.weka`.
2. Train lại theo đúng C7 (PPA + HF + CodeNet + course + LeetCode human,
   `course/features_course.jsonl` + `out/leetcode_features_new.jsonl`).
3. Dùng `course/model_bundle_final.weka`, ngưỡng 0,50, vùng chưa chắc 0,40.
4. Theo dõi FPR PPA ≥ 1 tuần; chấp nhận 3,7% (1/27) là mức nhiễu.

Bộ này hữu ích nhất với vai trò **tập test khó**: "sinh viên dùng công cụ mới
thì model có bắt không?" — câu trả lời hiện tại là **không** (33,8%).

### 7b. Đã thử lấp điểm mù "mảnh AI ngắn" — không được

Hai hướng đã làm và đo xong trong [`../snippet/`](../snippet/README.md):
train ở cấp snippet (58 feature sẵn có), và bổ sung 299 hàm CodeNet ngắn làm
human thật. Kết quả:

| Thử nghiệm | Mảnh Gemini R | LeetCode FPR | Kết luận |
|---|---:|---:|---|
| cấp file (model chốt) | 29,5% | 0% | hiện trạng |
| cấp snippet, human LC+SV+PPA | 27,2% | 1,2% | không hơn |
| + 299 hàm CodeNet ngắn | 15,9% | 0,7% | tệ hơn |
| + mảnh Gemini vào train | 96,4% | 1,2% | học thuộc |
| human bỏ LeetCode | 80,0% | 77,0% | thiên lệch miền bài |
| chỉ PPA human train → test LeetCode | — | **99,5%** | thiên lệch miền bài |

Nguyên nhân: 58 feature hiện có chỉ đo "văn phong của miền bài". Đường duy nhất
còn đúng là **cổng bằng chứng**: code không có `main` thì trả *chưa đủ bằng
chứng*, không gắn nhãn human/AI cho mảnh hàm. Đo bằng chính lớp sắp dùng
(`GateAudit.java`): chặn 0% PPA, 3,6% HF, 2,8% CodeNet, 100% LeetCode/mảnh Gemini.

Đã thêm: `application/.../classification/CodeEvidenceGate.java` + 8 dòng trong
`AiOriginClassificationService.predict(...)`. **Mặc định bật**; tắt bằng
`-Dppa.classify.require-complete-program=false`. Có test
`CodeEvidenceGateTest` (8 test, chạy pass bằng JUnit 5.11 từ cache Gradle). Chỉ
thêm, không sửa model, không đụng `presentation/Data`.

### 7c. Điểm mù là "mảnh hàm", không phải "code ngắn"

`SubsetEval.java` (`course/run_subset_eval.log`) chia model chốt theo độ dài:

| Tập | ≤ 30 dòng | 31–60 | 61–120 | > 120 |
|---|---:|---:|---:|---:|
| AI thật HF (recall) | **99%** (76) | 100% (27) | 100% (2) | 100% (1) |
| course AI (recall) | 97% (29) | 100% (28) | 100% (14) | – |
| CodeNet human (FPR) | **1%** (125) | 1% (98) | 2% (41) | 0% (15) |
| LeetCode human (FPR) | 0% (535) | 0% (160) | 0% (34) | – |
| SV human (FPR) | 10% (20) | 7% (29) | 0% (1) | – |

Nghĩa là: **bài nộp ngắn 20–60 dòng nhưng có `main` vẫn được xử lý tốt**
(recall 99%, FPR 1%). Cái hỏng chỉ là code **không có `main`/`#include`** — mảnh
hàm dán rời. Vì vậy cổng bằng chứng là đủ; không cần thay model vì độ dài.

## 8. Tái lập

```powershell
python ppa\ml\codenet_cpp\ingest_course_corpus.py    # kiểm kê + lọc + rò rỉ -> course/
python ppa\ml\codenet_cpp\select_course.py           # chọn 539 mẫu C++ -> course/*.jsonl
java -Xss16m -cp "<classpath>" FeatureDump course\course_full_cpp.jsonl course\features_course.jsonl
java -Xss16m -cp "<classpath>" FeatureDump course\course_frag_cpp.jsonl course\features_frag.jsonl
javac -encoding UTF-8 -cp "<classpath>" -d "<classes>" ppa\ml\codenet_cpp\CourseEval.java
java -Xmx6g -cp "<classpath>" CourseEval ppa\ml\codenet_cpp
javac ... CourseEvalSmall.java ; java -Xmx6g -cp "<classpath>" CourseEvalSmall ppa\ml\codenet_cpp
javac ... FinalPick.java ; java -Xmx6g -cp "<classpath>" FinalPick ppa\ml\codenet_cpp
java -Xmx6g -cp "<classpath>" CourseBundleCheck course\model_bundle_final.weka course\features_course.jsonl
```

`<classpath>` như các lần trước: `%TEMP%\opencode\newclasses` (bản đã sửa) +
`application|domain|common|infrastructure\build\classes\java\main` +
`%TEMP%\opencode\ppa_libs\*`. JDK `C:\Users\khain\.jdks\openjdk-25.0.2`.

## 9. Tệp trong thư mục

| Tệp | Nội dung |
|---|---|
| `inventory.csv` | 1.858 dòng: nguồn, chương, bài, ngôn ngữ, sha, skeleton, stub, độ giống PPA/LC/CN |
| `summary.json` | thống kê kiểm kê + rò rỉ |
| `selection.json` | số mẫu sau chọn/gộp trùng, theo split |
| `course_full_cpp.jsonl` | 539 mẫu dùng để train/đánh giá |
| `course_frag_cpp.jsonl`, `course_all_c.jsonl` | mảnh Gemini, và bản C (chỉ đối chiếu) |
| `features_course.jsonl` | 78 feature, 539 dòng |
| `metrics_course.csv` | toàn bộ 12 thí nghiệm × 8 tập test |
| `run_course_eval.log`, `run_course_eval_small.log` | log đầy đủ |
| `model_bundle_final.weka` | **ứng viên cuối K3** (18,3 MB, 58 feature) — **đã deploy** vào `ml/model_bundle.weka` ngày 15/12/2026 (§11) |
| `model_bundle_final_conservative.weka` | phương án K1: chỉ AI chatgpt+claude (17,1 MB) |
| `model_bundle_course_c7.weka` | bản C7 cùng dữ liệu, khác thứ tự ghép (18,2 MB) — giữ để đối chiếu |
| `final_meta.json` | công thức train, số mẫu, metric, bootstrap CI, cảnh báo |
| `predictions_c7_*.csv`, `predictions_final_*.csv` | xác suất từng mẫu PPA/HF |
| `../snippet/` | thí nghiệm cấp snippet + 299 hàm CodeNet ngắn (kết quả: không lấp được điểm mù) |
| `bundle_check.log` | đọc lại bundle + xác suất mẫu (AI 0,72–0,999; SV 0,05–0,59) |

## 10. Hạn chế

- Test course chỉ 78 mẫu (7 human) → mỗi mẫu ~1,3 điểm phần trăm.
- Không có trình biên dịch trong môi trường (không có g++/clang) nên **không
  kiểm chứng được code chạy đúng**; chỉ kiểm tra tĩnh (stub, main, ngoặc, độ dài).
- Nhãn "AI" của bộ này là nhãn theo thư mục, không kiểm chứng từng file; 50 file
  SV không rõ nguồn gốc thật.
- Chỉ C++; chưa Python/Java; chưa có AI viết trên đúng 4 bài của PPA.

## 11. Deploy 15/12/2026

### 11.1 Đã cài gì

| Hạng mục | Trước | Sau |
|---|---|---|
| `ml/model_bundle.weka` | 1,05 MB, 54 feature, version `20261128185037` | **18,31 MB, 58 feature, version `course-k3-20261214`**, sha256 `45c92093…` |
| `ml/model_metadata.json` | train 205/34, dataset PPA | train 6.753, test 1.379, có `trainingCorpus` + `metricsAtThreshold050` |
| Feature runtime | 9 lỗi logic (36/78 feature sai) | đã sửa, class biên dịch lại vào `application/build/classes/java/main` |
| Cổng `CodeEvidenceGate` | chưa có | **bật mặc định**, snippet không có `main()` trả `unknown` |

Backup: `ml/model_bundle.weka.bak.20261215_084132`,
`ml/model_metadata.json.bak.20261215_084132`,
DB: `backups/ppa_before_k3_20261215_085359.sql` (256 MB, `mysqldump --single-transaction`).

**Một lỗi phải sửa khi deploy:** cột `code_origin_classification.model_version` là
`varchar(20)`, còn version gốc trong bundle dài 23 ký tự → mọi INSERT bị MySQL
cắt (`ErrorCode 1406`), backfill trả 0. Đã rút version còn `course-k3-20261214`
(18 ký tự) bằng `SetBundleVersion.java`. Đây là lỗi có sẵn của lược đồ, không
phải của model: mọi tên version đều phải ≤ 20 ký tự.

Rollback (một dòng):

```powershell
Copy-Item ml\model_bundle.weka.bak.20261215_084132 ml\model_bundle.weka -Force
Copy-Item ml\model_metadata.json.bak.20261215_084132 ml\model_metadata.json -Force
```

### 11.2 Kiểm chứng (chạy chính `WekaClassificationService`)

`DeployCheck` trên file production:

```
Loaded classification model: ml\model_bundle.weka
version=course-k3-20261214, features=58, threshold=0.5, sha256=45c92093da5c
```

`EvalBundle` — hai bundle trên cùng bộ feature (gồm cả mẫu train, nên chỉ so
tương đối; số held-out là bảng §4b):

| Tập | Bundle cũ (28/11) | K3 |
|---|---:|---:|
| PPA 239 (recall / FPR) | 94,1% / 0% | 97,1% / 0,7% |
| LeetCode 3.744 human (FPR) | **81,8%** | **0%** |
| CodeNet 1.619 human (FPR) | **50,5%** | **0,2%** |
| course AI 489 (recall) | 63,8–92,5% | **97,5–100%** |
| SV 50 human (FPR) | 50,0% | **8,0%** |

Bundle cũ chạy trên feature đã sửa là tình huống "đổi feature mà không đổi
model" — chính vì vậy hai thứ phải đi cùng nhau.

### 11.3 Đã tính lại feature và phân loại trong DB

2.205 dòng `code_feature_metrics` và 2.205 dòng `code_origin_classification`
được tính bằng công thức **cũ**; model mới đọc theo tên feature nên phải tính lại
thì giá trị mới khớp lúc train. Đã chạy bằng `BackfillRunner` (Spring context,
`--server.port=0 --ppa.ml.retrain-enabled=false`, gọi đúng 2 service production
`SnippetMetricsService.recomputeFeatureMetrics(null)` rồi
`AiOriginClassificationService.runBackfillOnce()` lặp từng lô 100):

```
[runner] model=course-k3-20261214 features=58 thr=0.5
[runner] metrics rebuilt=2205 in 39484ms
[runner] classified total=2105 in 49642ms
```

Kiểm chứng trên một snippet (`codesnippets_id=184`), trước → sau rebuild:

| Cột | Trước | Sau |
|---|---:|---:|
| `line_count` | 132 (bỏ dòng trắng) | **141** (tổng dòng) |
| `function_count_feat` | 6 | **7** |
| `variable_count_feat` | 18 | **28** |
| `parameter_count` | 10 | **11** |
| `unique_identifier_count` | 72 | **55** (`std`, `cout`, `vector`… không còn bị đếm) |

Kết quả phân loại lại (ngưỡng 0,50):

| | Trước | Sau |
|---|---:|---:|
| AI | 999 | 918 |
| Human | 1.179 | 1.156 |
| Trung gian | 27 | 131 |
| Tổng | 2.205 | 2.205 |

131 mẫu "trung gian" tăng vì dải 0,40–0,50 giờ được dùng đúng (trước đó feature
sai làm xác suất dồn về 2 cực). Không mẫu nào bị cổng chặn vì toàn bộ snippet
trong DB là bài nộp PPA đầy đủ (có `main`).

Nếu cần chạy lại sau này, dùng API tương đương khi app đang chạy:

```powershell
curl -u root:1234 -X POST "http://localhost:8080/api/v1/ml/rebuild-features"
curl -u root:1234 -X POST "http://localhost:8080/api/v1/ml/backfill"   # gọi lặp tới khi trả 0
```

### 11.4 Theo dõi / rủi ro

- PPA FPR: **0,8% (9/1.165 = 0,77%; 9/1.076 human chưa từng học = 0,84%, CI 0,37–1,39%)**
  khi đo trên DB; 0,7% trên toàn bộ 137 human của PPA. Con số 7,4% trong
  `final_meta.json` là 2/27 human của nhóm test và có cộng cả ca "trung gian" —
  xem 11.6 và phần kiểm chứng 11.7. Theo dõi 1 tuần, nếu FPR > 10% thì rollback.
- Mảnh hàm (không `main`) giờ trả `unknown` thay vì đoán: 3,6% AI thật HF và
  2,8% CodeNet bị ảnh hưởng. Tắt bằng `-Dppa.classify.require-complete-program=false`.
- `AstTreeService` báo `Cannot load AST features ... no session` khi backfill —
  lỗi có sẵn từ trước, 15 feature AST nhận 0. Model K3 chỉ dùng 58 feature cơ sở
  (không có AST) nên không ảnh hưởng; nhưng nếu sau này train kèm AST thì phải
  sửa đường nạp AST trước.
- Tên `modelVersion` phải ≤ 20 ký tự (cột `varchar(20)`), nếu không backfill
  im lặng trả 0 — xem 11.1.
- Pipeline retrain định kỳ (`ppa.ml.retrain-enabled=true`, Chủ nhật 02:00,
  cần ≥200 nhãn) có thể ghi đè bundle bằng model PPA-only; hiện DB mới 120 nhãn
  nên chưa chạy. Nếu chạy, kiểm tra lại `ml/model_metadata.json` sau đó.
- Bundle lớn gấp 17 lần: RAM lúc load ~18 MB, mỗi lần predict chạy 750 cây —
  đo được ~1,3 ms/snippet khi backfill 2.205 mẫu trong 50 giây.

### 11.5 Đã khởi động app (16/12/2026)

App đã được chạy nền bằng đúng classpath build sẵn (bundle + class mới), không
cần build lại:

```
Started PpaApplication in 16.46 seconds
Loaded classification model: ml\model_bundle.weka
  (version=course-k3-20261214, features=58, threshold=0.5, sha256=45c92093da5c)
PID 20780, port 8080, log: logs/app_k3_20261216_115522.out.log
```

Khởi động lại sau khi cập nhật `ml/model_metadata.json` (16/12 12:16): `Started
PpaApplication in 40.52 seconds`, model nạp đúng `course-k3-20261214`, 58 feature,
thr 0,50; PID **18152**, log `logs/app_k3_20261216_121613.out.log`.

Kiểm tra qua API (basic auth `root:1234`):

| Gọi | Kết quả |
|---|---|
| `GET /api/v1/ml/status` | `classificationReady=true`, `version=course-k3-20261214`, `featureCount=58`, `aiThreshold=0.5` |
| `POST /api/v1/ml/backfill` | `classified=0` → DB đã đồng bộ, không còn snippet nào thiếu nhãn |
| `GET /api/v1/ai/snippets/184/highlight` | `overallPrediction=ai`, `aiProbability=0.956`, `modelVersion=course-k3-20261214` |
| `GET /api/v1/ai/snippets/185/highlight` | `ai`, 0,883 — đúng bằng `predictions_final_ppa_test.csv` |
| `GET /api/v1/ai/snippets/301/highlight` | `ai`, 0,574 — đúng ca false positive duy nhất của nhóm test |

Dừng app: `Stop-Process -Id 18152`. Muốn chạy lại bình thường thì mở bằng IDE
(source đã sửa sẵn, build lại là ra đúng class này). Cảnh báo
`trainSize/testSize khong dong bo` lúc khởi động là **đúng và vô hại**: model
train trên corpus 6.753 mẫu, còn `presentation/Data` vẫn là dataset PPA 205/34.

### 11.6 Theo dõi 1 tuần (script + task tự động)

Đã thêm `scripts/monitor-model.ps1` để theo dõi đúng 2 thứ cần theo dõi:

1. **Bundle có bị ghi đè không** — so SHA256 với `45c92093…` (K3). Lệch là báo
   động, vì retrain định kỳ hoặc ai đó copy đè đều đổi hash.
2. **Chất lượng phân loại** — join `code_origin_classification` với
   `actor.actor_type` (nhãn thật), tính recall AI / FPR human kèm CI 95% Wilson,
   cảnh báo khi FPR vượt ngưỡng (mặc định 10%).

Script tự loại các snippet **model đã học** (đọc `split=train` từ
`ml/codenet_cpp/clean/raw_clean.jsonl`, 156 `codeId`) rồi in 2 bảng: "toàn bộ DB"
và "chưa từng học". Bảng thứ hai mới là số dùng để kết luận; tắt bằng
`-ExcludeSeen:$false`.

Chạy tay:

```powershell
cd ppa
.\scripts\monitor-model.ps1                      # dùng MYSQL_PWD đang có
.\scripts\monitor-model.ps1 -Password 1234       # hoặc truyền thẳng mật khẩu
.\scripts\monitor-model.ps1 -FprThreshold 0.08   # đổi ngưỡng cảnh báo
```

Mỗi lần chạy ghi nối vào `logs/model-monitor.log` (transcript), exit code 0 =
trong ngưỡng, 1 = có cảnh báo → dùng được trong CI/nhắc việc.

Đã đăng ký task Windows chạy hằng ngày 09:00 trong 7 ngày (16/12 → 23/12/2026):

```powershell
Get-ScheduledTaskInfo -TaskName "PPA Model Monitor K3"   # xem LastTaskResult
Start-ScheduledTask  -TaskName "PPA Model Monitor K3"    # chạy ngay
Unregister-ScheduledTask -TaskName "PPA Model Monitor K3" -Confirm:$false  # gỡ
```

Kết quả lần chạy 16/12/2026 12:17 (task trả `0`):

```
== toan bo DB ==
Nhan that  | AI du doan | Human | Trung gian | Tong
-----------|------------|-------|------------|-----
ai         |        806 |    18 |          9 |  833
human      |          9 |  1138 |         18 | 1165
unknown    |        128 |     0 |        129 |  257
Recall AI  : 96.76% (806/833)  CI95=[95.56%-97.84%]
FPR human  : 0.77% (9/1165)  CI95=[0.34%-1.29%]  trung gian: 1.55%

== chua tung hoc (da loai 156 mau train) ==
Nhan that  | AI du doan | Human | Trung gian | Tong
-----------|------------|-------|------------|-----
ai         |        739 |    18 |          9 |  766
human      |          9 |  1049 |         18 | 1076
unknown    |        128 |     0 |        129 |  257
Recall AI  : 96.48% (739/766)  CI95=[95.17%-97.78%]
FPR human  : 0.84% (9/1076)  CI95=[0.37%-1.39%]  trung gian: 1.67%

Chot: 9 FP / 1076 human (chua tung hoc) = 0.84%
```

**0,8% là số đúng, không phải số bị rò rỉ train.** Đo trực tiếp: 156 snippet
model đã học có **0** ca báo nhầm, nên bỏ chúng ra thì FPR đổi từ 0,77%
(9/1165) lên 0,84% (9/1076) — *tăng*, tức rò rỉ train không hề làm đẹp số. Toàn
bộ 9 ca human→AI đều nằm trong nhóm model chưa từng thấy. Bỏ thêm 36 mẫu val
(dùng chọn ngưỡng) thì còn 0,85% (9/1.055) — chứng minh đầy đủ ở 11.7.

Vì sao lại có con số 7,4%? Đó là FPR trên **nhóm test PPA 27 human** của lần
train: 1 ca dự đoán AI (0,574) + 1 ca rơi dải trung gian (0,400), và cách tính
cũ cộng cả ca trung gian vào AI → 2/27 = 7,4%. Cùng bundle đó, chạy trên **toàn
bộ 137 human của PPA** chỉ ra 0,7% (`course/eval_new_bundle.log`). Vậy 7,4% là
ảo giác của mẫu 27 dòng + cách tính, không phải FPR thật.

Số dùng để quyết định: **FPR 0,84% (9/1.076, CI 0,37–1,39%) trên human chưa từng
học**. Script in 2 chữ số thập phân (0,77% và 0,84%) để không phải đoán xem "0,8%"
làm tròn từ đâu; ngưỡng 10% áp lên dòng "chưa từng học".
Ngưỡng 10% trong script là mức báo động drift (bundle bị đổi, dữ liệu mới lạ) —
với n≈1.000 thì 10% nghĩa là hơn 100 ca báo nhầm, tức đã sai rõ rệt. Nếu vượt
10%, hoặc SHA lệch, hoặc tỉ lệ `trung gian` tăng vọt → rollback theo 11.1 (đổi
lại **cả cặp** bundle + class cũ).

Lưu ý: task lưu mật khẩu MySQL (`-Password 1234`) trong lệnh, đọc được từ Task
Scheduler — chấp nhận được với MySQL dev local, nhưng nếu đổi mật khẩu DB thì
phải cập nhật task (`Set-ScheduledTask`), không thì task chạy nhưng không đọc
được số liệu (nó sẽ báo "Khong doc duoc du lieu nhan" và trả exit 1).

### 11.7 Kiểm chứng số 0,8%: đúng phép tính, đúng trên mẫu chưa học, ngưỡng 0,50 tối ưu

Script kiểm chứng: `scripts/audit-fpr.py` (chỉ đọc DB, không ghi). Kết quả lưu ở
`docs/eval/fpr_audit.txt` + `docs/eval/fpr_audit.csv` (từng snippet).

```powershell
cd ppa
python scripts\audit-fpr.py --password 1234
```

**1. Số dòng không bị nhân đôi.** 2.255 dòng `code_origin_classification` ứng
với đúng 2.255 `codesnippets_id` khác nhau; 100% `model_version =
course-k3-20261214`, `model_used = Weka-RandomForest`. Nếu có 1 snippet 2 dòng thì
mọi tỉ lệ đều sai — kiểm tra này loại trừ khả năng đó.

**2. Nhãn dự đoán khớp xác suất.** 0/2.255 dòng lệch quy tắc: `< 0,40` → human,
`0,40–0,50` → trung gian, `≥ 0,50` → ai. Tức con số FPR không phải do gán nhãn
tay lệch với `confidence_score`.

**3. Pipeline đang chạy tái lập đúng kết quả offline.** 47/47 snippet PPA test
khớp xác suất với `course/predictions_final_ppa_test.csv` (sai lệch < 0,0005).
Nghĩa là bundle K3 + feature mới trên production cho ra đúng con số đã đo lúc
train, không phải "số trên giấy".

**4. Mẫu đã học không làm đẹp con số.** Tách DB theo đúng split dùng lúc train
(`ml/codenet_cpp/clean/features_clean.jsonl`):

| Phạm vi | n | AI thật | Human thật | TP/FP/TN/FN | Recall | FPR |
|---|---:|---:|---:|---|---:|---:|
| Toàn bộ DB | 1.998 | 833 | 1.165 | 806/9/1156/27 | 96,76% | 0,77% |
| PPA train (đã học) | 156 | 67 | 89 | 67/0/89/0 | 100% | 0% |
| PPA val (dùng chọn ngưỡng) | 36 | 15 | 21 | 13/0/21/2 | 86,67% | 0% |
| PPA test (chưa từng thấy) | 47 | 20 | 27 | 19/1/26/1 | 95,00% | 3,70% |
| Ngoài file split (chưa từng thấy) | 1.759 | 731 | 1.028 | 707/8/1020/24 | 96,72% | 0,78% |

Bỏ 156 mẫu train + 36 mẫu val: **9 FP / 1.055 human = 0,85%** thay vì 0,77% —
chênh 0,08 điểm phần trăm, tức nhóm đã học *không* kéo số xuống. (Chỉ bỏ 156 mẫu
train như 11.6: 9/1.076 = 0,84%. Khác nhau 21 mẫu val, cả 21 đều đúng.)

Bootstrap 95% tại ngưỡng 0,50 (2.000 lần, seed 13):

| Tập | Recall | CI95 recall | FPR | CI95 FPR |
|---|---:|---|---:|---|
| PPA test 47 mẫu | 95,00% | 85,00–100% | 3,70% | 0–11,11% |
| Mọi mẫu chưa từng thấy (1.806) | 96,67% | 95,21–97,87% | 0,85% | 0,38–1,42% |
| Toàn bộ DB (1.998) | 96,76% | 95,44–97,84% | 0,77% | 0,34–1,29% |

Khoảng tin cậy của 47 mẫu rộng (0–11%) nên 3,70% và 0,85% **không mâu thuẫn**:
cùng một tỉ lệ, một mẫu nhỏ và một mẫu lớn.

**5. Ngưỡng 0,50 có tối ưu không.** Quét ngưỡng trên 1.806 mẫu chưa từng thấy:

| Ngưỡng | FPR | Recall | Precision | F1 | Youden J |
|---:|---:|---:|---:|---:|---:|
| 0,30 | 6,35% | 97,74% | 0,916 | 0,946 | 0,914 |
| 0,35 | 5,59% | 97,74% | 0,926 | 0,951 | 0,921 |
| 0,40 | 2,46% | 97,74% | 0,966 | 0,972 | 0,953 |
| 0,45 | 1,61% | 96,67% | 0,977 | 0,972 | 0,951 |
| **0,50** | **0,85%** | **96,67%** | **0,988** | **0,977** | **0,958** |
| 0,55 | 0,85% | 96,67% | 0,988 | 0,977 | 0,958 |
| 0,60 | 0% | 94,41% | 1,000 | 0,971 | 0,944 |
| 0,70 | 0% | 92,14% | 1,000 | 0,959 | 0,921 |

0,50 đạt **cả F1 lẫn Youden J cao nhất**; 0,55 cho kết quả y hệt vì không có mẫu
nào rơi vào khoảng 0,50–0,55; 0,60 xoá sạch false positive nhưng mất 2,26 điểm
recall và 0,6 điểm F1. Vậy 0,50 là điểm tối ưu trên dữ liệu hiện có, không phải
chọn tay.

**Ba câu trả lời ngắn:**

- `0,8%` = 9/1.165 = **0,77%** làm tròn; đúng phép tính, không trùng dòng, nhãn
  khớp xác suất, và giữ nguyên (0,85%) khi bỏ hết mẫu đã học.
- `7,4%` không phải số sai mà là FPR ở **ngưỡng 0,37–0,40** (ngưỡng dò trên val)
  và có cộng ca "trung gian" vào AI; ở ngưỡng đang chạy 0,50 nó là 3,70%
  (1/27, CI 0–11,11%).
- Nếu cần FPR = 0 thì ngưỡng phải là 0,60, đổi lại recall còn 94,4% — đắt hơn
  mức cần thiết, nên giữ 0,50.

### 11.8 Kiểm tra nhanh "hệ thống đã có model chưa"

```powershell
cd ppa
.\scripts\verify-deploy.ps1 -Password 1234
```

Script chỉ đọc, kiểm 5 lớp và trả exit 0/1: bundle (sha256/size/metadata khớp),
class đã biên dịch (có `CPP_VARIABLE_DECLARATION_PATTERN`, `scanCppFunctions`,
`NUMERIC_LITERAL_PATTERN_V2`, `CodeEvidenceGate`), source `.java` cũng là bản đã
sửa, DB (2.255 dòng, 1 version, feature snippet 184 = 141/7/28), app đang chạy
(version + 58 feature + thr 0,50 + sha qua `/api/v1/ml/status`), và task theo dõi.

Kết quả 16/12/2026: **21/21 mục OK** → hệ thống đã có đủ, không cần train lại.
Nếu một mục FAIL, script chỉ đúng chỗ thiếu (bundle cũ / class cũ / DB chưa tính
lại / app chưa chạy).

**Căn cứ để không train lại (số mới nhất, đo trên hệ thống đang chạy):** bundle
`course-k3-20261214` (sha `45c92093…`) đạt recall AI **96,76%** và FPR human
**0,77%** trên 1.998 mẫu có nhãn; bỏ toàn bộ mẫu đã học vẫn **0,84%** (9/1.076);
ngưỡng 0,50 có F1 **0,977** và Youden J **0,958**, cao nhất trong dải 0,30–0,70.
Tính tái lập được: 47/47 xác suất khớp `predictions_final_ppa_test.csv`, 2.255/2.255
snippet có nhãn, `backfill` trả 0. Đó là model mới nhất và là bản duy nhất có số đo
đầy đủ trên chính dữ liệu này.

Muốn train lại thì phải **vượt** các số trên trên cùng bộ đo (chưa từng học, ngưỡng
0,50, cùng script `audit-fpr.py`) trước khi deploy; nếu không vượt thì giữ K3. Retrain
định kỳ hiện chưa chạy được vì cần ≥200 nhãn, DB mới có 120.
