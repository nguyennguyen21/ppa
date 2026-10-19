
Cấu trúc dự án Clean Architecture + Gradle Multi-modules
Gồm 5 modules :
 - common : Thành phần dùng chung
 - domain : Lõi nghiệp vụ
 - application : Điều phối Use Case
 - infrastructure : Hiện thực công nghệ bên ngoài
 - presentation : giao tiếp với bên ngoài hệ thống
# PPA – Hệ thống phân tích mã nguồn

## 1. Giới thiệu

PPA là dự án được xây dựng bằng Java và Spring Boot, sử dụng Gradle để quản lý quá trình biên dịch, kiểm thử và đóng gói ứng dụng. Repository được tổ chức theo các module nhằm phân tách trách nhiệm giữa các thành phần của hệ thống.

## 2. Môi trường phát triển

- **Java:** Kiểm tra phiên bản bằng `java -version`.
- **Gradle:** Sử dụng Gradle Wrapper đi kèm repository.
- **IDE:** Visual Studio Code hoặc IntelliJ IDEA.
- **Cơ sở dữ liệu:** Cấu hình theo thiết lập thực tế của dự án, nếu cần.

## 3. Lấy mã nguồn

```bash
git clone <URL_REPOSITORY>
cd ppa
```

Thay `<URL_REPOSITORY>` bằng URL GitHub thực tế của repository.

## 4. Build dự án

Trên Windows PowerShell:

```powershell
.\gradlew.bat build
```

Lệnh này thực hiện các tác vụ build được Gradle cấu hình, bao gồm kiểm thử nếu chúng nằm trong luồng build.

## 5. Chạy kiểm thử

```powershell
.\gradlew.bat test
```

Sau khi chạy, kiểm tra kết quả trong Terminal và báo cáo kiểm thử HTML do Gradle tạo ra, nếu có. Với dự án nhiều module, báo cáo có thể nằm trong thư mục `build/reports/tests/test/` của từng module.

## 6. Chạy ứng dụng

Cần xác định module chứa lớp khởi chạy Spring Boot và cấu hình ứng dụng trước khi chạy. Nếu module đó có task `bootRun`, có thể sử dụng:

```powershell
.\gradlew.bat :<ten-module>:bootRun
```

Thay `<ten-module>` bằng tên module thực tế. Nếu dự án yêu cầu cơ sở dữ liệu hoặc dịch vụ bên ngoài, hãy cấu hình chúng trước khi khởi chạy.

## 7. Trạng thái baseline

Trạng thái build, kiểm thử và các vấn đề đã biết được ghi nhận trong báo cáo TH1. Tag `course-baseline` được sử dụng để đánh dấu phiên bản baseline đã được nhóm xác định và kiểm tra.

## 8. Git workflow

Các thay đổi sau baseline được thực hiện trên branch riêng và gửi Pull Request vào `main`. Không commit trực tiếp lên `main`. Mỗi Pull Request cần nêu rõ mục đích, nội dung thay đổi và kết quả kiểm tra phù hợp.
