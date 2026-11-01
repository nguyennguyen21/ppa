# Tài liệu Phân tích Dependency - Dự án PPA

> Ngày tạo: 01/11/2026  
> Gradle version: 9.7.1  
> Cấu trúc: Multi-module (5 modules)

---

## 1. Tổng quan Dependency

Dự án **ppa** được tổ chức theo kiến trúc phân lớp (Clean Architecture) với 5 module:

| Module | Vai trò | Số lượng dependency trực tiếp |
|--------|---------|-------------------------------|
| :presentation | Lớp giao diện, HTTP, Security, UI | 11 |
| :application | Lớp ứng dụng, Use Cases | 7 |
| :infrastructure | Lớp hạ tầng, DB, AI, API | 10 |
| :domain | Nghiệp vụ cốt lõi | 2 |
| :common | Tiện ích dùng chung | 0 |

**Công nghệ chính:**
- **Spring Boot**: 4.1.1 (chủ đạo) / 3.2.5 (một số module cũ)
- **Spring Framework**: 7.0.9
- **Spring AI**: 2.0.1 (tích hợp Ollama)
- **Hibernate ORM**: 7.4.5.Final
- **Database**: MySQL 9.7.0 (connector)
- **Build tool**: Gradle 9.7.1

---

## 2. Dependency trực tiếp theo 5 module

### 2.1. Module :presentation
| Dependency | Version |
|------------|---------|
| org.springframework.boot:spring-boot-devtools | 4.1.1 |
| org.springframework.boot:spring-boot-starter-web | 4.1.1 |
| org.springframework.boot:spring-boot-starter-data-jpa | 4.1.1 |
| org.springframework.boot:spring-boot-starter-security | 4.1.1 |
| org.springframework.boot:spring-boot-starter-oauth2-client | 4.1.1 |
| org.springframework.boot:spring-boot-starter-thymeleaf | 4.1.1 |
| org.springframework.boot:spring-boot-starter-validation | 4.1.1 |
| org.springframework.ai:spring-ai-starter-model-ollama | 2.0.1 |
| org.thymeleaf.extras:thymeleaf-extras-springsecurity6 | 3.1.5.RELEASE |
| project :application | - |
| project :infrastructure | - |
| project :common | - |

### 2.2. Module :application
| Dependency | Version |
|------------|---------|
| org.springframework.boot:spring-boot-starter-web | 3.2.5 |
| org.springframework.boot:spring-boot-starter | 3.2.5 |
| org.springframework:spring-tx | 6.1.4 |
| org.springframework.ai:spring-ai-model | 2.0.1 |
| com.fasterxml.jackson.core:jackson-databind | 2.15.4 |
| project :domain | - |
| project :common | - |

### 2.3. Module :infrastructure
| Dependency | Version |
|------------|---------|
| org.springframework.boot:spring-boot-starter-data-jpa | 3.2.0 |
| org.springframework.boot:spring-boot-starter-validation | 3.2.0 |
| org.springframework.boot:spring-boot-starter-restclient | 4.1.1 |
| org.springframework.ai:spring-ai-starter-model-ollama | 2.0.1 |
| org.antlr:antlr4-runtime | 4.13.1 |
| com.mysql:mysql-connector-j | 8.3.0 |
| project :domain | - |
| project :application | - |
| project :common | - |

### 2.4. Module :domain
| Dependency | Version |
|------------|---------|
| jakarta.validation:jakarta.validation-api | 3.1.1 |
| project :common | - |

### 2.5. Module :common
> Module này không có dependency trực tiếp nào, giữ tính độc lập cao.

---

## 3. Dependency gián tiếp quan trọng

Các thư viện quan trọng được kéo vào thông qua transitive dependencies:

| Thư viện | Version | Được kéo bởi |
|----------|---------|--------------|
| org.springframework:spring-core | 7.0.9 | spring-boot |
| org.springframework:spring-context | 7.0.9 | spring-boot |
| org.springframework:spring-web | 7.0.9 | spring-boot-starter-web |
| org.springframework:spring-webmvc | 7.0.9 | spring-boot-starter-web |
| org.springframework.security:spring-security-core | 7.1.1 | spring-boot-starter-security |
| org.hibernate.orm:hibernate-core | 7.4.5.Final | spring-boot-starter-data-jpa |
| org.apache.tomcat.embed:tomcat-embed-core | 11.0.24 | spring-boot-starter-tomcat |
| 	ools.jackson.core:jackson-databind | 3.1.5 | spring-ai, spring-boot-jackson |
| com.fasterxml.jackson.core:jackson-databind | 2.21.5 | spring-boot-starter-json |
| io.netty:netty-* | 4.2.17.Final | reactor-netty (WebClient) |
| io.projectreactor:reactor-core | 3.8.7 | spring-webflux |
| io.micrometer:micrometer-core | 1.17.1 | spring-boot-actuator |
| com.zaxxer:HikariCP | 7.0.2 | spring-boot-starter-jdbc |
| ch.qos.logback:logback-classic | 1.5.38 | spring-boot-starter-logging |
| org.slf4j:slf4j-api | 2.0.18 | logging |
| org.thymeleaf:thymeleaf | 3.1.5.RELEASE | spring-boot-starter-thymeleaf |
| com.nimbusds:nimbus-jose-jwt | 10.9.1 | spring-security-oauth2 |

---

## 4. Phiên bản và nguồn quản lý phiên bản

### 4.1. Các BOM (Bill of Materials) đang được sử dụng
| BOM | Version |
|-----|---------|
| Spring Boot Dependencies | 4.1.1 |
| Spring AI BOM | 2.0.1 |
| Jackson BOM (FasterXML) | 2.21.5 |
| Jackson BOM (tools.jackson) | 3.1.5 |
| Hibernate Platform | 7.4.5.Final |
| Netty BOM | 4.2.17.Final |

### 4.2. Cơ chế quản lý phiên bản hiện tại
- Gradle tự động resolve version conflict theo cơ chế **"highest version wins"**.
- Các version được khai báo trực tiếp trong uild.gradle của từng module.
- **Chưa sử dụng**: Gradle Version Catalog (libs.versions.toml) để quản lý tập trung.

---

## 5. Phân tích xung đột phiên bản

Gradle đã tự động resolve các xung đột sau (ký hiệu -> trong output):

### 5.1. Xung đột Spring Boot (NGHIÊM TRỌNG)
| Module khai báo | Version gốc | Version được chọn |
|-----------------|-------------|-------------------|
| :application | 3.2.5 | **4.1.1** |
| :infrastructure (data-jpa) | 3.2.0 | **4.1.1** |
| :infrastructure (validation) | 3.2.0 | **4.1.1** |

### 5.2. Xung đột Spring Framework
| Dependency | Version gốc | Version được chọn |
|------------|-------------|-------------------|
| spring-tx | 6.1.4 | **7.0.9** |
| spring-web | 6.1.6 | **7.0.9** |
| spring-webmvc | 6.1.6 | **7.0.9** |

### 5.3. Xung đột Jackson (CẨN TRỌNG)
Hai major version của Jackson cùng tồn tại:
- **Jackson 2.x** (com.fasterxml.jackson): 2.21.5 - dùng bởi spring-boot-starter-json
- **Jackson 3.x** (	ools.jackson.core): 3.1.5 - dùng bởi spring-ai

> ⚠️ Jackson 3.x đổi hoàn toàn package name, không xung đột trực tiếp nhưng làm tăng kích thước classpath.

### 5.4. Xung đột Database
| Dependency | Version gốc | Version được chọn |
|------------|-------------|-------------------|
| mysql-connector-j | 8.3.0 | **9.7.0** |
| hibernate-core | 6.3.1.Final | **7.4.5.Final** |

### 5.5. Xung đột Server
| Dependency | Version gốc | Version được chọn |
|------------|-------------|-------------------|
| 	omcat-embed-core | 10.1.20 | **11.0.24** |

---

## 6. Đánh giá rủi ro

| Mức độ | Vấn đề | Ảnh hưởng |
|--------|--------|-----------|
| 🔴 **CAO** | Spring Boot 3.2.x và 4.1.1 khai báo lẫn lộn | Có thể gây lỗi runtime do API breaking changes giữa major versions |
| 🔴 **CAO** | Module :application khai báo Spring Boot 3.2.5 nhưng runtime dùng 4.1.1 | Code viết theo API cũ có thể không tương thích |
| 🟡 **TRUNG BÌNH** | Hai major version của Jackson cùng tồn tại | Tăng dung lượng build, khó bảo trì |
| 🟡 **TRUNG BÌNH** | MySQL connector upgrade từ 8.x lên 9.x | Cần kiểm tra compatibility với MySQL server đang dùng |
| 🟡 **TRUNG BÌNH** | Hibernate 6.x → 7.x | Một số API cũ có thể bị deprecated |
| 🟢 **THẤP** | Tomcat 10.x → 11.x | Spring Boot 4.1.1 đã test kỹ với Tomcat 11 |
| 🟢 **THẤP** | Module :domain và :common sạch | Tuân thủ tốt Clean Architecture |

---

## 7. Đề xuất xử lý

### 7.1. Ưu tiên cao (làm ngay)

**1. Đồng bộ Spring Boot version về 4.1.1 cho tất cả module**

Cập nhật uild.gradle của :application và :infrastructure:
\\\groovy
// Thay vì khai báo version cụ thể, dùng Spring Boot BOM
plugins {
    id 'org.springframework.boot' version '4.1.1'
    id 'io.spring.dependency-management' version '1.1.7'
}
\\\

**2. Sử dụng Gradle Version Catalog**

Tạo file gradle/libs.versions.toml:
\\\	oml
[versions]
spring-boot = "4.1.1"
spring-ai = "2.1.0"
jackson = "2.21.5"
mysql = "9.7.0"
hibernate = "7.4.5.Final"

[libraries]
spring-boot-starter-web = { module = "org.springframework.boot:spring-boot-starter-web" }
spring-boot-starter-data-jpa = { module = "org.springframework.boot:spring-boot-starter-data-jpa" }
# ... các dependency khác
\\\

### 7.2. Ưu tiên trung bình

**3. Thống nhất Jackson version**
- Nếu Spring AI 2.0.1 bắt buộc dùng Jackson 3.x → giữ nguyên
- Nếu không, consider downgrade Spring AI hoặc dùng Jackson 2.x nhất quán

**4. Kiểm tra MySQL compatibility**
\\\ash
# Kiểm tra version MySQL server đang chạy
mysql --version
# Đảm bảo tương thích với connector 9.7.0
\\\

**5. Enable Configuration Cache**
\\\properties
# gradle.properties
org.gradle.configuration-cache=true
\\\

### 7.3. Ưu tiên thấp

**6. Resolve Gradle deprecation warnings**
- Chạy \./gradlew --warning-mode all\ để xem chi tiết
- Cập nhật các plugin/plugin DSL cũ

---

## 8. Kết quả kiểm tra Gradle

### 8.1. Trạng thái build
\\\
BUILD SUCCESSFUL in ~1s
5 actionable tasks: 5 executed
\\\

### 8.2. Cảnh báo từ Gradle
- ⚠️ **Deprecated Gradle features**: Một số tính năng sẽ bị loại bỏ trong Gradle 10
- 💡 **Configuration cache**: Chưa bật - khuyến nghị bật để tăng tốc build
- 💡 **Problems report**: Có sẵn tại \uild/reports/problems/problems-report.html\

### 8.3. Lệnh kiểm tra đã thực hiện
\\\powershell
# Kiểm tra dependency của root project
.\gradlew dependencies

# Kiểm tra dependency của từng module
.\gradlew :presentation:dependencies --configuration runtimeClasspath
.\gradlew :application:dependencies --configuration runtimeClasspath
.\gradlew :infrastructure:dependencies --configuration runtimeClasspath
.\gradlew :domain:dependencies --configuration runtimeClasspath
.\gradlew :common:dependencies --configuration runtimeClasspath

# Xuất toàn bộ ra file
.\gradlew :presentation:dependencies :application:dependencies :infrastructure:dependencies :domain:dependencies :common:dependencies > docs\dependencies-raw.txt
\\\

### 8.4. File tài liệu đã tạo
- ✅ \docs/dependencies.md\ - Tài liệu này
- ✅ \docs/dependencies-raw.txt\ - Output thô từ Gradle để tra cứu chi tiết

---

## Phụ lục: Sơ đồ phụ thuộc giữa các module




---

## Phụ lục: Sơ đồ phụ thuộc giữa các module

### A. Sơ đồ trực quan (Mermaid)

```mermaid
flowchart TB
    subgraph LOP_GIAO_DIEN[" Lớp giao diện"]
        PRESENTATION[":presentation<br/><i>Web, Security, OAuth2, Thymeleaf</i>"]
    end

    subgraph LOP_UNG_DUNG[" Lớp ứng dụng"]
        APPLICATION[":application<br/><i>Use Cases, Services</i>"]
    end

    subgraph LOP_HA_TANG["🔧 Lớp hạ tầng"]
        INFRASTRUCTURE[":infrastructure<br/><i>JPA, MySQL, AI Ollama, REST</i>"]
    end

    subgraph LOP_NGHIEP_VU[" Lớp nghiệp vụ"]
        DOMAIN[":domain<br/><i>Entities, Business Rules</i>"]
    end

    subgraph LOP_DUNG_CHUNG[" Lớp dùng chung"]
        COMMON[":common<br/><i>Utilities, Constants</i>"]
    end

    PRESENTATION --> APPLICATION
    PRESENTATION --> INFRASTRUCTURE
    PRESENTATION --> COMMON
    INFRASTRUCTURE --> APPLICATION
    INFRASTRUCTURE --> DOMAIN
    INFRASTRUCTURE --> COMMON
    APPLICATION --> DOMAIN
    APPLICATION --> COMMON
    DOMAIN --> COMMON

    style LOP_GIAO_DIEN fill:#e3f2fd,stroke:#1976d2
    style LOP_UNG_DUNG fill:#fff3e0,stroke:#f57c00
    style LOP_HA_TANG fill:#f3e5f5,stroke:#7b1fa2
    style LOP_NGHIEP_VU fill:#e8f5e9,stroke:#388e3c
    style LOP_DUNG_CHUNG fill:#fafafa,stroke:#616161


```
**Quy tắc phụ thuộc:**
- :presentation → tất cả module còn lại
- :infrastructure → :domain, :application, :common
- :application → :domain, :common
- :domain → :common
- :common → không phụ thuộc module nào

---

*Tài liệu được tạo tự động từ output Gradle dependencies. Cập nhật lại khi thay đổi build.gradle.*

# Dependency Documentation

Tài liệu này tổng hợp các dependencies trực tiếp (direct dependencies) của từng module trong dự án `ppa`, dựa trên cấu hình `runtimeClasspath`.

## Module Dependencies

### 1. `:presentation`
| Dependency | Version |
|------------|---------|
| `project :application` | - |
| `project :common` | - |
| `project :infrastructure` | - |
| `org.springframework.boot:spring-boot-devtools` | 4.1.1 |
| `org.springframework.boot:spring-boot-starter-web` | 4.1.1 |
| `org.springframework.boot:spring-boot-starter-data-jpa` | 4.1.1 |
| `org.springframework.boot:spring-boot-starter-security` | 4.1.1 |
| `org.springframework.boot:spring-boot-starter-oauth2-client` | 4.1.1 |
| `org.springframework.boot:spring-boot-starter-thymeleaf` | 4.1.1 |
| `org.springframework.boot:spring-boot-starter-validation` | 4.1.1 |
| `org.springframework.ai:spring-ai-starter-model-ollama` | 2.0.1 |
| `org.thymeleaf.extras:thymeleaf-extras-springsecurity6` | 3.1.5.RELEASE |

### 2. `:application`
| Dependency | Version |
|------------|---------|
| `project :domain` | - |
| `project :common` | - |
| `org.springframework.boot:spring-boot-starter-web` | 3.2.5 |
| `org.springframework.boot:spring-boot-starter` | 3.2.5 |
| `org.springframework:spring-tx` | 6.1.4 |
| `org.springframework.ai:spring-ai-model` | 2.0.1 |
| `com.fasterxml.jackson.core:jackson-databind` | 2.15.4 |

### 3. `:infrastructure`
| Dependency | Version |
|------------|---------|
| `project :domain` | - |
| `project :application` | - |
| `project :common` | - |
| `org.springframework.boot:spring-boot-starter-data-jpa` | 3.2.0 |
| `org.springframework.boot:spring-boot-starter-validation` | 3.2.0 |
| `org.springframework.boot:spring-boot-starter-restclient` | 4.1.1 |
| `org.springframework.ai:spring-ai-starter-model-ollama` | 2.0.1 |
| `org.antlr:antlr4-runtime` | 4.13.1 |
| `com.mysql:mysql-connector-j` | 8.3.0 |

### 4. `:domain`
| Dependency | Version |
|------------|---------|
| `project :common` | - |
| `jakarta.validation:jakarta.validation-api` | 3.1.1 |

### 5. `:common`
| Dependency | Version |
|------------|---------|
| *(No direct dependencies)* | - |

---
*Lưu ý: Các phiên bản có dấu `->` trong output của Gradle cho thấy xung đột phiên bản, Gradle đã tự động chọn phiên bản được hiển thị. Các transitive dependencies (phụ thuộc gián tiếp) đã được ẩn đi để bảng được gọn gàng.*