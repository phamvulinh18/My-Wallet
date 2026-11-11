# My Wallet – Ứng dụng quản lý thu chi cá nhân

**My Wallet** là hệ thống quản lý thu chi cá nhân gồm ứng dụng di động Android (Java), máy chủ Backend RESTful API (Java Spring Boot), trang quản trị Admin Web (Thymeleaf) và cơ sở dữ liệu MySQL (`my_wallet_db`).

> **Trạng thái hiện tại:** Dự án đã hoàn tất bước khởi tạo cấu trúc thư mục, cấu hình build cơ bản và tài liệu hướng dẫn. Chưa triển khai logic nghiệp vụ, schema SQL chi tiết và giao diện chức năng hoàn chỉnh.

---

## Mục tiêu dự án

- Giúp người dùng theo dõi thu nhập, chi tiêu, chuyển tiền giữa các ví và kiểm soát ngân sách theo danh mục một cách trực quan.
- Cung cấp kiến trúc tách biệt rõ ràng giữa **Android Mobile App** (MVVM + Retrofit), **Backend REST API** (Spring Boot + Spring Security + JWT) và **Admin Web** (Spring Boot + Thymeleaf).
- Đảm bảo khả năng mở rộng theo module, bảo mật thông tin người dùng và đồng bộ dữ liệu tập trung trên MySQL.

---

## Công nghệ sử dụng

| Thành phần | Công nghệ |
|---|---|
| Ngôn ngữ chính | Java (JDK 21 LTS) |
| Android Mobile | Java + Android SDK (XML, MVVM, Retrofit 2, ViewBinding) |
| IDE Android | Android Studio |
| Backend API | Java + Spring Boot 4.1.2 (Web MVC, Spring Data JPA / Hibernate, Bean Validation) |
| Bảo mật | Spring Security + JWT (`jjwt`) |
| Migration DB | Flyway (`flyway-mysql`) |
| Cơ sở dữ liệu | MySQL (`my_wallet_db`) |
| Quản lý DB | MySQL Workbench |
| Admin Web | Spring Boot + Thymeleaf + HTML/CSS/JavaScript |
| Công cụ build | Gradle Wrapper (`android-app`), Maven Wrapper (`backend`) |

---

## Chức năng hệ thống

### Người dùng (User – Android App)
- Đăng ký, đăng nhập, đăng xuất (xác thực JWT).
- Quản lý thông tin cá nhân và ảnh đại diện (avatar).
- Quản lý ví tiền và đơn vị tiền tệ.
- Quản lý danh mục thu / chi.
- Quản lý giao dịch thu, chi và chuyển tiền (hỗ trợ đính kèm hình ảnh hóa đơn).
- Quản lý ngân sách chi tiêu.
- Thống kê và báo cáo thu chi.
- Nhận thông báo từ hệ thống.
- Gửi đánh giá ứng dụng.

### Quản trị viên (Admin – Web Thymeleaf)
- Đăng nhập hệ thống quản trị.
- Dashboard tổng quan hệ thống.
- Quản lý người dùng.
- Quản lý danh mục hệ thống.
- Quản lý tiền tệ.
- Quản lý đánh giá và phản hồi người dùng.

> Hệ thống không triển khai các phân hệ khoản vay, đầu tư hoặc tiết kiệm.

---

## Tổng quan cấu trúc thư mục

```text
my-wallet/
├── android-app/        # Ứng dụng Android (Java, MVVM, XML, Retrofit, Gradle)
├── backend/            # RESTful API & Admin Web (Spring Boot, Maven, Flyway)
├── database/           # Tài nguyên DB: schema SQL tham chiếu, seed data, diagrams
├── docs/               # Bộ tài liệu cài đặt, cấu hình, DB, API và phát triển
├── .env.example        # Mẫu biến môi trường (không chứa mật khẩu thật)
├── .gitignore          # Cấu hình bỏ qua file build và thông tin nhạy cảm
└── README.md           # Tài liệu tổng quan dự án
```

Chi tiết vai trò từng thư mục và quy ước package xem tại [docs/PROJECT_STRUCTURE.md](docs/PROJECT_STRUCTURE.md).

---

## Hướng dẫn chạy nhanh

1. **Kiểm tra JDK 21:**
   ```powershell
   java -version
   ```
2. **Tạo file biến môi trường:**
   Sao chép `.env.example` thành `.env` tại thư mục gốc `my-wallet/` và cập nhật `DB_PASSWORD`, `JWT_SECRET`.
3. **Khởi tạo database `my_wallet_db` trên MySQL** (xem [docs/DATABASE.md](docs/DATABASE.md)).
4. **Kiểm tra build Backend (dùng Maven Wrapper đi kèm):**
   ```powershell
   cd backend
   .\mvnw.cmd test
   ```
5. **Chạy Backend (sau khi cấu hình biến môi trường và MySQL):**
   ```powershell
   cd backend
   .\mvnw.cmd spring-boot:run
   ```
6. **Build Android App (dùng Gradle Wrapper đi kèm hoặc mở trong Android Studio):**
   ```powershell
   cd android-app
   .\gradlew.bat assembleDebug
   ```

---

## Tài liệu chi tiết

- [Hướng dẫn cài đặt môi trường (INSTALLATION.md)](docs/INSTALLATION.md)
- [Hướng dẫn cấu hình hệ thống (CONFIGURATION.md)](docs/CONFIGURATION.md)
- [Thiết kế và thiết lập cơ sở dữ liệu (DATABASE.md)](docs/DATABASE.md)
- [Quy ước REST API và JWT (API.md)](docs/API.md)
- [Cấu trúc thư mục và quy tắc module (PROJECT_STRUCTURE.md)](docs/PROJECT_STRUCTURE.md)
- [Hướng dẫn phát triển và kiểm thử (DEVELOPMENT.md)](docs/DEVELOPMENT.md)
- [Xử lý sự cố thường gặp (TROUBLESHOOTING.md)](docs/TROUBLESHOOTING.md)

