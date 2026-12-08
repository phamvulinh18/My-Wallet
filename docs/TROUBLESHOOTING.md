# Hướng dẫn xử lý sự cố thường gặp

Tài liệu tổng hợp nguyên nhân và cách khắc phục nhanh cho các lỗi phổ biến trong quá trình cài đặt và phát triển **My Wallet** trên Windows.

---

## 1. Java chưa được nhận diện (`java is not recognized` / sai phiên bản Java)

**Triệu chứng:**
- Chạy `java -version` báo lỗi không tìm thấy lệnh hoặc hiển thị JDK cũ (Java 8, 11, 17) thay vì **JDK 21**.

**Cách khắc phục:**
1. Kiểm tra đã cài Eclipse Temurin JDK 21 hay chưa (xem [INSTALLATION.md](INSTALLATION.md)).
2. Mở **Environment Variables** trên Windows:
   - Đặt `JAVA_HOME` = đường dẫn thư mục cài JDK 21 (ví dụ `C:\Program Files\Eclipse Adoptium\jdk-21.0.12.101-hotspot`).
   - Đưa `%JAVA_HOME%\bin` lên **trên cùng** trong biến `Path`.
3. Đóng toàn bộ terminal / IDE đang mở và mở lại cửa sổ mới.
4. Trong Android Studio: vào **Settings -> Build, Execution, Deployment -> Build Tools -> Gradle -> Gradle JDK** và chọn JDK 21.

---

## 2. Gradle Sync thất bại

**Triệu chứng:**
- Lỗi `SDK location not found`, `Could not resolve dependencies`, hoặc xung đột phiên bản AGP / Gradle / JDK.

**Cách khắc phục:**
1. **Thiếu đường dẫn Android SDK:**
   - Kiểm tra file `android-app/local.properties` đã có dòng `sdk.dir=C\:\\Users\\<Ten>\\AppData\\Local\\Android\\Sdk` hay chưa, hoặc thiết lập biến môi trường `ANDROID_HOME`.
2. **Lỗi mạng / cache Gradle hỏng:**
   - Kiểm tra kết nối Internet (Gradle cần tải thư viện từ `dl.google.com` và `repo.maven.apache.org`).
   - Chạy lại đồng bộ bỏ qua cache nếu cần:
     ```powershell
     cd my-wallet\android-app
     .\gradlew.bat --refresh-dependencies
     ```
3. **Sai JDK cho Gradle:**
   - Đảm bảo **Gradle JDK** trong Android Studio đang dùng JDK 21.
4. **File không hợp lệ trong thư mục `res/`:**
   - Không đặt file ẩn như `.gitkeep` hoặc file không phải tài nguyên Android vào `app/src/main/res/*` vì trình biên dịch tài nguyên `aapt2` sẽ báo lỗi.

---

## 3. Maven không tải được dependency

**Triệu chứng:**
- Chạy `.\mvnw.cmd` báo `mvn is not recognized` (nếu gọi `mvn` trực tiếp) hoặc lỗi tải từ `repo.maven.apache.org` (`Could not transfer artifact`).

**Cách khắc phục:**
1. Dùng **Maven Wrapper** có sẵn thay cho `mvn` toàn cục:
   ```powershell
   cd my-wallet\backend
   .\mvnw.cmd clean test
   ```
2. Kiểm tra kết nối mạng, proxy công ty hoặc VPN có chặn `https://repo.maven.apache.org` hay không.
3. Nếu từng tải dở gây file `.lastUpdated` lỗi trong local cache, chạy bắt buộc cập nhật lại:
   ```powershell
   .\mvnw.cmd -U dependency:resolve
   ```
4. Nếu vẫn kẹt một artifact bị hỏng trong `%USERPROFILE%\.m2\repository`, xóa thư mục con tương ứng của artifact đó rồi chạy lại `.\mvnw.cmd -U test`.

---

## 4. MySQL `Connection refused`

**Triệu chứng:**
- Spring Boot báo `Communications link failure` / `Connection refused: connect` tới `localhost:3306`.

**Cách khắc phục:**
1. Kiểm tra dịch vụ MySQL đã được cài đặt và đang chạy chưa:
   ```powershell
   Get-Service *mysql*
   ```
   Nếu dịch vụ đang `Stopped`, khởi động lại bằng quyền Administrator hoặc qua ứng dụng **Services** (`services.msc`).
2. Kiểm tra cổng `3306` có đang lắng nghe không:
   ```powershell
   Test-NetConnection -ComputerName localhost -Port 3306
   ```
3. Kiểm tra `DB_HOST` và `DB_PORT` trong `.env` / biến môi trường có khớp với cổng thực tế của MySQL hay không.
4. Nếu trong máy mới chỉ có thư mục cấu hình mà chưa cài xong MySQL Server (hoặc chưa bật server trên cổng `3306`), cần hoàn tất cài đặt MySQL Community Server theo [INSTALLATION.md](INSTALLATION.md).

---

## 5. `Access denied for user` khi kết nối MySQL

**Triệu chứng:**
- Backend hoặc MySQL Workbench báo `Access denied for user 'root'@'localhost' (using password: YES/NO)`.

**Cách khắc phục:**
1. Kiểm tra `DB_USERNAME` và `DB_PASSWORD` đã được nạp vào biến môi trường chưa (lưu ý nếu chạy bằng terminal mới, cần nạp lại `.env` hoặc cấu hình trong Run Configuration của IDE).
2. Xác nhận tài khoản có quyền truy cập từ `localhost` và có đầy đủ quyền trên `my_wallet_db`:
   ```sql
   SHOW GRANTS FOR 'mywallet_user'@'localhost';
   ```
3. Thử đăng nhập trực tiếp bằng **MySQL Workbench** hoặc lệnh `mysql -u <user> -p` để kiểm chứng mật khẩu trước khi chạy Backend.
4. Kiểm tra chắc chắn database `my_wallet_db` đã tồn tại.

---

## 6. Android Emulator không gọi được API Backend

**Triệu chứng:**
- Retrofit báo `Failed to connect to localhost/127.0.0.1:8080` hoặc `CLEARTEXT communication to ... not permitted`.

**Cách khắc phục:**
1. **Dùng sai địa chỉ host trong Emulator:**
   - Không dùng `localhost` hay `127.0.0.1` trong code Android Emulator; phải dùng **`http://10.0.2.2:8080/api/v1/`**.
2. **Backend chưa chạy hoặc chạy sai cổng:**
   - Kiểm tra Backend đã khởi động thành công trên cổng `8080` bằng cách mở `http://localhost:8080` trên trình duyệt Windows.
3. **Chạy trên điện thoại thật:**
   - `10.0.2.2` chỉ hoạt động trên Android Emulator. Trên điện thoại thật, dùng IP LAN của máy Windows hoặc `adb reverse tcp:8080 tcp:8080` (chi tiết tại [CONFIGURATION.md](CONFIGURATION.md)).
4. **Lỗi chặn HTTP (Cleartext traffic):**
   - Kiểm tra `android:usesCleartextTraffic="true"` đã được khai báo trong `AndroidManifest.xml` cho môi trường dev cục bộ.

---

## 7. Port Backend đã được sử dụng (`Port 8080 was already in use`)

**Triệu chứng:**
- Spring Boot dừng khi khởi động với thông báo `Web server failed to start. Port 8080 was already in use`.

**Cách khắc phục:**
1. **Tìm tiến trình đang chiếm cổng 8080 trên Windows:**
   ```powershell
   netstat -ano | findstr :8080
   ```
   Lấy cột `PID` ở cuối dòng, kiểm tra tên tiến trình và tắt nếu là tiến trình cũ bị treo:
   ```powershell
   Get-Process -Id <PID>
   Stop-Process -Id <PID> -Force
   ```
2. **Hoặc đổi cổng chạy Backend:**
   - Đặt biến môi trường `SERVER_PORT=8081` trong `.env` / Run Configuration.
   - Đồng bộ lại cổng mới trong `API_BASE_URL` của `android-app/app/build.gradle`.

