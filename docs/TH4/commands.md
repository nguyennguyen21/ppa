# Lệnh kiểm tra & chụp hình minh chứng (TH4)

Tài liệu này chỉ chứa lệnh **copy-paste được** để kiểm tra đúng các chức năng đang có trong hệ thống PPA.
Các lệnh chỉ đọc (GET) không thay đổi dữ liệu; các lệnh POST (upload, tính tương đồng, phát hiện đạo văn, ML) là thao tác kiểm tra có chủ đích và có thể ghi dữ liệu mới.

## 0. Điều kiện trước khi chạy

| Thành phần | Yêu cầu |
|---|---|
| Thư mục làm việc | `C:\Users\khain\OneDrive\Desktop\ppa_Overview\ppa` (repo backend) |
| Java | JDK 25 (dự án dùng Spring Boot 4.1.1) |
| MySQL | `localhost:3306`, database `code_plagiarism_db`, user `root` / mật khẩu `1234` |
| Ollama (cho `/api/ai/chat`) | `http://localhost:11434`, model `qwen2.5:3b` |
| Frontend | thư mục `..\ppa_fe` (React + Vite) |

Mở PowerShell tại thư mục `ppa` cho toàn bộ mục 1–5.

---

## 1. Bằng chứng Git

```powershell
git branch --show-current
git log -1 --oneline
git describe --tags
git tag
git log --first-parent --oneline course-baseline..HEAD
git log --first-parent --no-merges --oneline course-baseline..HEAD
git diff --stat v1.0.0
git status --short
```

- `git status --short` hiện chỉ liệt kê: xóa 4 file CR-01 (`application/.../search/*`) và `.env.example`, cùng các tài liệu đã cập nhật. Hai bug fix đã được commit trong `c817914` nên không còn xuất hiện trong working tree; không có thay đổi UI/frontend.

## 2. Build & kiểm thử tự động

> Nếu backend đang chạy (`bootRun`, cổng 8080), dừng trước khi `clean` để tránh khóa thư mục `build`:
>
> ```powershell
> Get-NetTCPConnection -LocalPort 8080 -State Listen -ErrorAction SilentlyContinue |
>   ForEach-Object { Stop-Process -Id $_.OwningProcess -Force }
> .\gradlew.bat --stop
> ```

```powershell
.\gradlew.bat clean build --console=plain
.\gradlew.bat test --console=plain
```

Tổng hợp kết quả test từ XML:

```powershell
$files = @(
  Get-ChildItem 'application\build\test-results\test' -Filter '*.xml'
  Get-ChildItem 'presentation\build\test-results\test' -Filter '*.xml'
)
$total = 0; $fail = 0; $err = 0; $skip = 0
foreach ($f in $files) {
  [xml]$x = Get-Content $f.FullName
  $total += [int]$x.testsuite.tests
  $fail  += [int]$x.testsuite.failures
  $err   += [int]$x.testsuite.errors
  $skip  += [int]$x.testsuite.skipped
}
"classes=$($files.Count) tests=$total failures=$fail errors=$err skipped=$skip"
```

Kết quả đúng: `classes=15 tests=152 failures=0 errors=0 skipped=0`
(11 class ở `application` = 120 test, 4 class ở `presentation` = 32 test;
trong đó 97 test mới cho cache, phân trang, job, batch, SSE và `/actors/page`).
Chi tiết xem `docs/testing/new-feature-tests.md`.

## 3. Khởi động backend và kiểm tra log

```powershell
.\gradlew.bat bootRun --console=plain
```

Chờ đến dòng `Started PpaApplication` rồi mở PowerShell thứ hai:

```powershell
Get-Content 'logs\application.log' -Tail 30
```

## 4. Kiểm tra API bằng PowerShell

### 4.1. Actor

```powershell
$actors = Invoke-RestMethod 'http://localhost:8080/api/v1/actors' -TimeoutSec 60
"Actors: $($actors.Count)"
$actors | Select-Object -First 5 | ConvertTo-Json -Depth 4
```

```powershell
# Lấy 1 actor theo id (đổi 332 thành id thực tế trong danh sách trên)
$actor = Invoke-RestMethod 'http://localhost:8080/api/v1/actors/332' -TimeoutSec 60
"actorId=$($actor.actorId) codeId=$($actor.codeId)"
$actor | ConvertTo-Json -Depth 4

# Actor không có snippet và id không tồn tại
Invoke-RestMethod 'http://localhost:8080/api/v1/actors/2' -TimeoutSec 60 | ConvertTo-Json -Depth 4
try { Invoke-RestMethod 'http://localhost:8080/api/v1/actors/999999' -TimeoutSec 60 } catch { "missing status=$([int]$_.Exception.Response.StatusCode)" }
```

> **Đã sửa:** `GET /api/v1/actors/{id}` trả **HTTP 200**. `codeId` được suy ra từ quan hệ `authoredSnippets` (lấy snippet mới nhất nếu actor có nhiều snippet); actor không có snippet trả `codeId: null`, id không tồn tại trả HTTP 404. Không còn lỗi `Unable to locate Attribute [codeSnippet]`.

### 4.2. Kết quả tương đồng của assignment

```powershell
$r = Invoke-RestMethod 'http://localhost:8080/api/v1/similarity/results/ASSIGNMENT_RETEST_002' -TimeoutSec 120
"success=$($r.success) comparisons=$($r.totalComparisons) plagiarism=$($r.plagiarismDetected)"
$r.pairs | ForEach-Object {
  "$($_.snippetId1) vs $($_.snippetId2): overall=$($_.overallSimilarity) winnowing=$($_.winnowingSimilarity) tfidf=$($_.tfidfSimilarity) structural=$($_.structuralSimilarity) severity=$($_.severity) segments=$($_.matchingSegmentsCount)"
}
```

Kết quả đúng: `overall=0.4448 winnowing=0.1402 tfidf=0.9742 structural=0.7806 severity=LOW segments=15`.

Tính lại tương đồng cho assignment:

```powershell
$c = Invoke-RestMethod 'http://localhost:8080/api/v1/similarity/calculate/ASSIGNMENT_RETEST_002' -Method Post -TimeoutSec 120
"success=$($c.success) comparisons=$($c.totalComparisons)"
```

### 4.3. AI highlight cho snippet đã lưu

```powershell
$h = Invoke-RestMethod 'http://localhost:8080/api/v1/ai/snippets/385/highlight?threshold=0.5' -TimeoutSec 120
"prediction=$($h.overallPrediction) confidence=$($h.overallConfidence) suspicious=$($h.suspiciousLineCount)/$($h.totalLines)"
$h.suspiciousLines | Select-Object -First 5 | ConvertTo-Json -Depth 4
```

Kết quả đúng: `prediction=human confidence=0.9186 suspicious=8/129`.

### 4.4. AI highlight cho code gửi trực tiếp

```powershell
$body = @{
  code = 'public class Demo { public static void main(String[] args) { System.out.println("hello"); } }'
  language = "java"
  threshold = 0.5
} | ConvertTo-Json

$h2 = Invoke-RestMethod 'http://localhost:8080/api/v1/ai/highlight' -Method Post -ContentType 'application/json' -Body $body -TimeoutSec 120
"totalLines=$($h2.totalLines) suspicious=$($h2.suspiciousLineCount) heuristic=$($h2.heuristicScore)"
$h2 | ConvertTo-Json -Depth 4
```

Kết quả đúng: HTTP 200, `totalLines=1`, `suspiciousLineCount=0`, `heuristicScore` ≈ `0.23` (với snippet 1 dòng, `overallPrediction` có thể là `null` vì không đủ dữ liệu để phân loại).

### 4.5. Phát hiện đạo văn bằng AST

```powershell
$ast = Invoke-RestMethod 'http://localhost:8080/api/v1/plagiarism/ast/detect?assignmentId=ASSIGNMENT_RETEST_002&threshold=0.4' -Method Post -TimeoutSec 180
"totalSnippets=$($ast.totalSnippets) totalComparisons=$($ast.totalComparisons) matches=$($ast.matches.Count)"
```

### 4.6. Phát hiện token clone (gọi lặp idempotent)

```powershell
# Gọi lặp 2 lần: cả hai lần đều phải trả HTTP 200 (idempotent, không còn duplicate key)
$tc1 = Invoke-RestMethod 'http://localhost:8080/api/v1/plagiarism/assignments/ASSIGNMENT_RETEST_002/detect-token-clones' -Method Post -TimeoutSec 300
$tc2 = Invoke-RestMethod 'http://localhost:8080/api/v1/plagiarism/assignments/ASSIGNMENT_RETEST_002/detect-token-clones' -Method Post -TimeoutSec 300
"call1 success=$($tc1.success) call2 success=$($tc2.success)"
$tc2 | ConvertTo-Json -Depth 4
```

Kiểm tra dữ liệu không bị nhân bản:

```powershell
$q = @"
SELECT COUNT(*) AS stsc_rows, MIN(stsc_ilcs_id) AS min_id, MAX(stsc_ilcs_id) AS max_id, MAX(similarity_score) AS score
FROM stsc_ilcs_results WHERE snippet_first_id=387 AND snippet_second_id=388 AND algorithm_used='STSC';
SELECT COUNT(*) AS segment_rows FROM matched_segments WHERE snippet_first_id=387 AND snippet_second_id=388 AND match_type='STSC';
SELECT COUNT(*) AS plagiarism_rows FROM plagiarism_matches WHERE snippet_first_id=387 AND snippet_second_id=388;
"@
& 'C:\Program Files\MySQL\MySQL Server 8.0\bin\mysql.exe' -uroot -p1234 -D code_plagiarism_db -e $q 2>$null
```

Kết quả đúng: `1` dòng STSC (score `0.6377`), `14` segment, `1` plagiarism match.

> **Đã sửa:** use case kiểm tra `findBySnippetPairAndAlgorithm(firstId, secondId, STSC)` trước khi ghi. Lần đầu chưa có kết quả thì insert mới; các lần sau cập nhật bản ghi STSC hiện có (giữ nguyên `stsc_ilcs_id`), đồng thời cập nhật `PlagiarismMatch` và các `MatchedSegment` thay vì tạo bản ghi trùng. Không còn lỗi `Duplicate entry '387-388-STSC'`.

### 4.7. Upload snippet (multipart)

```powershell
curl.exe -s -S -X POST "http://localhost:8080/api/v1/snippets/upload" `
  -F "files=@presentation\src\main\java\makko\dev\presentation\PpaApplication.java" `
  -F "assignmentId=ASSIGNMENT_TH4_DEMO" `
  -F "studentName=TH4 Demo" `
  -F "language=java"
```

Phản hồi có dạng `{"success":true,"successCount":1,...,"codeId":...}`. Lần kiểm tra trước ghi nhận `successCount=1`, `codeId=539`.

### 4.8. ML pipeline

```powershell
$ml = Invoke-RestMethod 'http://localhost:8080/api/v1/ml/run?testRatio=0.2' -Method Post -TimeoutSec 600
$ml | ConvertTo-Json -Depth 4
```

Kết quả lần chạy trước: `train=378`, `test=94`, test accuracy `0.9412`, AUC `0.8463`, KMeans chọn `K=2`, DBSCAN `8` cluster.

### 4.9. AI chat

```powershell
Invoke-RestMethod 'http://localhost:8080/api/ai/chat?message=Xin%20chao' -TimeoutSec 120
```

### 4.10. Tối ưu chịu tải: phân trang, batch highlight, cache và job queue

Các endpoint dưới đây là **bổ sung**; endpoint cũ vẫn giữ nguyên hành vi.

```powershell
# 1) Phân trang actor (endpoint cũ GET /api/v1/actors vẫn trả full list)
$page = Invoke-WebRequest 'http://localhost:8080/api/v1/actors/page?page=0&size=3' -UseBasicParsing
$page.StatusCode                    # 200
$page.Headers['Cache-Control']      # max-age=15, public
$page.Content | ConvertFrom-Json | Select-Object page,size,totalItems,totalPages,hasNext

# 2) Batch highlight: 100 snippet trong MOT request (thay vi 100 request)
$ids = (590..689) -join ','
$sw = [System.Diagnostics.Stopwatch]::StartNew()
$batch = Invoke-WebRequest "http://localhost:8080/api/v1/ai/highlights?codeIds=$ids&threshold=0.5" -UseBasicParsing
$sw.Stop()
$batch.StatusCode                   # 200
($batch.Content | ConvertFrom-Json).Count   # 100
"$($sw.ElapsedMilliseconds) ms, $($batch.RawContentLength) bytes"

# 3) Job queue: nhan 202 + jobId, khong giu ket noi HTTP trong luc tinh toan
$job = Invoke-WebRequest 'http://localhost:8080/api/v1/jobs/analysis' -Method Post `
  -ContentType 'application/json' `
  -Body '{"assignmentId":"ASSIGNMENT_RETEST_002","type":"SIMILARITY"}' -UseBasicParsing
$job.StatusCode                     # 202
$job.Headers['Location']            # /api/v1/jobs/analysis/<jobId>
$jobId = ($job.Content | ConvertFrom-Json).jobId

# 4) Theo doi trang thai bang SSE (khong polling, khong them request moi giay)
curl.exe -N "http://localhost:8080/api/v1/jobs/analysis/$jobId/events"

# 5) Hoac hoi trang thai/ket qua khi can
Invoke-RestMethod "http://localhost:8080/api/v1/jobs/analysis/$jobId" | ConvertTo-Json -Depth 4
```

Kết quả đã kiểm chứng:

- `GET /api/v1/actors/page` trả `200`, header `Cache-Control: max-age=15, public`, `totalItems=624`.
- Batch 100 snippet (id `590..689`) trả `200` với **1 request**, `count=100`, khoảng `627 ms`; body JSON `59.107 bytes`, khi gửi `Accept-Encoding: gzip` còn `4.825 bytes` (đã kiểm chứng bằng `curl.exe -s --compressed`).
- `POST /api/v1/jobs/analysis` trả `202` + `Location: /api/v1/jobs/analysis/<jobId>`; job `SIMILARITY` cho `ASSIGNMENT_RETEST_002` chuyển `QUEUED → RUNNING → COMPLETED`, kết quả `totalComparisons=1`, `plagiarismDetected=0` (overall `0.4448`, LOW).
- SSE `GET /api/v1/jobs/analysis/{jobId}/events` gửi sự kiện `job` cho từng trạng thái và tự đóng khi job `COMPLETED`/`FAILED`.
- Job lỗi được thử lại tối đa `ppa.jobs.max-attempts` (mặc định 3) rồi mới `FAILED`; log ghi rõ `will retry (attempt x/3)`.

> **Lưu ý trung thực về quota:** 3 nhóm tối ưu hạ tầng (virtual threads/Hikari/gzip), cache đọc và job queue **không làm giảm số request/ngày**; chúng giảm tải CPU/DB, độ trễ và nguy cơ 5xx/timeout. Việc giảm request thật đến từ **batch highlight** (N request → 1) và **cache TTL phía frontend** (mở lại cùng snippet không gọi lại).

## 5. Frontend

```powershell
cd ..\ppa_fe
npm install
npm run dev
```

Mở URL mà Vite in ra (thường `http://localhost:5173`).

## 6. Danh sách ảnh cần chụp

| STT | Ảnh | Lệnh / thao tác |
|---|---|---|
| 1 | Trạng thái Git | mục 1: `git log`, `git describe`, `git status` |
| 2 | Build thành công | `.\gradlew.bat clean build --console=plain` |
| 3 | Test 152/152 pass | `.\gradlew.bat test --console=plain` + đoạn tổng hợp XML |
| 4 | Backend khởi động | `.\gradlew.bat bootRun --console=plain` (dòng `Started PpaApplication`) |
| 5 | Log rolling file | `Get-Content 'logs\application.log' -Tail 30` |
| 6 | API Actor | mục 4.1 (HTTP 200 + danh sách + actor theo id) |
| 7 | Tương đồng 387 vs 388 | mục 4.2 (overall 0.4448, LOW) |
| 8 | AI highlight snippet 385 | mục 4.3 (8/129 dòng) |
| 9 | AI highlight code trực tiếp | mục 4.4 |
| 10 | AST detect | mục 4.5 |
| 11 | Token clone (gọi lặp idempotent, HTTP 200) | mục 4.6 |
| 12 | Upload snippet | mục 4.7 |
| 13 | ML pipeline | mục 4.8 |
| 14 | AI chat | mục 4.9 |
| 15 | Giao diện frontend | mục 5 (`npm run dev`) |
| 16 | Batch highlight + job 202/SSE + Cache-Control | mục 4.10 |

---

## 7. Ghi chú về phạm vi bài TH4

- Bài TH4 cập nhật tài liệu, bằng chứng, lệnh kiểm tra; **sửa 2 lỗi backend** (Actor theo id, token clone gọi lặp) và **bổ sung** các tối ưu chịu tải (virtual threads/Hikari/gzip, cache đọc, phân trang, batch highlight, job queue + SSE, cache TTL phía FE). Tất cả endpoint và logic cũ được giữ nguyên, không xóa/bớt chức năng.
- Bộ test mới dùng 10 bài giải C++ của Đề 2/Đề 3 trong `application/src/test/resources/exam/` làm dữ liệu; chi tiết ánh xạ bài thi ↔ test và giải thích assertion nằm ở `docs/testing/new-feature-tests.md`.
- CR-01 (tìm kiếm sản phẩm bằng câu tự nhiên) đã được revert khỏi hệ thống: không còn `application/search`, `prompts/search.v1.md`, `.env.example` hay cấu hình `GEMINI_API_KEY`; không có lệnh kiểm tra CR-01 trong tài liệu này.
- Các lệnh POST ở mục 4 có thể ghi dữ liệu mới vào DB `code_plagiarism_db`; chỉ chạy trên môi trường kiểm thử.
