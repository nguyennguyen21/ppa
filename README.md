# PPA – Hệ thống phân tích mã nguồn

## 1. Giới thiệu

PPA là dự án được phát triển bằng Java và Spring Boot, sử dụng Gradle để quản lý quá trình biên dịch, kiểm thử và đóng gói ứng dụng.

**Ghi chú tên viết tắt:** PPA là tên viết tắt của hệ thống/ứng dụng được kiểm thử ở cả giao diện frontend và backend (PPA – Hệ thống phân tích mã nguồn C/C++). Trong các hình minh họa, "PPA" chỉ là tên ứng dụng được đánh giá, không phải tên mô hình học máy hay tên thuật toán.
Dự án áp dụng **Clean Architecture kết hợp Gradle Multi-modules** nhằm phân chia trách nhiệm giữa các thành phần, giảm sự phụ thuộc giữa các lớp và giúp việc bảo trì, mở rộng hệ thống thuận tiện hơn.

## 2. Cấu trúc dự án

Dự án được tổ chức thành 5 module chính:

| Module | Trách nhiệm |
|---|---|
| `common` | Chứa các thành phần dùng chung giữa những module, chẳng hạn các tiện ích hoặc định nghĩa chung. |
| `domain` | Chứa các thực thể, quy tắc và logic nghiệp vụ cốt lõi của hệ thống. |
| `application` | Điều phối các Use Case, kết nối luồng xử lý nghiệp vụ với những thành phần liên quan. |
| `infrastructure` | Hiện thực các công nghệ bên ngoài như cơ sở dữ liệu, repository, dịch vụ AI/ML và các tích hợp kỹ thuật khác theo cấu hình dự án. |
| `presentation` | Tiếp nhận yêu cầu từ bên ngoài và trả kết quả thông qua các thành phần giao tiếp như REST API. |

Mỗi module đảm nhận một nhóm trách nhiệm riêng. Cách tổ chức này giúp phân tách nghiệp vụ khỏi các chi tiết triển khai công nghệ, đồng thời tạo điều kiện cho việc kiểm thử và phát triển từng phần của hệ thống.

## 3. Công nghệ và môi trường phát triển

- **Ngôn ngữ:** Java.
- **Framework:** Spring Boot.
- **Build tool:** Gradle Multi-modules.
- **Kiến trúc:** Clean Architecture.
- **IDE:** Visual Studio Code hoặc IntelliJ IDEA.
- **Cơ sở dữ liệu:** Sử dụng theo cấu hình thực tế của dự án.

Kiểm tra Java:

```powershell
java -version
```

Kiểm tra Gradle Wrapper:

```powershell
.\gradlew.bat --version
```

## 4. Lấy mã nguồn

Clone repository:

```bash
git clone <URL_REPOSITORY>
cd ppa
```

Thay `<URL_REPOSITORY>` bằng URL GitHub thực tế của repository.

## 5. Build dự án

Trên Windows PowerShell, chạy:

```powershell
.\gradlew.bat build
```

Lệnh này thực hiện các tác vụ build được cấu hình trong Gradle, bao gồm biên dịch và các tác vụ kiểm thử thuộc luồng build.

Nếu build thành công, Gradle thường hiển thị:

```text
BUILD SUCCESSFUL
```

Nếu có lỗi, kiểm tra thông báo trong Terminal để xác định module hoặc tác vụ gặp vấn đề.

## 6. Chạy kiểm thử

Chạy các bài kiểm thử được cấu hình trong dự án:

```powershell
.\gradlew.bat test
```

Kiểm tra kết quả trong Terminal. Nếu Gradle tạo báo cáo HTML, báo cáo thường nằm trong thư mục `build/reports/tests/test/` của module tương ứng.

Lưu ý: Kết quả kiểm thử phụ thuộc vào số lượng test hiện có và cấu hình của từng module.

## 7. Chạy ứng dụng

Trước khi chạy, cần xác định module chứa lớp khởi chạy Spring Boot và kiểm tra các cấu hình cần thiết, chẳng hạn thông tin kết nối cơ sở dữ liệu hoặc dịch vụ bên ngoài.

Nếu module có task `bootRun`, sử dụng:

```powershell
.\gradlew.bat :<ten-module>:bootRun
```

Thay `<ten-module>` bằng tên module thực tế chứa ứng dụng Spring Boot. Không chạy lệnh với tên module giả định khi chưa xác minh cấu hình Gradle.

## 8. Baseline dự án

Tag `course-baseline` được sử dụng để đánh dấu phiên bản nền của dự án đã được lựa chọn và kiểm tra trong khuôn khổ bài thực hành TH1.

Trạng thái build, kiểm thử và các vấn đề đã biết được ghi nhận trong báo cáo TH1, làm cơ sở đối chiếu với những thay đổi được thực hiện sau baseline.

## 9. Git workflow

Các thay đổi sau baseline được thực hiện trên branch riêng và gửi Pull Request để xem xét trước khi hợp nhất vào `main`.

Quy trình cơ bản:

1. Tạo branch theo nội dung công việc hoặc Issue.
2. Thực hiện và kiểm tra thay đổi.
3. Commit với thông điệp mô tả rõ mục đích.
4. Push branch lên GitHub.
5. Tạo Pull Request, liên kết Issue liên quan và kiểm tra nội dung thay đổi.
6. Merge Pull Request vào `main` theo quy trình của dự án.

Không commit trực tiếp lên `main` đối với các thay đổi sau baseline theo yêu cầu của bài thực hành TH1.

## 10. Vận hành

- Log ứng dụng: `logs/application.log` (rolling theo `application.yaml`).
- Backup/Restore: xem `docs/runbooks/backup-restore.md` (chỉ thao tác trên DB test).
- Tài liệu kiểm tra và minh chứng TH4: `docs/TH4/`.
- Tối ưu chịu tải (bổ sung, không thay endpoint cũ):
  - Virtual threads (`spring.threads.virtual.enabled=true`), Hikari pool 20, nén gzip cho JSON > 1 KB.
  - Cache TTL in-memory: `ppa.cache.actors-ttl-seconds`, `ppa.cache.similarity-ttl-seconds` (mặc định 15 s); cache tự invalidate sau upload và sau khi tính lại.
  - Phân trang: `GET /api/v1/actors/page?page=0&size=20` (endpoint `GET /api/v1/actors` vẫn trả full list).
  - Batch highlight: `GET /api/v1/ai/highlights?codeIds=1,2,3&threshold=0.5` (tối đa 200 id/lần).
  - Job queue: `POST /api/v1/jobs/analysis` → 202 + `jobId`; xem trạng thái `GET /api/v1/jobs/analysis/{jobId}`; nghe SSE `GET /api/v1/jobs/analysis/{jobId}/events`. Cấu hình `ppa.jobs.poll-interval-ms`, `ppa.jobs.max-concurrent`, `ppa.jobs.max-attempts`.
  - Bảng `analysis_jobs` được tạo tự động (`ddl-auto=update`); bảng `processing_queue` giữ nguyên.
