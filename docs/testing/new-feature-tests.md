# Kiểm thử cho các phần mới: cache, phân trang, job, batch, SSE

Tài liệu này ghi lại bộ test bổ sung cho các phần code mới của PPA, cách dùng
10 bài giải C++ của **Đề 2** và **Đề 3** làm dữ liệu test, và giải thích vì sao
từng nhóm assertion là đúng với logic sản phẩm hiện có.

- Ngày chạy: **2026-11-14**
- Lệnh: `.\gradlew.bat clean build --console=plain` (hoặc `.\gradlew.bat test`)
- Kết quả: **152 test / 0 failed / 0 error / 0 skipped** — `BUILD SUCCESSFUL`
  - `application`: 120 test, 11 class (65 test mới)
  - `presentation`: 32 test, 4 class (32 test mới)
- Không sửa/xóa logic sản phẩm; chỉ thêm file test + fixture.

## 1. Dữ liệu test: 10 bài C++ của Đề 2 và Đề 3

Mỗi bài là một file C++ hoàn chỉnh, có đúng hàm theo đề bài và `main()` in ra
ví dụ trong đề. Các file nằm trong
`application/src/test/resources/exam/` và được nạp qua
`application/src/test/java/makko/dev/application/support/ExamFixture.java`.

| Mã | File | Bài | Dùng trong test |
|---|---|---|---|
| de02-c1 | `exam/de02/cau1_push.cpp` | Push vào Stack (DSLK) | TTL cache, actor/page, batch highlight, job `DE_02` |
| de02-c2 | `exam/de02/cau2_symmetric_center.cpp` | Mảng đối xứng quanh trung điểm | TTL cache, phân trang, actor |
| de02-c3 | `exam/de02/cau3_merge_sorted_arrays.cpp` | Trộn hai mảng đã sắp xếp | TTL cache (TTL hết hạn), actor |
| de02-c4 | `exam/de02/cau4_has_cycle.cpp` | Chu trình DSLK (Floyd) | TTL cache (invalidate), actor |
| de02-c5 | `exam/de02/cau5_is_sort_stable.cpp` | Tính ổn định của sắp xếp | TTL cache, phân trang, actor |
| de03-c1 | `exam/de03/cau1_binary_search.cpp` | Tìm kiếm nhị phân | TTL cache (null/prefix), actor, job |
| de03-c2 | `exam/de03/cau2_count_occurrences.cpp` | Đếm lần xuất hiện trong DSLK | Phân trang, actor |
| de03-c3 | `exam/de03/cau3_infix_to_postfix.cpp` | Trung tố → hậu tố | TTL cache (đa luồng), actor |
| de03-c4 | `exam/de03/cau4_are_rows_uniform.cpp` | Các hàng ma trận cùng tập giá trị | Actor, batch highlight |
| de03-c5 | `exam/de03/cau5_multi_level_queue.cpp` | Hàng đợi đa mức ưu tiên | TTL cache (clear), actor, job |

`ExamFixture` coi mỗi bài như một `Problem(id, assignmentId, fileName, title, code)`;
5 bài đầu thuộc `DE_02`, 5 bài sau thuộc `DE_03`. Nội dung C++ được dùng làm:

- giá trị cache (`TtlCache`) để kiểm tra hit/miss/TTL mà không cần dữ liệu giả,
- tên file/assignment của actor và snippet (phân trang, relabel),
- id snippet 101–110 (batch highlight),
- assignment `DE_02`/`DE_03` cho job tương đồng.

## 2. Danh sách test mới và kết quả

### application (65 test mới)

| Test class | Số test | Nội dung chính |
|---|---|---|
| `service/cache/TtlCacheTest` | 11 | miss→hit, TTL=0, loader null, hết TTL, invalidate, invalidatePrefix, clear, evictExpired, 8 thread cùng key, hit rate, giữ nguyên 10 bài C++ |
| `dto/response/PageResponseTest` | 9 | trang đầu/cuối, vượt phạm vi, rỗng, chia hết, size ≤ 0, làm tròn totalPages, mốc hasNext, chia 5 bài Đề 2 |
| `service/actor/ActorServiceTest` | 12 | cache `getAll`/`getById`, null id, `getPage` (slice/trang cuối/vượt phạm vi/clamp size/page âm), invalidate sau update/relabel |
| `service/ai/AiHighlightServiceTest` | 10 | batch giữ thứ tự + dedupe, bỏ id null/không tồn tại, 1 snippet lỗi không hỏng batch, rỗng/null, số dòng + heuristic, dòng nghi vấn, threshold, đủ 10 bài |
| `service/job/AnalysisJobServiceTest` | 19 | submit (blank/type lạ/mặc định/threshold), claimNext, run SIMILARITY/TOKEN_CLONE/AST, retry→FAILED, cắt error 4000, maxAttempts, requeueStuck, recent, result JSON hỏng |
| `service/job/AnalysisJobWorkerTest` | 4 | giới hạn max-concurrent, hàng đợi rỗng, requeue timeout 30 phút, không ném lỗi ra scheduler |

### presentation (32 test mới)

| Test class | Số test | Nội dung chính |
|---|---|---|
| `controller/ActorControllerTest` | 10 | `/actors/page` + metadata + `Cache-Control`, query page/size, full list, getById 200/404, PATCH type 400/404, relabel 200/400 |
| `controller/AiHighlightControllerTest` | 8 | batch 200, `codeIds` rỗng 400, > 200 id 400, đúng 200 id, bỏ token không phải số, threshold, highlight đơn 200/404 + `Cache-Control` |
| `controller/AnalysisJobControllerTest` | 6 | POST 202 + `Location` + body, POST sai 400, GET completed 200 kèm result, GET 404, danh sách + limit, SSE 404 không mở emitter |
| `sse/AnalysisJobSseRegistryTest` | 8 | snapshot QUEUED giữ kết nối, snapshot terminal đóng ngay, snapshot null, publish khi không có listener, publish terminal đóng + xóa listener, heartbeat, nhiều client, client chết bị loại |

## 3. Vì sao các assertion đúng (đối chiếu logic sản phẩm)

### 3.1. `TtlCache`

Logic trong `TtlCache.get(key, ttlSeconds, loader)`:
`ttlSeconds <= 0` → gọi loader và không ghi cache; nếu có entry còn hạn → trả
ngay (hit); nếu hết hạn/không có → gọi loader, chỉ ghi cache khi giá trị khác
`null`. Test phản ánh đúng các nhánh này:

- `get_missThenHit_loadsOnce`: lần 1 `misses=1`, lần 2 `hits=1`,
  `loads=1`, `size=1`; hai lần trả **cùng một instance** (`isSameAs`) vì cache
  lưu nguyên giá trị.
- `get_ttlZero_neverCaches`: loader được gọi 2 lần, `size=0`.
- `get_nullValue_notCached`: loader trả `null` → không có entry, lần sau vẫn gọi.
- `get_expiredEntry_reloads`: đặt TTL 1 giây, `Thread.sleep(1_100)` rồi đọc →
  entry cũ bị coi là hết hạn, loader được gọi lại (`loads=1`).
- `invalidate` / `invalidatePrefix` / `clear`: số `invalidations` tăng và chỉ
  các key khớp mới bị xóa — đúng như `remove`, `key.startsWith(prefix)`.
- `get_concurrentSameKey_loadsOnce`: 8 thread cùng key, loader ngủ 80 ms;
  khóa theo từng key trong `TtlCache` bảo đảm chỉ 1 loader chạy, 7 thread còn
  lại chờ và nhận hit (`hits >= 7`).
- `cache_preservesAllExamSources`: ghi/đọc lại 10 bài, so sánh nguyên văn và
  kiểm tra chuỗi đặc trưng (`void push(Stack* s, int x)`,
  `int binarySearch(int arr[], int l, int r, int x)`) để chắc chắn cache không
  biến đổi nội dung.

### 3.2. `PageResponse.of`

Công thức sản phẩm: `safeSize = size <= 0 ? 1 : size`;
`totalPages = ceil(totalItems / safeSize)`;
`hasNext = (page + 1) * safeSize < totalItems`.

- Trang 0, size 3, 10 item → `totalPages=4`, `hasNext=true`.
- Trang 3 (item thứ 10) → `hasNext=false`.
- Trang 5 vượt phạm vi → `items` rỗng nhưng `totalPages=4`.
- 10 item, size 5 → đúng 2 trang, trang cuối `hasNext=false` (mốc `<` chứ
  không phải `<=`).
- size 0 → chuẩn hóa 1, `totalPages=10`.
- 10 item, size 4 → `ceil(2.5)=3`.
- 5 bài Đề 2, size 2 → trang 0 có `cau1`, `cau2`; trang 2 chỉ có `cau5`,
  `hasNext=false`.

### 3.3. `ActorService` (cache + phân trang)

- `getAll` gọi `findAll()` một lần cho 2 lần đọc và trả cùng instance →
  cache key `actors:all`.
- `getById(3)` chỉ gọi `findByIdWithCodeSnippet(3)` một lần; description lấy
  đúng tiêu đề bài `de02-c3`. `getById(null)` trả `Optional.empty()` trước khi
  chạm repository.
- `getPage(page,size)`: size bị kẹp trong `1..500`, page âm → 0; khi trang nằm
  ngoài phạm vi, service trả trang rỗng mà **không** gọi `findAll()` (đúng
  nhánh `offset >= count` trong service).
- `updateActorType` / `relabelByAssignment` gọi `cache.invalidatePrefix(CACHE_PREFIX)`
  nên lần `getAll()` sau phải đọc lại DB (`findAll()` lần 2).
- `relabelByAssignment("DE_02", "cau1_*", ai)` chỉ đổi actor có
  `snippet.fileName` khớp `cau1_*`; vì vậy kết quả là 1, actor 1 thành `ai`,
  actor 2 vẫn `human`, và chỉ có 1 lệnh `update`.
  (Fixture phải nối hai chiều `snippet.setActor(actor)` giống dữ liệu thật;
  nếu thiếu, service duyệt `snippet.getActor()` sẽ thấy `null` và trả 0.)

### 3.4. `AiHighlightService.highlightSnippets` (batch)

- Giữ đúng thứ tự id yêu cầu, bỏ id trùng (`LinkedHashSet`) → `101, 102, 103`.
- Bỏ `null`, bỏ id không tìm thấy; id lỗi ở giữa (`findById` ném lỗi) chỉ mất
  phần tử đó, các phần tử còn lại vẫn trả về (`101, 103`).
- Batch rỗng/`null` trả list rỗng và không chạm repository.
- `highlightSnippet(101)`:
  - `totalLines` = số dòng source C++ (`ExamFixture.Problem.lineCount()`),
  - `heuristicScore` lấy từ `scoreSnippet(code, "cpp")` (mock 0.25),
  - `overallPrediction="unknown"`, `originSource="model"`, `lineModelUsed=false`
    khi không có kết quả phân loại đã lưu và model line không bật,
  - `detectSuspiciousLines(code, "cpp", threshold)` được gọi đúng threshold,
  - dòng nghi vấn được map nguyên `lineNumber`/`score`.
- Nội dung rỗng (`"   "`) hoặc id không tồn tại → `null`, không gọi model.

### 3.5. `AnalysisJobService`

- `submit`: `assignmentId` blank hoặc type lạ → `IllegalArgumentException`;
  type mặc định `SIMILARITY`; chấp nhận `token-clone`, ` ast `, chuẩn hóa
  assignment bằng `trim`; job mới `QUEUED`, `attempts=0`, `terminal=false`,
  và publisher nhận đúng `jobId`.
- `claimNext`: lấy job cũ nhất theo `createdAt`, chuyển `RUNNING`,
  `attempts+1`, set `startedAt`; hàng đợi rỗng → `Optional.empty`.
- `run` SIMILARITY thành công: gọi use case, serialize kết quả bằng Jackson,
  lưu `resultJson`, `COMPLETED`, `finishedAt` khác null, `put` cache và publish
  sự kiện terminal. Test còn kiểm tra `executedAt` được serialize thành chuỗi
  ISO-8601 — đây là regression cho lỗi cũ “không có serializer `LocalDateTime`”
  làm job `FAILED`.
- `run` TOKEN_CLONE: gọi `executeForAssignment`, `invalidate` cache tương đồng,
  **không** gọi calculate similarity.
- `run` AST: threshold mặc định `0.40`, threshold từ request (`0.55`) được
  chuyển thành `BigDecimal` đúng.
- Lỗi: khi `attempts < maxAttempts` → `QUEUED` để thử lại; khi hết lượt →
  `FAILED` + `finishedAt`; `errorMessage` dài bị cắt còn 4000 ký tự;
  `maxAttempts=0` được nâng lên 1.
- Job không ở `RUNNING` hoặc không tồn tại → không chạy, không publish.
- `requeueStuck(30 phút)`: job treo còn lượt → `QUEUED`, xóa `startedAt`;
  job hết lượt → `FAILED` với thông báo “exceeded max attempts”.
- `recent(1000)` bị chặn còn 100 (`findRecent(100)`), không kèm `result` để
  nhẹ response.
- `resultJson` hỏng (`{not-json`) → trả nguyên chuỗi thay vì ném lỗi, job vẫn
  `terminal=true`.

### 3.6. `AnalysisJobWorker`

- Với `max-concurrent=2`, `pollQueue()` gọi `claimNext()` đúng 2 lần và chỉ
  `run` 2 job; job thứ 3 còn trong hàng đợi.
- Hàng đợi rỗng → gọi `claimNext()` 1 lần, không `run`.
- `recoverStuckJobs()` gọi `requeueStuck(Duration.ofMinutes(30))`.
- Nếu `requeueStuck` ném lỗi, worker nuốt lỗi (scheduler không bị chết).

### 3.7. Controller (MockMvc standalone)

- `POST /api/v1/jobs/analysis` trả `202`, header `Location:
  /api/v1/jobs/analysis/<jobId>`, body có `jobId/assignmentId/status/terminal`
  — đúng `ResponseEntity.accepted().location(...)` trong controller.
- Request sai (service ném `IllegalArgumentException`) → `400`.
- `GET /jobs/analysis/{id}` trả `200` kèm `result`, không tồn tại → `404`
  (controller dùng `ResponseStatusException(NOT_FOUND)`).
- `/actors/page` trả metadata phân trang và `Cache-Control: max-age=15, public`
  lấy từ hằng `READ_CACHE`; `/actors` và `/actors/{id}` cũng có header này.
- `PATCH /actors/{id}/type?actorType=bot` → `400` trước khi gọi service;
  không tồn tại → `404`.
- `POST /actors/relabel` trả `assignmentId`, `fileNamePattern`, `actorType`,
  `updatedActors`; `actorType` sai → `400` kèm `error`.
- Batch highlight: `codeIds` rỗng → `400`; 200 id hợp lệ → `200`; 201 id →
  `400` (giới hạn bảo vệ server); token không phải số bị bỏ qua, id hợp lệ vẫn
  được chuyển thành `List<Integer>` đúng thứ tự.

### 3.8. SSE registry

`AnalysisJobSseRegistry` đăng ký emitter trước, sau đó mới lấy snapshot; khi
publish chỉ gửi cho emitter của đúng `jobId`; job terminal thì `complete()` và
xóa khỏi map; gửi lỗi (`IOException`) cũng xóa emitter.

Test dùng `java.lang.reflect.Proxy` cho `ResponseBodyEmitter.Handler` (interface
này là package-private của Spring) và gọi `initialize` qua reflection để gắn
handler giả, ghi lại:

- `open` với snapshot `QUEUED` → có sự kiện, **không** `complete`;
  publish `RUNNING` → client nhận tiếp.
- `open` với snapshot `COMPLETED` → gửi snapshot rồi `complete()` ngay.
- snapshot `null` → không gửi, không đóng.
- `publish` khi chưa có listener hoặc job `null`/`jobId` null → không lỗi.
- `publish` terminal → gửi sự kiện cuối, `complete()` 1 lần; publish lần nữa
  không còn tương tác (emitter đã bị xóa).
- `heartbeat()` gửi comment “ping” cho emitter đang mở.
- Hai client cùng job đều nhận sự kiện.
- Client chết (handler ném `IOException`) bị loại; lần publish sau không gọi
  lại handler đó.

> Lưu ý kỹ thuật: Spring 7 gửi sự kiện qua `Handler.send(Set<DataWithMediaType>)`.
> Bản ghi trong test phải **copy ngay** nội dung set và bóc `DataWithMediaType#getData()`,
> vì `ResponseBodyEmitter.initialize()` gọi `clear()` trên chính set đó sau khi
> gửi xong. Nếu giữ tham chiếu, assertion sẽ thấy set rỗng.

## 4. Vấn đề gặp khi viết test và cách xử lý

| Vấn đề | Nguyên nhân | Xử lý |
|---|---|---|
| `relabelByAssignment` trả 0 | Fixture chỉ gắn `actor.setCodeSnippet(snippet)` một chiều; service đọc `snippet.getActor()` | Thêm `snippet.setActor(actor)` để giống dữ liệu thật |
| `Map<?, ?>` + AssertJ `containsEntry` không compile | Wildcard capture | Đổi sang `Map<Object, Object>` |
| Không mock được `ResponseBodyEmitter.Handler` | Interface package-private | Dùng `Proxy` + reflection gọi `initialize(Handler)` |
| SSE test thấy set rỗng | `initialize()` clear `earlySendAttempts` sau khi gửi | Copy set + bóc `DataWithMediaType` ngay trong handler |
| `AnalysisJobServiceTest` dùng `MockitoExtension` bị strict-stub | Nhiều stub chỉ dùng ở một số test | Mock thủ công trong `setUp` (không dùng extension) |

## 5. Chạy lại và kiểm chứng

```powershell
# Xóa kết quả cũ (OneDrive đôi khi khóa thư mục build)
Remove-Item -Recurse -Force 'application\build\test-results','presentation\build\test-results' -ErrorAction SilentlyContinue

.\gradlew.bat clean build --console=plain
```

Tổng hợp nhanh từ XML:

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
# classes=15 tests=152 failures=0 errors=0 skipped=0
```

Báo cáo HTML: `application/build/reports/tests/test/index.html` và
`presentation/build/reports/tests/test/index.html`.

## 6. Giới hạn

- Máy kiểm thử **không có `g++`/`gcc`**, nên 10 file C++ chưa được biên dịch
  trực tiếp trong CI. Chúng đóng vai trò dữ liệu test cho các luồng Java; tính
  đúng đắn của code C++ được đối chiếu bằng review logic và output ghi trong
  `main()` (đúng ví dụ của đề).
- Test Java **không thực thi** code C++; chúng kiểm tra cache/trang/job/batch/SSE
  xử lý đúng nội dung, thứ tự, kích thước và trạng thái của dữ liệu đó.
- Các test trình bày dùng `MockMvcBuilders.standaloneSetup` (không nạp Spring
  context/DB), nên không thay thế kiểm thử tích hợp end-to-end; chúng bổ sung
  cho các lệnh kiểm tra API trong `docs/TH4/commands.md`.
