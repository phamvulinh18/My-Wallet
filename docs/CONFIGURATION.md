# Hướng dẫn cấu hình hệ thống

Tài liệu này mô tả chi tiết cách cấu hình Backend Spring Boot, MySQL, JWT và kết nối API từ ứng dụng Android cho **My Wallet**.

> **Nguyên tắc bảo mật:** Không lưu mật khẩu thật, API key hoặc `JWT_SECRET` thực tế vào mã nguồn hay tài liệu. Luôn cấu hình thông qua biến môi trường hoặc file `.env` cục bộ (đã được liệt kê trong `.gitignore`).

---

## 1. Cấu hình biến môi trường (`.env`)

File mẫu nằm tại `my-wallet/.env.example`. Hãy sao chép thành `my-wallet/.env`:

```powershell
Copy-Item .env.example .env
```

Các biến được hỗ trợ:

| Biến môi trường | Ý nghĩa | Giá trị mẫu (không phải secret thật) |
|---|---|---|
| `SERVER_PORT` | Cổng chạy Backend Spring Boot | `8080` |
| `THYMELEAF_CACHE` | Bật/tắt cache giao diện Admin Thymeleaf (`false` khi dev) | `false` |
| `UPLOAD_DIR` | Thư mục lưu tệp tải lên cục bộ (avatar, ảnh hóa đơn) | `uploads` |
| `DB_HOST` | Địa chỉ máy chủ MySQL | `localhost` |
| `DB_PORT` | Cổng MySQL | `3306` |
| `DB_NAME` | Tên database của dự án | `my_wallet_db` |
| `DB_USERNAME` | Tên tài khoản MySQL | `root` |
| `DB_PASSWORD` | Mật khẩu tài khoản MySQL | *(điền giá trị thực tế trong `.env`)* |
| `JWT_SECRET` | Khóa bí mật ký token JWT (tối thiểu 32 ký tự / 256 bit) | *(tạo chuỗi ngẫu nhiên bảo mật)* |
| `JWT_EXPIRATION_MS` | Thời hạn Access Token (ms) | `86400000` (24 giờ) |
| `JWT_REFRESH_EXPIRATION_MS` | Thời hạn Refresh Token (ms) | `604800000` (7 ngày) |

### Nạp biến môi trường trong PowerShell trước khi chạy Backend
Spring Boot mặc định đọc biến môi trường hệ điều hành. Nếu dùng `.env`, bạn có thể nạp nhanh vào session PowerShell hiện tại:

```powershell
Get-Content .env | Where-Object { $_ -and $_ -notmatch '^#' } | ForEach-Object {
    $name, $value = $_ -split '=', 2
    [System.Environment]::SetEnvironmentVariable($name.Trim(), $value.Trim(), "Process")
}
```

Hoặc cấu hình trực tiếp trong **Environment Variables** của Run Configuration trên IntelliJ IDEA / VS Code.

---

## 2. Cấu hình `application.yml`

File cấu hình chính nằm tại `backend/src/main/resources/application.yml`:

- `server.port`: đọc từ `${SERVER_PORT:8080}`.
- `spring.datasource.url`: ghép động `DB_HOST`, `DB_PORT`, `DB_NAME` với tham số `serverTimezone=Asia/Ho_Chi_Minh&characterEncoding=UTF-8`.
- `spring.jpa.hibernate.ddl-auto`: đặt `validate` để Hibernate kiểm tra tính khớp với schema do **Flyway** quản lý, tránh tự ý sửa bảng ngoài migration.
- `spring.jpa.open-in-view`: đặt `false` để tránh giữ kết nối DB ở tầng Controller/View.
- `spring.flyway`: bật `enabled: true`, đọc các script migration tại `classpath:db/migration`.
- `spring.thymeleaf`: phục vụ giao diện Admin tại `classpath:/templates/` (mặc định `templates/admin/`).
- `spring.servlet.multipart`: giới hạn kích thước upload (`max-file-size: 5MB`, `max-request-size: 10MB`).

---

## 3. Cấu hình kết nối MySQL

1. Đảm bảo dịch vụ MySQL đang chạy trên `localhost:3306`.
2. Tạo database `my_wallet_db` với charset `utf8mb4` và collation `utf8mb4_unicode_ci`.
3. Khuyến nghị tạo tài khoản riêng cho ứng dụng thay vì dùng `root` ở môi trường thực tế, cấp quyền đầy đủ trên `my_wallet_db.*`.
4. Đặt `DB_USERNAME` và `DB_PASSWORD` trong `.env` khớp với tài khoản đã tạo.

---

## 4. Cấu hình JWT

Backend sử dụng thư viện `io.jsonwebtoken` (`jjwt` 0.13.0) kết hợp Spring Security:

- Khóa ký `app.jwt.secret` nhận giá trị từ biến môi trường `JWT_SECRET`.
- Thuật toán HMAC-SHA (`HS256`) yêu cầu độ dài khóa tối thiểu **256 bit (32 byte)**. Có thể sinh chuỗi Base64/hex ngẫu nhiên bằng PowerShell:
  ```powershell
  [Convert]::ToBase64String((1..32 | ForEach-Object { Get-Random -Minimum 0 -Maximum 256 }))
  ```
- Không đặt `JWT_SECRET` trực tiếp trong `application.yml` hoặc commit lên Git.
- Access Token dùng để xác thực API (`Authorization: Bearer <token>`), Refresh Token dùng để cấp lại Access Token khi hết hạn (sẽ triển khai ở giai đoạn viết module `auth`).

---

## 5. Cấu hình cổng chạy Backend

Mặc định Backend lắng nghe tại cổng `8080`. Để đổi sang cổng khác (ví dụ `8081`):

- Cập nhật `SERVER_PORT=8081` trong biến môi trường hoặc `.env`.
- Cập nhật lại cổng tương ứng trong `API_BASE_URL` của `android-app/app/build.gradle`.

---

## 6. Cấu hình URL API cho Android Emulator và điện thoại thật

Cấu hình hiện tại nằm trong `android-app/app/build.gradle` thông qua `buildConfigField`:

```groovy
buildConfigField "String", "API_BASE_URL", "\"http://10.0.2.2:8080/api/v1/\""
```

### Trường hợp 1: Chạy trên Android Emulator
- Trong Android Emulator, `localhost` / `127.0.0.1` trỏ về chính máy ảo Android, **không** trỏ về máy tính host.
- Sử dụng **`http://10.0.2.2:8080/api/v1/`** để Emulator gọi tới Backend đang chạy ở `localhost:8080` trên Windows.

### Trường hợp 2: Chạy trên điện thoại Android thật
1. Kết nối điện thoại và máy tính chạy Backend vào **cùng mạng Wi-Fi / LAN**.
2. Kiểm tra địa chỉ IPv4 của máy tính Windows:
   ```powershell
   ipconfig
   ```
   Ví dụ tìm thấy IPv4 Address là `192.168.1.15`.
3. Đảm bảo **Windows Defender Firewall** cho phép kết nối vào cổng `8080`.
4. Cập nhật `API_BASE_URL` thành `http://192.168.1.15:8080/api/v1/` (hoặc cấu hình theo `buildType` / `productFlavor`).
5. *Hoặc* dùng USB debugging với `adb reverse`:
   ```powershell
   adb reverse tcp:8080 tcp:8080
   ```
   Khi dùng `adb reverse`, thiết bị thật có thể gọi `http://127.0.0.1:8080/api/v1/`.

### Lưu ý bảo mật HTTP / HTTPS
- `android-app/app/src/main/AndroidManifest.xml` tạm thời bật `android:usesCleartextTraffic="true"` để phục vụ kiểm thử nội bộ qua HTTP (`10.0.2.2` / mạng LAN).
- Khi phát hành bản production cho người dùng thực tế, cần chuyển Backend sang **HTTPS**, cập nhật `API_BASE_URL` sang `https://...` và đặt `android:usesCleartextTraffic="false"` (hoặc cấu hình `network_security_config.xml`).

