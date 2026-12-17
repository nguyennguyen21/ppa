# Audit dữ liệu train của PPA + thử nghiệm leetcode-codegen-cpp

Ngày: 2026-12-13 · Phạm vi: toàn bộ nguồn dữ liệu đang/ có thể dùng để train bộ nhận diện AI của PPA, và thử nghiệm thêm dataset `leetcode-codegen-cpp`.

> **Cập nhật 2026-12-13:** 5 khuyến nghị ở §6 đã được thực hiện. Bộ chia sạch, kiểm chứng nhãn cấp file, dữ liệu AI thật (ChatGPT-4/3.5) và số liệu đo lại nằm ở [`clean/README.md`](clean/README.md). Các số trong tài liệu này là **baseline trước khi sửa** (split cũ bị rò ri) — chỉ dùng để đối chiếu, không dùng để so sánh model.

## 1. Kết luận ngắn

1. Bộ train hiện tại **không ổn và không phủ hết trường hợp**: chỉ có **239 file C++ duy nhất** (205 train / 34 test), tất cả là bài nộp sinh viên có `#include` + `main`, nhãn gán theo actor/assignment, không có Python/Java, không có code dạng snippet/`class Solution`.
2. **Test set bị rò rỉ**: 21/34 mẫu test có bản gần trùng trong train (17/17 mẫu human + 4/17 mẫu AI). Cùng một sinh viên nộp 2 bản chỉ khác khoảng trắng/tên biến. Vì vậy mọi con số accuracy 0,88–0,96 đã báo cáo **là con số lạc quan**, không phải khả năng tổng quát hoá.
3. Database có 2.205 dòng nhưng chỉ **289 mã nguồn duy nhất** (239 có nhãn + 50 unknown). Bốn "assignment" lớn (444 dòng mỗi cái) thực chất là **cùng một lô 239 file được import lặp 4 lần**.
4. **leetcode-codegen-cpp không làm tăng nhận diện AI.** Toàn bộ 4.025 dòng là code người (doocs/leetcode), chỉ có lớp human. Thêm vào train:
   - recall AI trên test PPA giảm 0,765 → **0,412** ở ngưỡng 0,5 (AUC vẫn ~1,0 ⇒ lệch calibration);
   - FPR trên chính code LeetCode giảm 0,8% → 0% (nhưng CodeNet đã làm được việc này rồi);
   - không cải thiện khả năng phân biệt AI với code người *khác nguồn* (CodeNet): AUC 1,000 → 0,9996.
5. Điều thực sự làm giảm báo nhầm là **thêm code người đa dạng** (CodeNet): FPR 80% → 0,8% trên code LeetCode. Nút thắt của việc tăng nhận diện AI là **thiếu mẫu AI**, không phải thiếu mẫu người.

## 2. Kiểm kê nguồn dữ liệu

| Nguồn | Số mẫu | Nhãn | Vai trò |
|---|---:|---|---|
| MySQL `code_snippets` | 2.205 dòng / **289 digest duy nhất** / 12 assignment_id | `actor_type`: 102 ai, 137 human, 50 unknown (theo digest) | nguồn gốc của mọi thứ |
| `presentation/Data/data.json` | 239 file C++ duy nhất | 102 AI / 137 human (theo actor) | dataset chính thức |
| `train.json` / `test.json` | 205 / 34 | 85 AI / 120 human; 17 / 17 | dùng để train/test |
| `ml/codenet_cpp/out/codenet_cpp_raw.jsonl` | 1.500 CodeNet (1.221/279) | tất cả human | human prior (thử nghiệm) |
| `ml/codenet_cpp/out/leetcode_raw.jsonl` | 3.744 LeetCode (3.015/729) | tất cả human | human negative (thử nghiệm này) |
| `code_origin_classification` | 2.205 dòng | `predicted_origin` | **là dự đoán của model, không phải nhãn** |

Ghi chú: view `v_human_vs_ai_by_language` đếm theo `actor_type`, không phải theo nhãn đã kiểm chứng.

## 3. Độ phủ dữ liệu

| Tập | n | có `#include` | có `main()` | `class Solution` | có comment | dòng (median / p10–p90) |
|---|---:|---:|---:|---:|---:|---|
| PPA | 239 | 100% | 100% | 0% | 95% | 135 / 63–194 |
| CodeNet | 1.500 | 100% | 100% | 0% | 34% | 34 / 15–88 |
| LeetCode | 3.744 | 0,3% | 0% | 96% | 12% | 22 / 12–43 |

Không có trong bất kỳ tập nào: Python, Java, JavaScript; snippet ngắn < 120 ký tự; code thư viện/framework; code không có hàm; file > 8.000 ký tự (LeetCode) hoặc > 40.000 (CodeNet).

→ Nếu sản phẩm chỉ chấm bài nộp C++ có `main`, độ phủ tạm đủ về *hình thức*, nhưng vẫn thiếu đa dạng về *cách viết* (chỉ 1 lô bài tập, 1 kiểu comment header sinh viên).

## 4. Vấn đề dữ liệu phát hiện được

### 4.1 Rò rỉ train/test (nghiêm trọng nhất)
`check_ppa_leakage.py` (skeleton = bỏ comment/string/số/tên, bỏ whitespace):

- 239 mẫu → chỉ **103 skeleton duy nhất**; 75 nhóm có ≥ 2 mẫu; nhóm lớn nhất 7 mẫu.
- **21/34 mẫu test** có bản gần trùng trong train: **17/17 human + 4/17 AI**.
- Ví dụ: `ppa-269` (test) và `ppa-286` (train) cùng header `BuiGiaNhung – MSSV 20210106`, similarity 0,82; `ppa-270`/`ppa-297` cùng `DangHoangPhong`; `ppa-278`/`ppa-366` cùng `NguyenNgocYen`.
- Sau khi bỏ 21 mẫu rò rỉ, test chỉ còn **13 mẫu, toàn bộ là AI** → không còn mẫu human nào để đo FPR.

Nguyên nhân: 4 nhóm bài tập của PPA không phải 4 bài khác nhau, mà là 4 cách chia của **cùng một lô 239 file** (xem §4.2). Chia theo assignment không ngăn được rò rỉ.

Hệ quả: model đang chạy (`ml/model_metadata.json`, version `20261128185037`) báo `testAccuracy = 0,794`, `testAuc = 0,986` trên chính bộ test 34 mẫu này — các số đó cũng bị thổi phồng bởi cùng kiểu rò rỉ, không nên trích dẫn như bằng chứng tổng quát hoá.

### 4.2 Database bị nhân bản
- 2.205 dòng, 289 digest duy nhất → trung bình 7,6 bản/digest.
- 4 assignment (`…8565384`, `…463985`, `…888676`, `…319584`) mỗi cái 444 dòng nhưng **chỉ 239 digest**, tức cùng một lô được import 4 lần.
- 4 assignment nhỏ (120/85/17/17) chính là 239 file đó chia theo nhãn.
- 4 assignment × 50 + 7 = 207 dòng `unknown`, chưa dùng.
- Nếu ai đó train trực tiếp từ `code_snippets` mà không dedupe theo digest + skeleton, model sẽ học thuộc lòng và test sẽ nhiễm.

### 4.3 Nhãn yếu
- Nhãn lấy từ `actor.actor_type` (do người import khai báo theo tên file), gán cho cả assignment.
- Không có kiểm chứng từng file: 7 mẫu nhãn AI bị model chấm p(AI) < 0,25 và khi mở ra đều là code kiểu sinh viên có header tên/MSSV (xem `REPORT.md` §6.2).
- Không có mẫu AI của nhiều model/phiên bản khác nhau; 85 mẫu AI train là quá ít so với 1.341 human khi thêm CodeNet (1:16) và 4.356 human khi thêm LeetCode (1:51).

## 5. Thử nghiệm thêm leetcode-codegen-cpp

### 5.1 Dữ liệu
- 4.025 dòng → giữ **3.744** sau lọc (239 quá ngắn, 28 trùng tuyệt đối, 11 gần trùng, 2 lệch ngoặc, 1 không có hàm).
- 3.015 train / 729 test, chia theo slug (cùng problem không nằm 2 phía).
- Bản chất: lời giải **của người** trích từ `doocs/leetcode` (README ghi rõ, chưa kiểm chứng bằng compiler), dạng `class Solution`, không `main`, không `#include`, ít comment.
- Vì vậy toàn bộ là nhãn **human**, không có mẫu AI nào.

### 5.2 Kết quả (cùng cấu hình Weka 500+250 cây, threshold 0,5)

Test PPA 34 mẫu (có rò rỉ):

| Thí nghiệm | Train | Recall AI | F1 AI | Coverage | AUC |
|---|---:|---:|---:|---:|---:|
| E2 PPA + CodeNet | 1.426 | 0,765 | 0,867 | 1,000 | 0,997 |
| E4a E2 + 1.000 LeetCode | 2.426 | **0,412** | 0,583 | 0,824 | 1,000 |
| E4b E2 + 3.015 LeetCode | 4.441 | **0,412** | 0,583 | 0,824 | 0,993 |
| E5 PPA + LeetCode (không CodeNet) | 3.220 | 0,118 | 0,211 | 0,706 | 0,988 |
| E6 chỉ PPA | 205 | 0,647 | 0,786 | 0,735 | 0,945 |

Khả năng tách AI khỏi code người *khác nguồn* (17 mẫu AI PPA test):

| Thí nghiệm | AUC vs LeetCode human | AUC vs CodeNet human | Recall @ FPR 1% (LeetCode) | Recall @ FPR 1% (CodeNet) | FPR LeetCode @0,5 | FPR CodeNet @0,5 |
|---|---:|---:|---:|---:|---:|---:|
| E2 | 0,949 | 1,000 | 0,765 | 1,000 | 0,8% | 0% |
| E4a | **1,000** | 0,9998 | **1,000** | 1,000 | 0% | 0% |
| E4b | 1,000 | 0,9996 | 1,000 | 0,941 | 0% | 0% |
| E5 | 1,000 | 0,932 | 1,000 | 0,118 | 0% | 1,1% |
| E6 | 0,512 | 0,638 | 0,118 | 0,059 | **80%** | **52%** |

### 5.3 Đọc kết quả

- Thêm LeetCode **không thêm tín hiệu AI** (dataset toàn human). Nó chỉ kéo ranh giới về phía "human", nên ở ngưỡng 0,5 model bỏ sót gần một nửa số AI (recall 0,765 → 0,412) và tăng số "chưa chắc chắn" từ 0 lên 6.
- AUC trên test PPA vẫn ~1,0 ⇒ **xếp hạng không tệ đi, chỉ calibration lệch**. Muốn dùng phải hiệu chỉnh lại threshold trên tập validation; hiện hệ thống không có validation (0 mẫu) nên không hiệu chỉnh được.
- Cải thiện duy nhất là FPR trên chính kiểu code LeetCode (0,8% → 0%). Nhưng E2 (CodeNet) đã đạt 0,8% và 0% trên CodeNet; lợi ích biên rất nhỏ.
- E5 cho thấy nếu bỏ CodeNet mà chỉ thêm LeetCode thì mô hình học "LeetCode = human" nhưng vẫn báo nhầm 1,1% CodeNet và recall AI trên CodeNet chỉ 0,118 ⇒ **không thay thế được dữ liệu người đa dạng**.
- E6 cho thấy vấn đề thật của bộ dữ liệu hiện tại: model PPA-only báo **80% code LeetCode là AI** và **52% code CodeNet là AI** — false positive cực cao với mọi code người không giống bài nộp sinh viên. Đây là lý do quan trọng nhất để giữ CodeNet.

## 6. Khuyến nghị (theo thứ tự ưu tiên)

1. **Sửa rò rỉ test trước mọi việc khác**: dedupe theo skeleton trên toàn bộ 239 mẫu rồi mới chia train/test; giữ cùng một sinh viên/bài ở một phía. Không sửa thì mọi so sánh model đều vô nghĩa. → **Đã làm**: 69 nhóm (sinh viên ∪ skeleton), 0 rò ri; xem `clean/README.md` §2.
2. **Sửa nhãn**: nhãn theo từng file, có kiểm chứng; bỏ nhãn suy ra từ tên file nếu không chắc. Gộp bản trùng theo digest, không train từ 2.205 dòng thô. → **Đã làm**: `clean/label_audit.csv`; 2.205 dòng → 289 digest → 239 mẫu; phát hiện 102/102 file "AI" là bản viết lại của file human cùng sinh viên (giống 0,918–1,000).
3. **Tăng mẫu AI** (nút thắt thật): 85 mẫu AI là quá ít. Cần AI viết nhiều kiểu bài/ngôn ngữ, hoặc dùng nhiều model sinh code, kèm nhãn file-level. → **Đã làm**: thêm 1.065 mẫu AI thật (ChatGPT-4 772, ChatGPT-3.5 293) trên 790 bài, từ `HumanVsAI_CodeDataset.csv`; chia theo `problem_id`.
4. **Giữ CodeNet như nguồn human đa dạng** (đã chứng minh giảm FPR 80% → 0,8%). Có thể thêm LeetCode **chỉ khi** sản phẩm thật sự chấm snippet dạng `class Solution`; khi đó phải hiệu chỉnh threshold trên validation và đo lại recall. → **Đã làm**: E2/E5/E7 giữ CodeNet (FPR LeetCode 17,3% → 0,7%); E6/E7 thêm LeetCode + ngưỡng chọn trên val (LeetCode FPR 32,5% → 0%, PPA recall 0,90).
5. **Mở rộng ngôn ngữ/hình thức** nếu sản phẩm hỗ trợ: Python/Java, snippet ngắn, code có/không comment. → **Chưa làm** (dữ liệu hiện có vẫn chỉ C++; xem `clean/README.md` §9).
6. **Không dùng `code_origin_classification.predicted_origin` làm nhãn train** (đó là đầu ra của chính model, sẽ tự củng cố lỗi).

## 7. Tệp sinh ra

| Tệp | Nội dung |
|---|---|
| `out/leetcode_raw.jsonl` | 3.744 mẫu LeetCode (code + slug + algorithm + split) |
| `out/leetcode_features_new.jsonl` | 78 feature cho 3.744 mẫu |
| `out/summary_leetcode.json` | phễu lọc LeetCode |
| `out/metrics_leetcode.csv` | E2/E4a/E4b/E5/E6 trên PPA test, PPA test sạch, LeetCode test, CodeNet test |
| `out/metrics_leetcode_generalization.csv` | AUC/recall@FPR cho cặp AI–human khác nguồn |
| `out/ppa_leakage.json`, `out/ppa_test_leaked_ids.txt` | 21 mẫu test bị rò rỉ |
| `extract_leetcode.py`, `check_ppa_leakage.py`, `LeetcodeTrain.java`, `LeetcodeGeneralization.java` | script tái lập |

Chạy lại:

```powershell
python ppa\ml\codenet_cpp\extract_leetcode.py
python ppa\ml\codenet_cpp\check_ppa_leakage.py
java -Xss16m -cp "<classpath>" FeatureDump out\leetcode_raw.jsonl out\leetcode_features_new.jsonl
java -Xmx6g -Xss16m -cp "<classpath>" LeetcodeTrain ppa\ml\codenet_cpp
java -Xmx6g -Xss16m -cp "<classpath>" LeetcodeGeneralization ppa\ml\codenet_cpp
```
