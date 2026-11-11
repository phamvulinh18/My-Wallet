# Hướng dẫn phát triển, build và kiểm thử

Tài liệu này mô tả các thao tác hằng ngày khi phát triển **My Wallet**, từ chạy Backend, Android App, Admin Web đến đóng gói APK và quy trình Git.

---

## 1. Chạy Backend Spring Boot

### Yêu cầu trước khi chạy
- Đã khởi tạo database `my_wallet_db` trên MySQL (`localhost:3306`).
- Đã thiết lập biến môi trường (`DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_USERNAME`, `DB_PASSWORD`, `JWT_SECRET`, `SERVER_PORT`).

### Lệnh chạy từ terminal (PowerShell)
```powershell
cd my-wallet\backend
.\mvnw.cmd spring-boot:run
```

Hoặc đóng gói file `.jar` thực thi:
```powershell
cd my-wallet\backend
.\mvnw.cmd clean package
java -jar target\my-wallet-backend-0.0.1-SNAPSHOT.jar
```

---

## 2. Chạy trang Admin Web (Thymeleaf)

Trang Admin được tích hợp trực tiếp trong ứng dụng Backend Spring Boot:

1. Khởi chạy Backend như hướng dẫn ở mục 1.
2. Mở trình duyệt và truy cập:
   `http://localhost:8080/admin` (hoặc cổng cấu hình trong `SERVER_PORT`).
3. Các đường dẫn dưới `/admin/**` được bảo vệ bởi Spring Security (xác thực phiên đăng nhập dành cho vai trò quản trị viên khi triển khai module `security` và `admin`).
4. Khi `THYMELEAF_CACHE=false`, chỉnh sửa template trong `backend/src/main/resources/templates/admin/` và tài nguyên trong `static/` có thể tải lại trực tiếp mà không cần build lại toàn bộ ứng dụng.

---

## 3. Chạy Android App

### Cách 1: Dùng Android Studio (khuyến nghị)
1. Mở **Android Studio** -> **Open** -> chọn `my-wallet/android-app`.
2. Chờ **Gradle Sync** hoàn tất.
3. Chọn thiết bị **Android Emulator** (API 26 trở lên) hoặc điện thoại thật đã bật **USB Debugging**.
4. Nhấn **Run (`Shift + F10`)**.

### Cách 2: Cài đặt qua dòng lệnh
```powershell
cd my-wallet\android-app
.\gradlew.bat installDebug
```

> Đảm bảo `API_BASE_URL` trong `android-app/app/build.gradle` phù hợp với môi trường chạy (`10.0.2.2` cho Emulator hoặc IP LAN cho máy thật).

---

## 4. Build file APK

### Build Debug APK (phục vụ kiểm thử)
```powershell
cd my-wallet\android-app
.\gradlew.bat assembleDebug
```
File APK đầu ra nằm tại:
`android-app/app/build/outputs/apk/debug/app-debug.apk`

### Build Release APK (khi phát hành)
```powershell
cd my-wallet\android-app
.\gradlew.bat assembleRelease
```
> Để ký bản Release cho người dùng thực tế, cần cấu hình `signingConfigs` đọc thông tin keystore từ biến môi trường hoặc file thuộc tính nằm ngoài Git (không commit file `.keystore`/`.jks` hay mật khẩu lên repository).

---

## 5. Quy trình thêm chức năng mới

Khi triển khai một tính năng mới (ví dụ `wallets` hoặc `budgets`), thực hiện tuần tự theo luồng End-to-End:

1. **Cơ sở dữ liệu (nếu có thay đổi schema):**
   - Cập nhật script tham chiếu tại `database/schema/` và tạo file Flyway migration mới tại `backend/src/main/resources/db/migration/V{n}__{mota}.sql`.
2. **Backend API (`backend/src/main/java/com/mywallet/modules/<module>/`):**
   - Tạo `Entity` ánh xạ bảng MySQL tương ứng.
   - Tạo `Repository` (`JpaRepository`).
   - Tạo `DTO` Request/Response kèm annotation **Bean Validation** (`@NotNull`, `@NotBlank`, `@Positive`...).
   - Tạo `Service` xử lý logic nghiệp vụ, kiểm tra quyền sở hữu tài nguyên của người dùng hiện tại.
   - Tạo `RestController` theo quy ước trong [docs/API.md](API.md).
3. **Admin Web (nếu tính năng thuộc phạm vi quản trị):**
   - Bổ sung Controller/Service trong `admin/` và giao diện Thymeleaf trong `templates/admin/`.
4. **Android App (`android-app/app/src/main/java/com/mywallet/`):**
   - Khai báo model/DTO trong `models/` và endpoint trong `network/`.
   - Viết `Repository` và `ViewModel` tương ứng.
   - Thiết kế layout XML trong `res/layout/` và màn hình trong `features/<tinh_nang>/`.
5. **Kiểm thử & cập nhật tài liệu:**
   - Viết unit test / integration test cho phần mới thêm và cập nhật `docs/API.md` nếu thêm endpoint mới.

---

## 6. Quy tắc Git và kiểm thử

### Quy tắc Git
- Luôn kiểm tra `git status` trước khi commit để chắc chắn không đưa nhầm `.env`, `local.properties`, file `.apk` hoặc thông tin bí mật lên repo.
- Quy ước tên nhánh:
  - `main`: nhánh ổn định.
  - `develop`: nhánh tích hợp phát triển.
  - `feature/<ten-tinh-nang>`: phát triển chức năng mới (ví dụ `feature/auth-jwt`, `feature/wallet-crud`).
  - `fix/<mo-ta-loi>`: sửa lỗi.
- Viết commit message rõ ràng theo quy ước Conventional Commits:
  `feat(wallets): add create wallet API`, `fix(auth): validate expired refresh token`, `docs: update database guide`.

### Quy tắc kiểm thử
- **Backend:**
  ```powershell
  cd my-wallet\backend
  .\mvnw.cmd test
  ```
  - Tầng Service kiểm thử unit test bằng JUnit 5 (Mockito khi tách biệt DB).
  - Tầng Repository/API kiểm thử tích hợp trên database test riêng trước khi merge.
- **Android:**
  ```powershell
  cd my-wallet\android-app
  .\gradlew.bat testDebugUnitTest
  ```
  - Kiểm thử logic `ViewModel`, `Utils` và parse dữ liệu bằng JUnit 4 trước khi build APK.

