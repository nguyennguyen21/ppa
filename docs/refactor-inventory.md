# Báo cáo kiểm kê hiện trạng – PPA (Giai đoạn 1)

> Tài liệu chỉ đọc, không sửa code. Mục tiêu: có bản đồ hiện trạng và phụ thuộc trước khi tái cấu trúc.
> Ngày lập: 2026-11-19. Nhánh: `main` (commit `8ce45e2`).

## 1. Tổng quan module Gradle

| Module | Vai trò (Clean Architecture) | Số file Java (main) | Số file Java (test) |
|---|---|---:|---:|
| `common` | Thành phần dùng chung | 0 | 0 |
| `domain` | Entity, Repository interface, nghiệp vụ cốt lõi | 79 | 0 |
| `application` | UseCase, Service, DTO | 120 | 24 |
| `infrastructure` | Database, parser, persistence | 120 | 3 |
| `presentation` | Controller, SSE, cấu hình API | 19 | 4 |
| **Tổng** | | **338** | **31** |

- Tổng class: 248 `class`, 57 `interface`, 22 `enum`, 11 `record`.
- Build baseline: `gradlew :application:test` → **BUILD SUCCESSFUL** (31 test files, toàn bộ PASS).

## 2. Thống kê loại class (theo hậu tố tên)

| Hậu tố | Số lượng |
|---|---:|
| Service | 44 |
| Repository | 50 (gồm 25 interface domain + 25 JPA/impl) |
| UseCase | 7 |
| Controller | 10 (RestController) |
| Mapper | 24 |
| Extractor | 3 |
| Builder | 1 |
| Config | 2 |
| Scheduler | 1 |
| Job | 2 |

Spring stereotypes: `@Service` = 48, `@Component` = 34, `@Repository` = 25, `@RestController` = 10, `@Configuration` = 2.

## 3. Cây package hiện tại (main)

```
common/  (rỗng – chưa có code dùng chung)
domain/makko/dev/domain/
  entity/ (+ view/)
  enums/
  repository/          (interface)
  util/
application/makko/dev/application/
  config/
  dto/ (request, response, result)
  service/
    actor, ai, ast, cache, detection (+ base/impl), job, language,
    lexer, ml, payment, similarity, snippet/analysis
  usecase/ (ml, plagiarism, snippet)
infrastructure/makko/dev/infrastructure/
  config/
  parser/
  persistence/ (converter, mapper, model, repository (+ impl))
presentation/makko/dev/presentation/
  config, controller, sse
```

Cấu trúc đã rất gần với cây mục tiêu. Chưa có package `service/snippet` (analysis đã có), `usecase/similarity`, `usecase/detection`, `usecase/classification`.

## 4. Các class lớn (top 15 theo số dòng)

| # | Class | Dòng |
|---:|---|---:|
| 1 | `application/.../usecase/snippet/ProcessCodeSnippetUseCase` | 2382 |
| 2 | `infrastructure/.../parser/AbstractCLikeParser` | 1602 |
| 3 | `application/.../service/ml/WekaClassificationService` | 871 |
| 4 | `infrastructure/.../parser/CLexerParse` | 789 |
| 5 | `application/.../usecase/ml/RunMlPipelineUseCase` | 720 |
| 6 | `application/.../service/ast/AstProcessingService` | 573 |
| 7 | `application/.../service/ml/MlExportService` | 506 |
| 8 | `application/.../service/detection/PlagiarismDetectionService` | 471 |
| 9 | `application/.../usecase/plagiarism/DetectTokenClonesUseCase` | 406 |
| 10 | `application/.../service/ai/AlgorithmDetectionService` | 398 |
| 11 | `application/.../usecase/snippet/UploadCodeFileUseCase` | 356 |
| 12 | `application/.../service/ast/ScopeAwarePseudoAstBuilderService` | 352 |
| 13 | `application/.../service/similarity/SimilarityCalculationService` | 341 |
| 14 | `application/.../service/ml/StylometryFeatureExtractor` | ~320 |
| 15 | `application/.../service/ast/AstFeatureExtractor` | ~300 |

## 5. Luồng xử lý chính (Controller → UseCase → Service → Repository)

### 5.1 Snippet processing
- `UploadCodeFileController` → `UploadCodeFileUseCase` → `CodeSnippetRepository`, `ProcessingQueueRepository`.
- `AnalysisJobController` → `AnalysisJobService` / `AnalysisJobWorker` → `ProcessCodeSnippetUseCase.processPendingSnippets()`.
- `SnippetProgressController` → `SnippetProgressService` / `SnippetProgressSseRegistry` (SSE).

`ProcessCodeSnippetUseCase` phụ thuộc trực tiếp (constructor) vào:
`CodeSnippetRepository`, `CodeFeatureMetricsRepository`, `CodeAdvancedMetricsRepository`, `KgramIndexRepository`, `KgramRepository`, `NgramDataRepository`, `FingerprintIndexRepository`, `AlgorithmDetectionService`, `WinnowingService`, `AstProcessingService`, `DetectTokenClonesUseCase`, `BaseFileDetectionService`, `TransactionTemplate`, `CodeLexerService`, `CodeSnippetTokenRepository`, `SimilarityCalculationService`, `PlagiarismDetectionService`, `AiOriginClassificationService`, `SnippetProgressService`, `SnippetProgressPublisher`.

### 5.2 Similarity / Plagiarism
- `SimilarityCalculationController` → `CalculateSimilarityUseCase` → `SimilarityCalculationService`, `WinnowingService`, `ASTCCSimilarityService`, `JaccardSimilarityService`.
- `PlagiarismDetectionController` → `PlagiarismDetectionService` (+ `TokenCloneDetectionService`).
- `AstPlagiarismController` → `DetectAstPlagiarismUseCase`.

### 5.3 Detection / Classification / ML
- `AiHighlightController` → `AiHighlightService` → `AiLineDetectionService`, `AiOriginJudgeService`.
- `MlPipelineController` → `RunMlPipelineUseCase` → `WekaClassificationService`, `MlExportService`, `MlFeatureImportanceService`.
- `ChatController` → `AlgorithmDetectionService` (Ollama ChatModel).

### 5.4 Background job / Scheduler
- `AnalysisJobService` + `AnalysisJobWorker` (executor) + `AnalysisJobEventPublisher` + `AnalysisJobSseRegistry`.
- `MlRetrainScheduler` (scheduler).
- `ProcessCodeSnippetUseCase` tự quản lý 2 `ExecutorService` (postProcessor, cloneDetector) + cache in-memory.

## 6. Danh sách UseCase (7)

| UseCase | Package hiện tại | Đề xuất package đích |
|---|---|---|
| `ProcessCodeSnippetUseCase` | usecase/snippet | usecase/snippet |
| `UploadCodeFileUseCase` | usecase/snippet | usecase/snippet |
| `CalculateSimilarityUseCase` | usecase/plagiarism | usecase/similarity |
| `DetectAstPlagiarismUseCase` | usecase/plagiarism | usecase/detection |
| `DetectTokenClonesUseCase` | usecase/plagiarism | usecase/detection |
| `FindAiReferenceMatchUseCase` | usecase/plagiarism | usecase/detection |
| `RunMlPipelineUseCase` | usecase/ml | usecase/ml |

## 7. Phân nhóm nghiệp vụ (Giai đoạn 2 – Bước 4)

| Nhóm | Class chính |
|---|---|
| snippet processing | `ProcessCodeSnippetUseCase`, `UploadCodeFileUseCase`, `SnippetProgressService`, `SnippetProgressPublisher` |
| similarity | `SimilarityCalculationService`, `WinnowingService`, `ASTCCSimilarityService`, `JaccardSimilarityService`, `SimilarityResultsQueryService` |
| detection | `PlagiarismDetectionService`, `TokenCloneDetectionService`, `BaseFileDetectionService/Impl`, `DetectAstPlagiarismUseCase`, `DetectTokenClonesUseCase` |
| classification | `AiOriginClassificationService`, `AiOriginJudgeService`, `LineLevelClassifierService`, `AiLineDetectionService`, `AiHighlightService` |
| machine learning | `WekaClassificationService`, `WekaClusteringService`, `RunMlPipelineUseCase`, `MlExportService`, `MlFeatureImportanceService`, `MlRetrainScheduler` + các service phân tích ML |
| AST | `AstProcessingService`, `AstFeatureExtractor`, `AstParserService` (app), `ScopeAwarePseudoAstBuilderService`, `RecursionDetectionService`, `AstQualityEvaluator` |
| lexer | `CodeLexerService`, `DefaultCodeLexerService`, `TokenizationService`, `CodeTokenService`, `CodeSnippetTokenUpdateService` |
| language | `LanguageConfigService`, `LanguageDetectionService` |
| analysis job | `AnalysisJobService`, `AnalysisJobWorker`, `AnalysisJobEventPublisher` |

## 8. Chuẩn hóa tên đề xuất (Giai đoạn 2 – Bước 3)

Quy tắc: UseCase = Động từ + đối tượng + UseCase; Service = Tên nghiệp vụ + Service.

| Tên hiện tại | Tên đề xuất | Lý do |
|---|---|---|
| `ProcessCodeSnippetUseCase` | (giữ, nhưng tách trách nhiệm) | Tên đã đúng quy tắc |
| `UploadCodeFileUseCase` | (giữ) | Đúng quy tắc |
| `CalculateSimilarityUseCase` | (giữ) | Đúng quy tắc |
| `DetectAstPlagiarismUseCase` | (giữ) | Đúng quy tắc |
| `DetectTokenClonesUseCase` | (giữ) | Đúng quy tắc |
| `FindAiReferenceMatchUseCase` | (giữ) | Đúng quy tắc |
| `RunMlPipelineUseCase` | (giữ) | Đúng quy tắc |
| `BaseFileDetectionServiceImpl` | `BaseFileDetectionService` (impl) | Đã có interface; đặt tên impl theo convention `...Impl` (giữ) |
| `DefaultCodeLexerService` | `DefaultCodeLexerService` | Implementation mặc định; giữ |
| `TtlCache` | `TtlCache` | Utility; có thể chuyển `common` |
| `Precision` (class thực tế `WekaClassificationService` inner?) | kiểm tra | Phát hiện lệch tên do regex; cần rà soát |

Không đổi tên class nếu chưa kiểm tra toàn bộ nơi sử dụng. Bảng trên là đề xuất, chưa áp dụng.

## 9. Đề xuất tách `ProcessCodeSnippetUseCase` (Giai đoạn 3)

Class 2382 dòng, nhiều trách nhiệm. Các nhóm method đã xác định:

| Nhóm trách nhiệm | Method đại diện | Class đề xuất |
|---|---|---|
| Tiếp nhận & điều phối | `processPendingSnippets`, `processSingleSnippet`, `schedulePostProcessing` | `SnippetProcessingOrchestrator` |
| Tính Feature Metrics | `extractFeatureMetrics`, `calculateMetrics`, `recomputeFeatureMetrics` | `SnippetMetricsService` |
| Fingerprint | `generateAndSaveFingerprints`, `buildPositions`, `saveBatch` | `SnippetFingerprintService` |
| AST | (gọi `AstProcessingService`, `runPostProcessingAnalysis`) | `SnippetAstAnalysisService` |
| Tokenization | `updateTokensForSnippet`, `calculateTokenFrequency` | `SnippetTokenizationService` |
| Phân loại AI/Human | `classifySnippet`, `detectAlgorithmForSnippet` | `SnippetClassificationService` |
| Similarity | `compareWithOtherSnippetsInAssignment` | `SnippetSimilarityAnalysisService` |
| Tiến trình | `publishProgress`, `SnippetProgressService` | `SnippetProgressService` (đã có) |
| Backfill | `startAdvancedMetricsBackfillOnce`, `backfillAdvancedMetrics*` | giữ trong orchestrator hoặc `SnippetBackfillService` |

Các class mới chỉ là phương án thiết kế. Cần kiểm tra method/dependency thực tế trước khi tách. **Chưa thực hiện tách** (tuân thủ nguyên tắc không đổi code).

## 10. Kiểm tra Clean Architecture (Giai đoạn 5 – sơ bộ)

Chiều phụ thuộc hiện tại:
- `domain` → `common` (đúng).
- `application` → `domain`, `common` (đúng). Nhưng `application` import Spring (`spring-boot-starter-web`, `spring-tx`, `spring-ai-model`, Weka) – chấp nhận vì UseCase/Service dùng transaction/AI.
- `infrastructure` → `domain`, `application`, `common` (đúng chiều, nhưng phụ thuộc `application` là ngược: infrastructure không nên phụ thuộc application trong Clean Architecture nghiêm ngặt). Thực tế `infrastructure` implement repository interface của domain, không cần application. Cần rà soát import application trong infrastructure.
- `presentation` → `application`, `common`, `domain`, `infrastructure` (đúng, nhưng presentation không nên phụ thuộc trực tiếp infrastructure; nên chỉ qua application).

Điểm cần rà soát:
1. `infrastructure` có import `application` không? (kiểm tra).
2. Spring configuration phân tán: `application/config/AsyncConfig`, `presentation/config/*`, `infrastructure/config/DatabaseSchemaInitializer`.
3. Scheduler/background executor: `MlRetrainScheduler` (presentation? thực ra application), `ProcessCodeSnippetUseCase` (executor nội bộ), `AnalysisJobWorker`.
4. Parser C/C++: `AbstractCLikeParser`, `CLexerParse`, `CParser`, `CppParser`, `JavaParser`, `ControlledAstParserService`, `AstParserDispatcher` – đặt trong infrastructure/parser (đúng).
5. AI/ML model loading: `AlgorithmDetectionService` (ChatModel), `LineLevelClassifierService`, Weka services.

## 11. Kiểm tra import chéo (tự động)

Chạy grep import trong infrastructure để xem có import application không. (Kết quả sẽ bổ sung.)

## 12. Rủi ro / phần chưa thể tái cấu trúc ngay

- `ProcessCodeSnippetUseCase` 2382 dòng và chứa nhiều regex/hằng số tĩnh; tách phải giữ nguyên chữ ký `calculateMetrics(String, String)` (public, test trực tiếp).
- In-memory cache và ExecutorService trong UseCase: nếu tách phải giữ thread-safety.
- `WinnowingService` có nhiều constructor (overload) – không đổi.
- Database schema và dữ liệu: không thay đổi.
- API request/response: không thay đổi.

## 13. Kiểm tra import chéo (kết quả)

- `infrastructure` → `application`: **không có import** (đúng chiều).
- `presentation` → `infrastructure`: **không có import** (đúng chiều).
- Clean Architecture về cơ bản đã tuân thủ; không phát hiện phụ thuộc chéo nghiêm trọng.

## 15. Các thay đổi đã áp dụng (đợt 1–2)

### Đợt 1 – Chuẩn hóa package UseCase (Giai đoạn 4)
- Tạo `usecase/similarity`, `usecase/detection`.
- Di chuyển:
  - `CalculateSimilarityUseCase` → `usecase/similarity`
  - `DetectAstPlagiarismUseCase`, `DetectTokenClonesUseCase`, `FindAiReferenceMatchUseCase` → `usecase/detection`
- Cập nhật package/import ở 8 file nguồn/test; di chuyển test `CalculateSimilarityUseCaseTest`.
- Xóa package `usecase/plagiarism` (rỗng).
- Build/test: **BUILD SUCCESSFUL**.

### Đợt 2 – Chuẩn hóa package Service AI → Classification (Giai đoạn 4)
- Tạo `service/classification`.
- Di chuyển toàn bộ `service/ai/*` (6 class) và `AiOriginClassificationService` (từ `service/ml`) sang `service/classification`.
- Bổ sung import `WekaClassificationService`, `MlFeatureVectorBuilder` cho `AiOriginClassificationService`.
- Cập nhật import ở 7 file; xóa package `service/ai`.
- Build/test (application + presentation): **BUILD SUCCESSFUL**.

### Trạng thái
- `service/ai` đã hợp nhất vào `service/classification` theo cây mục tiêu.
- `usecase/plagiarism` đã tách thành `usecase/similarity` + `usecase/detection`.
- Chưa tách `ProcessCodeSnippetUseCase` (Giai đoạn 3) – cần đợt riêng, có characterization test `ProcessCodeSnippetFeatureTest`.

## 17. Các đợt tái cấu trúc đã hoàn thành (tổng kết)

### Đợt 3 – Tách SnippetMetricsService
- `application/service/snippet/analysis/SnippetMetricsService.java`
- Di chuyển toàn bộ logic tính `CodeFeatureMetrics` + advanced metrics.

### Đợt 4 – Tách SnippetTokenizationService
- `application/service/snippet/SnippetTokenizationService.java`
- Di chuyển `updateTokensForSnippet`, `calculateTokenFrequency`.

### Đợt 5 – Tách SnippetFingerprintService
- `application/service/snippet/SnippetFingerprintService.java`
- Di chuyển fingerprint generation + JSON helpers.

### Đợt 6 – Tách SnippetClassificationService
- `application/service/snippet/SnippetClassificationService.java`
- Di chuyển `needsAlgorithmDetection`, `detectAlgorithmForSnippet`, `classifySnippet`, `algorithmCacheKey` + cache.

### Đợt 7 – Tách SnippetSimilarityAnalysisService
- `application/service/snippet/SnippetSimilarityAnalysisService.java`
- Di chuyển `runPostProcessingAnalysis`, `compareWithOtherSnippetsInAssignment`, `cachedFindByAssignmentId`, `getMetricsForSnippet`.

### Đợt 8 – Backfill advanced metrics → SnippetMetricsService
- Di chuyển `startAdvancedMetricsBackfillOnce`, `backfillAdvancedMetrics*`, `findByStatusInTransaction`.

### Đợt 9 – Base-file detection → BaseFileDetectionService
- Thêm `isBaseFile(CodeSnippet)` vào interface/impl; di chuyển heuristic + AI.

### Đợt 10 – recomputeFeatureMetrics → SnippetMetricsService
- Cập nhật `MlPipelineController` dùng service.

### Đợt 11 – AiHighlightService dùng SnippetMetricsService
- Loại bỏ phụ thuộc `ProcessCodeSnippetUseCase` khỏi `AiHighlightService`.

### Đợt 12 – Đổi tên orchestrator
- `ProcessCodeSnippetUseCase` → `SnippetProcessingOrchestrator`.

Kết quả:
- Orchestrator: **2382 → ~806 dòng** (giảm ~66%).
- Build/test: **BUILD SUCCESSFUL**, 31 test files PASS.
- Thuật toán, công thức, schema, API không thay đổi.

## 19. Cây thư mục hiện tại (sau tái cấu trúc)

```
application/src/main/java/makko/dev/application/
├── config/
├── dto/ (request, response, result)
├── service/
│   ├── actor/
│   ├── ast/
│   ├── cache/
│   ├── classification/
│   ├── detection/
│   │   └── base/ (BaseFileDetectionService + impl)
│   ├── job/
│   ├── language/
│   ├── lexer/ (CodeLexerService, DefaultCodeLexerService, CodeToken)
│   ├── ml/
│   │   ├── model/
│   │   ├── feature/
│   │   ├── evaluation/
│   │   ├── dataset/
│   │   └── scheduler/
│   ├── payment/
│   ├── similarity/
│   └── snippet/
│       ├── SnippetProcessingOrchestrator (renamed)
│       ├── SnippetProgressService
│       ├── SnippetProgressPublisher
│       ├── SnippetTokenizationService
│       ├── SnippetFingerprintService
│       ├── SnippetClassificationService
│       ├── SnippetSimilarityAnalysisService
│       └── analysis/
│           └── SnippetMetricsService
└── usecase/
    ├── snippet/
    ├── similarity/
    ├── detection/
    └── ml/
```

## 20. Kết luận

- Build: **BUILD SUCCESSFUL** (application + presentation tests PASS).
- Test: **31 test files PASS**.
- Cấu trúc module bám sát cây mục tiêu; đã tách trách nhiệm theo service, giữ nguyên hành vi.
## 21. Dot 16 - Don dead code trong orchestrator

Sau khi tach service, mot so dependency/hang so/import va javadoc mo coi con sot lai.

Da xoa:
- 9 dependency khong con dung: KgramRepository, FingerprintIndexRepository, AlgorithmDetectionService,
  WinnowingService, CodeLexerService, CodeSnippetTokenRepository, SimilarityCalculationService,
  AiOriginClassificationService, SnippetProgressPublisher.
- 8 hang so khong con dung: SIMILARITY_THRESHOLD, BASE_FILE_WEIGHT, INDENTATION_CONSISTENCY,
  KGRAM_SIZE, PARAMETERS_PER_FUNCTION, KGRAM_INDEX_TABLE, NGRAM_DATA_TABLE, FINGERPRINT_INDEX_TABLE
  (da thuoc ve SnippetSimilarityAnalysisService / SnippetFingerprintService).
- Import khong dung va cac khoi javadoc mo coi cua method da chuyen sang service.

Ket qua:
- SnippetProcessingOrchestrator: 791 -> 561 dong.
- Constructor Spring: 25 -> 16 tham so.
- Khong doi chu ky method public, khong doi thuat toan/cong thuc/schema/API.

Kiem chung:
- :application:test -> BUILD SUCCESSFUL (31 test files PASS).
- :presentation:compileJava + :infrastructure:compileJava -> BUILD SUCCESSFUL.

## 22. Dot 17 - Tach SnippetPendingQueryService

Tach phan truy van hang cho cua scheduler ra khoi orchestrator:

- nextPendingBatch(): chon lo snippet pending theo assignment moi nhat, gioi han pending-batch-size.
- hasPendingSnippets(): kiem tra assignment con snippet pending, co cache TTL 2s.

Orchestrator chi con goi snippetPendingQueryService.nextPendingBatch() va
snippetPendingQueryService.hasPendingSnippets(...). Logic, thu tu sap xep, gioi han batch
va TTL cache giu nguyen; cau hinh ppa.pipeline.pending-batch-size chuyen sang service moi.

Ket qua:
- SnippetProcessingOrchestrator: 561 -> 493 dong.
- Constructor Spring: 16 -> 17 tham so (them SnippetPendingQueryService, bo 3 field cache/config).

Kiem chung:
- :application:test -> BUILD SUCCESSFUL (31 test files PASS).
- :presentation:test -> BUILD SUCCESSFUL.

## 23. Dot 18 - Chuan hoa package detection/base -> detection/basefile

- Chuyen BaseFileDetectionService va BaseFileDetectionServiceImpl sang
  makko.dev.application.service.detection.basefile (gop impl cung package vi chi co mot implementation).
- Xoa package detection/base va detection/base/impl.
- Cap nhat import o SnippetMetricsService va SnippetProcessingOrchestrator.

## 24. Dot 19 - Chuan hoa ten service

| Ten cu | Ten moi |
|---|---|
| PlagiarismDetectionService | CodeSimilarityDetectionService |
| SimilarityResultsQueryService | SimilarityResultQueryService |
| AiOriginJudgeService | AiOriginLlmJudgeService |

- Doi ten file, class, constructor, field/variable va test tuong ung
  (SimilarityResultQueryServiceTest).
- Khong co @Qualifier theo ten bean, khong doi package, khong doi method signature.

Kiem chung:
- :application:test + :presentation:test -> BUILD SUCCESSFUL (31 test files PASS).

## 25. Dot 20 - Giai doan 1: Tach FeatureMetricsCalculationService

Tach phan tinh feature metrics ra khoi SnippetMetricsService:
- FeatureMetricsCalculationService moi trong cung package service/snippet/analysis.
- Chua calculateMetrics(String, String), needsFunctionNameLength, calculateFunctionNameLengthAvg
  cung cac helper/record/pattern/keyword set phuc vu tinh feature.
- SnippetMetricsService giu lai vai tro facade: calculateMetrics, needsFunctionNameLength,
  calculateFunctionNameLengthAvg chuyen tiep sang service moi.
- Shared helper (calculateRatio, calculateAverage, countMatches, countOccurrences,
  countWhitespace, isKeyword, safeInt) duoc chuyen sang class moi va SnippetMetricsService
  static-import de advanced metrics tiep tuc goi khong doi code call site.

Khong doi cong thuc, lam tron, FEATURE_VERSION, thu tu pipeline, schema/API.
SnippetMetricsService: 1471 -> 689 dong. Constructor Spring: +1 tham so
(FeatureMetricsCalculationService), orchestrator no-arg truyen new FeatureMetricsCalculationService().

Kiem chung:
- :application:compileJava + :application:test + :presentation:test -> BUILD SUCCESSFUL (31 test files PASS).

## 26. Dot 21 - Giai doan 2: Tach AdvancedMetricsCalculationService

Tach phan tinh va luu advanced metrics ra khoi SnippetMetricsService:
- AdvancedMetricsCalculationService moi (cung package service/snippet/analysis).
- Chua calculateAndSaveAdvancedMetrics, persistAdvancedMetrics, HalsteadMetrics,
  calculateHalsteadMetrics, scaleHalstead, calculateMaintainabilityIndex,
  calculateCognitiveComplexity, calculateDuplicationRatio, countCodeSmells, hasMagicNumber.
- SnippetMetricsService giu calculateAndSaveAdvancedMetrics dang facade chuyen tiep.
- Shared pattern/helper (LINE_SEPARATOR, STRING_OR_COMMENT_PATTERN, calculateRatio,
  countOccurrences, isKeyword) static-import tu FeatureMetricsCalculationService.
- SnippetMetricsService van giu advancedMetricsRepo cho backfill (stage 3 se xu ly).

Cong thuc Halstead/MI/Cognitive Complexity/code smell giu nguyen 100%.
SnippetMetricsService: 689 -> 359 dong.

Kiem chung:
- :application:compileJava + :application:test + :presentation:test -> BUILD SUCCESSFUL (31 test files PASS).

## 27. Dot 22 - Giai doan 3: Tach SnippetMetricsBackfillService va SnippetMetricsQueryService

Tach phan truy van va backfill/recompute ra khoi SnippetMetricsService:
- SnippetMetricsQueryService: findByStatusInTransaction (2 overload), quan ly transaction.
- SnippetMetricsBackfillService: startAdvancedMetricsBackfillOnce, backfillAdvancedMetricsForProcessedSnippets,
  backfillAdvancedMetricsByStatus, backfillAdvancedMetricsForSnippet, recomputeFeatureMetrics.
- SnippetMetricsService giu facade: findByStatusInTransaction, startAdvancedMetricsBackfillOnce,
  recomputeFeatureMetrics chuyen tiep.
- SnippetPendingQueryService chuyen sang dung SnippetMetricsQueryService thay vi SnippetMetricsService.

Logic, cong thuc, transaction, paging, retry giu nguyen.
SnippetMetricsService: 366 -> 148 dong (facade mong).

Kiem chung:
- :application:compileJava + :application:test + :presentation:test -> BUILD SUCCESSFUL (31 test files PASS).

## 28. Dot 23 - Giai doan 4: Tach TokenStopWordService

Tach isStopWord va tap STOP_WORDS/STOP_WORD_TOKEN_TYPES ra khoi SnippetMetricsService:
- TokenStopWordService moi trong service/snippet.
- SnippetMetricsService giu isStopWord dang facade chuyen tiep.
- SnippetTokenizationService chuyen sang inject TokenStopWordService truc tiep
  (khong con phu thuoc SnippetMetricsService).

Logic va tap stop-word giu nguyen 100%.
SnippetMetricsService: 148 -> 93 dong (facade mong).

Kiem chung:
- :application:compileJava + :application:test + :presentation:test -> BUILD SUCCESSFUL (31 test files PASS).

## 29. Dot 24 - Giai doan 5: Tach SnippetProcessingScheduler

Tach bo lap lich @Scheduled ra khoi SnippetProcessingOrchestrator:
- SnippetProcessingScheduler moi trong usecase/snippet, chi quan ly @Scheduled
  va goi orchestrator.processPendingSnippets().
- SnippetProcessingOrchestrator.processPendingSnippets() khong con @Scheduled.
- @PreDestroy shutdownPostProcessor giu nguyen o orchestrator (quan ly executor).

Khong doi chu ky scheduler hay logic xu ly.
SnippetProcessingOrchestrator: 493 -> 492 dong (chi bo annotation).

Kiem chung:
- :application:compileJava + :application:test + :presentation:test -> BUILD SUCCESSFUL (31 test files PASS).

## 30. Dot 25 - Giai doan 5: Tach SnippetProcessingScheduler

Tach bo lap lich @Scheduled ra khoi orchestrator:
- SnippetProcessingScheduler moi trong usecase/snippet, chi quan ly @Scheduled
  va goi orchestrator.processPendingSnippets().
- Orchestrator.processPendingSnippets() khong con @Scheduled.

Khong doi chu ky scheduler hay logic xu ly.

## 31. Dot 26 - Giai doan 6: Tach ProcessSingleSnippetUseCase va SnippetPostProcessingService

Tach xu ly mot snippet va hau xu ly:
- ProcessSingleSnippetUseCase: toan bo pipeline cho mot snippet trong transaction
  hien tai (metrics, advanced, fingerprint, AST, token, similarity, schedulePostProcessing).
- SnippetPostProcessingService: executor hau xu ly, schedulePostProcessing (afterCommit),
  runTokenCloneDetection, refreshTfidfVectorsAsync, submitPostTask, shutdownPostProcessor (@PreDestroy).
- Orchestrator chi con dieu phoi batch: chon lo, chay transaction tung snippet,
  xac dinh assignment hoan tat, goi token-clone/TF-IDF nen, publish progress done.

Cong thuc, thu tu pipeline, transaction, executor, thu tu xu ly giu nguyen 100%.
SnippetProcessingOrchestrator: 493 -> 329 dong (giam ~33% tu stage 5, tong tu 2382 -> 329).

Kiem chung:
- :application:compileJava + :application:test + :presentation:test -> BUILD SUCCESSFUL (31 test files PASS).
