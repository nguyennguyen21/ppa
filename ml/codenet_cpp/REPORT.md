# Báo cáo: lấy C/C++ từ Project_CodeNet, sửa lỗi đặc trưng và train trong hệ thống PPA

Ngày chạy: 2026-12-13 · Dữ liệu CodeNet: `C:\Users\khain\OneDrive\Desktop\Data_code_url_internet\ibm-project-codenet\data`
Hệ thống: `C:\Users\khain\OneDrive\Desktop\ppa_Overview\ppa`

> **Lưu ý (2026-12-13):** các số E0–E3 trong báo cáo này dùng **split cũ chia theo assignment**, nơi 21/34 mẫu test có bản gần trùng trong train. Chúng chỉ còn giá trị lịch sử. Bộ số sạch (chia theo sinh viên ∪ skeleton) và dữ liệu AI thật nằm ở [`clean/README.md`](clean/README.md).

## 1. Kết luận ngắn

1. Đã lấy **1.500 mẫu C/C++ sạch** từ CodeNet (sau khi lọc ngôn ngữ, khử trùng lặp, khử near-dup, quarantine) và **239 mẫu PPA** có raw code từ MySQL.
2. Đã tìm và **sửa 9 lỗi logic thật** trong `FeatureMetricsCalculationService` (C/C++), không xóa code nào; chỉ thêm pattern/hàm mới và sửa biểu thức sai.
3. Đã train bằng **đúng cấu hình Weka của hệ thống** (RF 500 cây seed 42 + 250 cây seed 7, trung bình xác suất, ngưỡng 0.50 / vùng chưa chắc chắn 0.40).
4. Giám sát trong lúc train đã **loại 119 mẫu CodeNet ngay từ tiền lọc** và **7 mẫu PPA** bị mô hình phản đối mạnh (chi tiết ở §6). Bản thân bộ giám sát cũng có 2 lỗi logic đã được sửa (§5).
5. Trên tập test PPA 34 mẫu: feature sửa xong **không làm tăng điểm** (E1 thấp hơn E0 ~1 mẫu), còn **thêm CodeNet thì tăng rõ** (strict accuracy 0.765 → 0.882, coverage 0.79 → 1.00, AUC 0.979 → 0.997). Nhưng test chỉ 34 mẫu và nhãn dính theo assignment, nên **chưa đủ cơ sở để deploy** (§7).
6. **Không ghi đè model production** (`ppa/ml/model_bundle.weka`). Model ứng viên nằm ở `ppa/ml/codenet_cpp/out/model_bundle_codenet_cpp.weka`.

## 2. Dữ liệu đã lấy từ CodeNet

Quy trình: `extract_codenet_cpp.py` → mẫu hoá parquet → lọc C/C++ → khử exact dup → khử near-dup (skeleton hash) → quarantine tiền lọc → giữ 1.500 mẫu.

| Bước | Số mẫu | Ghi chú |
|---|---:|---|
| Dòng parquet đã đọc | 50.429 | `Source/Date/Text/Token_count` |
| Bị loại: không phải C/C++ | 1.522 | heuristic theo cú pháp C/C++ |
| Bị loại: lỗi encoding | 21 | |
| Bị loại: không nhận diện được kiểu dữ liệu | 10 | |
| Bị loại: trùng lặp tuyệt đối | 21 | hash sau khi chuẩn hoá whitespace |
| Bị loại: gần trùng lặp | 905 | skeleton (bỏ tên biến/hàm/số) |
| **Giữ lại** | **1.500** | chia 1.221 train / 279 test theo hash của nhóm skeleton |
| Quarantine tiền lọc | 119 | 40 `hardcoded_output_suspect`, 79 `unbalanced_braces` |

Phân bố năm của 1.500 mẫu: 2020: 711, 2019: 455, 2018: 171, 2017: 99, 2016: 42, 2015: 20, 2014: 2.

Đặc điểm phân bố (1500 mẫu CodeNet vs 239 PPA, feature mới):

| Đặc trưng | CodeNet (median) | PPA (median) |
|---|---:|---:|
| lineCount | 33 | 134 |
| functionCountFeat | 1 | 7 |
| variableCountFeat | 6 | 23 |
| commentRatio | 0.00 | 0.08 |

→ CodeNet là code thi đấu (ngắn, ít comment, ít hàm), PPA là bài tập lớn (dài, nhiều hàm). Đây là **lệch phân bố thật**, không phải lỗi feature.

## 3. Các lỗi logic đặc trưng đã sửa

File: `application/src/main/java/makko/dev/application/service/snippet/analysis/FeatureMetricsCalculationService.java`

| # | Vị trí | Trước | Sau | Ảnh hưởng đo được trên 239 mẫu PPA |
|---|---|---|---|---|
| 1 | `lineCount` (dòng 138, 207) | `lineCount = nonWhitespaceLines` (dòng 207 cũ) | `lineCount = totalLines`, bỏ dòng rỗng "ảo" do `\n` cuối file | `lineCount` 121,4 → 130,2; hết trùng nghĩa với `nonWhitespaceLines` |
| 2 | `FUNCTION_PATTERN` + hàm quét mới `scanCppFunctions` (dòng 735) | regex chỉ nhận kiểu trả về cố định → `main()`, `ll f()`, `node* f()`, `vector<int> f()`, constructor, `template<>` đều **không** được đếm | quét theo dòng: tách tên hàm, kiểm tra prefix là "kiểu + tên", loại call/`if/for/while`, loại khởi tạo container | `functionCountFeat` 4,99 → 6,00 (+190/239 mẫu đổi) |
| 3 | Khai báo biến (dòng 59–70, 544–593) | pattern cũ bỏ sót `vector<int> a`, `map<string,int> cnt`, `long long x`, `unsigned long long y`, `Node* p`, khai báo nhiều biến `int a, b, c` | thêm `CPP_VARIABLE_DECLARATION_PATTERN`, `CPP_POINTER_DECLARATION_PATTERN`, `CPP_TEMPLATE_INIT_PATTERN`, `collectCommaDeclarators`; phân biệt `vector<int> a(10)` (biến) với `vector<int> f(int n)` (hàm) | `variableCountFeat` 14,18 → 23,01 (+221/239 mẫu đổi) |
| 4 | Nhận diện identifier (dòng 539–577, 869) | `isKeyword(name, null)` → `std`, `cout`, `vector`, `string` bị tính là identifier | `isKeyword(name, language)` + tập `CPP_TYPE_WORDS` | `uniqueIdentifierCount` 56,98 → 41,34; `identifierDensity` 0,482 → 0,314 |
| 5 | Số literal (dòng 79, 335) | `\d+(\.\d+)?` → `1e9`, `0x1F`, `2LL` bị cắt sai, `magicNumberRatio` sai | `NUMERIC_LITERAL_PATTERN_V2` (hex, số mũ, hậu tố `u/l/f`); giữ nguyên `NUMERIC_LITERAL_PATTERN` cũ | `magicNumberRatio` đổi ở các mẫu có `1e9`, `1LL`, `0x…` |
| 6 | Comment cuối dòng (dòng 186–191) | comment sau code (`int n; // doc n`) không được cộng vào `commentLines` | `indexOfInlineComment` + cộng vào `commentLines` và `inlineCommentLines` | `commentCountFeat`, `commentRatio`, `hasAnyComment`, `commentDensity`, `commentPerFunction` đổi ở 205/239 mẫu |
| 7 | `STRING_OR_COMMENT_PATTERN` (dòng 94) | `//[^\n]*` đứng trước string → chuỗi `"http://..."` bị cắt mất phần sau | đưa string literal lên trước, comment sau | comment/string tính đúng, không ăn nhầm code |
| 8 | Hàm dài (dòng 825) | `estimateFunctionLengths` chỉ dựa vào regex hàm cũ | `estimateCppFunctionLengths` đếm dòng theo cặp ngoặc thật | `functionLengthAvg` 15,53 → 15,76; `functionLengthStdDev` 7,60 → 7,32 |
| 9 | `parameterCount` (dòng 814) | đếm tham số chỉ trên các hàm regex cũ nhận ra | `countCppParameters` đếm dấu phẩy mức ngoài cùng trên hàm đã quét | `parameterCount` 8,18 → 9,38 (+215/239 mẫu) |

Tổng cộng **36/78 đặc trưng** đổi giá trị trên PPA; 54 đặc trưng được dùng để train, 4 đặc trưng vẫn zero-variance trên train PPA (`interpolatedStringCount`, `noBlankLines`, `inlineCommentRatio`, `docCommentRatio`) — giống hệt trước khi sửa.

Kiểm chứng bằng 7 đoạn C/C++ viết tay (main không kiểu trả về, `ll f`, `vector/map`, call không phải hàm, comment cuối dòng, template, `Node*`): cả 7 cho số hàm/biến/tham số đúng, không đếm call thành hàm.

**Không xóa gì**: pattern cũ, method cũ vẫn còn; method mới là overload `(String, String)`; chỉ pattern số học mới được đặt tên `_V2`. Comment tiếng Việt trong file vốn đã bị mojibake từ trước (không phải do lần sửa này).

## 4. Sửa tài liệu sai

`Data_Card.md` ghi "RF 300 cây seed 42 + 150 cây seed 7", trong khi `WekaClassificationService` dùng **500 + 250**. Đã sửa 2 chỗ (dòng 23, 84) thành 500/250; không đổi nội dung nào khác.

## 5. Lỗi trong công cụ giám sát đã sửa

`ml/codenet_cpp/TrainMonitor.java` (công cụ offline, không phải code production):

1. **AUC bị đảo**: sắp xếp giảm dần nhưng vẫn dùng công thức Mann–Whitney ⇒ trả về `1 − AUC` (E0 từng báo 0.0208). Đã sửa sắp xếp tăng dần.
2. **Chia fold OOF sai với PPA**: PPA có 4 assignment và **nhãn hằng theo assignment**; giữ nguyên một assignment ra khỏi train làm mất sạch một lớp ⇒ 84 mẫu human bị chấm oan là "model disagrees". Đã thêm kiểm tra "mỗi fold còn đủ 2 lớp trong phần train"; nếu không, chuyển sang stratified 5-fold theo nhãn (đúng như `Data_Card.md` §6 đã ghi nhận cho hệ thống) và ghi `oofStrategy` vào `metrics.json`.

Sau khi sửa: `oofStrategy = stratified-by-label`, số mẫu bị quarantine giảm từ 84 (chấm oan) xuống 7 (đúng nghi vấn).

## 6. Giám sát và loại mẫu sai

### 6.1 Tiền lọc CodeNet (119 mẫu, không đưa vào train)
- 40 `hardcoded_output_suspect`: code chỉ in ra đáp án/kết quả cứng, không có logic.
- 79 `unbalanced_braces`: ngoặc không cân bằng sau khi bỏ comment/string (code bị cắt hoặc hỏng).

### 6.2 Quarantine bằng OOF trong lúc train (7 mẫu PPA)

| ID | Nhãn | p(AI) OOF | Nhận xét |
|---|---|---:|---|
| ppa-190 | AI | 0.20 | merge/stable_sort, có header tên–MSSV như bài nộp sinh viên |
| ppa-202 | AI | 0.20 | |
| ppa-212 | AI | 0.197 | |
| ppa-230 | AI | 0.10 | |
| ppa-233 | AI | 0.197 | |
| ppa-252 | AI | 0.07 | merge sort viết tay, comment giải thích từng bước |
| ppa-259 | AI | 0.117 | |

Đây là các mẫu nhãn AI nhưng văn phong/feature giống người rất mạnh. Ba mẫu đã mở ra xem: đều là code kiểu bài nộp sinh viên (có `// Ho va ten`, `MSSV`, `Lop`). Hai khả năng: (a) nhãn AI được gán theo **cả assignment** nên bị lan sang bài người, hoặc (b) AI sinh code bắt chước đúng khuôn bài nộp. Dù nguyên nhân nào, **nhãn ở cấp assignment là điểm yếu chí mạng** của bộ PPA (xem §7).

- CodeNet: 0 mẫu bị quarantine ở bước OOF (không có mẫu `all_zero_features`, không có mẫu `no_function_detected`, không mẫu nào bị chấm ≥ 0.90).
- Không xóa mẫu khỏi file: mọi mẫu bị loại vẫn nằm trong `out/quarantine.json`, `out/codenet_cpp_quarantine.jsonl`, `out/oof_e2_train.csv`.

## 7. Kết quả train (test PPA 34 mẫu: 17 AI / 17 human)

| Thí nghiệm | Train | Features | Strict acc | Coverage | Precision AI | Recall AI | F1 AI | FPR | Recall human | AUC |
|---|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|
| E0 — feature cũ (snapshot `data.json`) | 205 PPA | 54 | 0.765 | 0.794 | 1.000 | 0.647 | 0.786 | 0.000 | 0.882 | 0.979 |
| E1 — feature đã sửa | 205 PPA | 54 | 0.706 | 0.735 | 1.000 | 0.647 | 0.786 | 0.000 | 0.765 | 0.945 |
| E2 — E1 + 1.221 CodeNet | 1.426 (85 AI / 1.341 human) | 57 | 0.882 | 1.000 | 1.000 | 0.765 | 0.867 | 0.000 | 1.000 | 0.997 |
| E3 — E2 sau quarantine 7 mẫu | 1.419 | 57 | 0.882 | 1.000 | 1.000 | 0.765 | 0.867 | 0.000 | 1.000 | 0.997 |

- `strictAcc` tính trên cả 34 mẫu (mẫu "chưa chắc chắn" bị tính là sai); `accuracy` bỏ các mẫu chưa chắc chắn.
- Trên tập test CodeNet 279 mẫu (tất cả nhãn human): E2/E3 đoán human 279/279, FPR = 0. Chỉ số này **không chứng minh được gì về khả năng bắt AI** vì CodeNet không có mẫu AI.
- Bản thân E1 không tốt hơn E0 trên 34 mẫu (chênh 1–2 mẫu ≈ 3–6 điểm): với test nhỏ như vậy, không thể kết luận feature mới "tệ hơn"; điều chắc chắn là feature mới **đúng nghĩa hơn** (đếm đúng hàm/biến/comment/dòng).
- E3 trùng kết quả E2: bỏ 7 mẫu nghi vấn không đổi dự đoán nào trên test.

## 8. Giới hạn và khuyến nghị

**Không nên deploy model này**, vì:

1. **Nhãn PPA dính theo assignment**: 4 assignment, mỗi assignment một nhãn; test là 2 assignment. Mọi metric ở trên đo "phong cách của 2 assignment", không đo "code AI vs người" nói chung.
2. **Test chỉ 34 mẫu**: một mẫu = 3 điểm phần trăm. Không đủ để chọn model.
3. **CodeNet toàn nhãn human**: chỉ dùng được như "prior" về code người, không bổ sung tín hiệu AI; trọng số 85 AI : 1.341 human (1:16) là mất cân bằng mạnh.
4. **Lệch phân bố**: CodeNet median 33 dòng, PPA 134 dòng; đặc trưng độ dài bị loại khỏi model nên rủi ro thấp hơn, nhưng vẫn nên kiểm tra riêng trên code ngắn.
5. **Feature mới khác dữ liệu metric cũ trong DB**: nếu deploy code mới, `metric` đã lưu của snippet cũ sẽ lệch với feature tính lại → phải chạy `SnippetMetricsBackfillService` (hoặc chấp nhận lệch) trước khi bật model. Chưa chạy vì thao tác này ghi vào DB production.
6. **Không chạy được test JUnit/Gradle** trong môi trường này (không có `java`/`gradle` trong PATH, không Docker). Đã bù bằng: biên dịch `javac` với classpath thật của boot jar, 7 ca kiểm thử C/C++ viết tay, so sánh 78 feature Python trước/sau (chỉ các đặc trưng comment/lineCount đổi, đúng như thiết kế), và chạy toàn bộ 239 + 1.619 mẫu không lỗi.

**Đề xuất bước tiếp theo**:
- Gán nhãn ở **cấp snippet** (không phải assignment) cho PPA, hoặc ít nhất tách assignment theo từng đoạn code, trước khi tin bất kỳ con số nào.
- Lấy thêm code AI thật (không phải AI viết lại bài nộp) để cân bằng lớp.
- Nếu muốn dùng CodeNet: dùng làm pretrain/khởi tạo đặc trưng hoặc kiểm tra FPR trên code ngắn, đừng kỳ vọng tăng recall AI.
- Sau khi backfill, so sánh E1 với model đang chạy trên cùng một tập test **cấp snippet** trước khi thay.

## 9. Tệp kết quả

Tất cả trong `ppa/ml/codenet_cpp/out/`:

| Tệp | Nội dung |
|---|---|
| `metrics.json` | metric E0–E3, cấu hình, `oofStrategy`, số mẫu quarantine |
| `quarantine.json` | 7 mẫu bị loại + lý do + p(AI) |
| `oof_e2_train.csv` | p(AI) out-of-fold của 1.426 mẫu train |
| `predictions_e3_ppa_test.csv`, `predictions_e3_codenet_test.csv` | dự đoán chi tiết |
| `model_bundle_codenet_cpp.weka` | model ứng viên (không ghi đè model production) |
| `ppa_features_old.jsonl`, `ppa_features_new.jsonl` | 78 feature PPA trước/sau khi sửa |
| `codenet_features_old.jsonl`, `codenet_features_new.jsonl` | 78 feature CodeNet trước/sau khi sửa |
| `codenet_cpp_raw.jsonl`, `ppa_raw.jsonl` | raw code + split + hash/skeleton |
| `codenet_cpp_quarantine.jsonl` | 119 mẫu bị quarantine tiền lọc |
| `summary_prep.json` | phễu lọc dữ liệu |

## 10. Cách tái lập

```powershell
# 1) Lấy dữ liệu (MySQL local port 3306 + parquet CodeNet)
python ppa\ml\codenet_cpp\extract_codenet_cpp.py --limit 60000 --keep 1500

# 2) Feature cũ của PPA (từ data.json) và feature mới (bằng mã nguồn hệ thống)
python ppa\ml\codenet_cpp\build_ppa_old_features.py
java -Xss16m -cp "<classpath>" FeatureDump out\ppa_raw.jsonl out\ppa_features_new.jsonl
java -Xss16m -cp "<classpath>" FeatureDump out\codenet_cpp_raw.jsonl out\codenet_features_new.jsonl

# 3) Train + giám sát
java -Xmx4g -Xss16m -cp "<classpath>" TrainMonitor ppa\ml\codenet_cpp
```

`<classpath>` = `%TEMP%\opencode\newclasses` (class đã sửa) + `application|domain|common|infrastructure\build\classes\java\main` + `%TEMP%\opencode\ppa_libs\*` (193 jar trích từ `presentation/build/libs/presentation-0.0.1-SNAPSHOT.jar`, gồm `weka-stable-3.8.6`). JDK dùng: `C:\Users\khain\.jdks\openjdk-25.0.2`.
