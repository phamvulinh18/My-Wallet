# Hướng dẫn cài đặt môi trường phát triển (Windows)

Tài liệu này hướng dẫn thiết lập đầy đủ môi trường trên **Windows** để phát triển, build và vận hành dự án **My Wallet**.

---

## 1. Cài đặt JDK 21 LTS

Dự án yêu cầu **Java Development Kit 21 (LTS)** cho cả Backend Spring Boot và Android Gradle build.

1. Tải **Eclipse Temurin JDK 21 (LTS)** bản Windows x64 `.msi` từ [Adoptium](https://adoptium.net/temurin/releases/?version=21).
2. Khi cài đặt, bật tùy chọn thiết lập biến môi trường `JAVA_HOME` và thêm `bin` vào `PATH`.
3. Kiểm tra bằng PowerShell:
   ```powershell
   java -version
   javac -version
   echo $env:JAVA_HOME
   ```
   Kết quả mong đợi hiển thị phiên bản `21.x.x` và `JAVA_HOME` trỏ tới thư mục cài đặt JDK 21 (ví dụ: `C:\Program Files\Eclipse Adoptium\jdk-21.0.12.101-hotspot\`).

---

## 2. Cài đặt Android Studio và Android SDK

1. Tải và cài đặt **Android Studio** từ [developer.android.com/studio](https://developer.android.com/studio).
2. Mở Android Studio -> vào **Settings (Ctrl+Alt+S)** -> **Languages & Frameworks** -> **Android SDK**:
   - Tab **SDK Platforms**: cài đặt Android SDK Platform tương ứng cấu hình `compileSdk` (`android-37.0` hoặc mức SDK phù hợp đã cấu hình trong `android-app/app/build.gradle`).
   - Tab **SDK Tools**: đảm bảo đã cài **Android SDK Build-Tools**, **Android SDK Platform-Tools**, **Android Emulator**.
3. Thiết lập biến môi trường `ANDROID_HOME` (khuyến nghị cho chạy dòng lệnh):
   - Mở **Edit the system environment variables** -> **Environment Variables**.
   - Tạo biến `ANDROID_HOME` với giá trị mặc định thường là:
     `%LOCALAPPDATA%\Android\Sdk` (ví dụ: `C:\Users\<TenNguoiDung>\AppData\Local\Android\Sdk`).
   - Thêm `%ANDROID_HOME%\platform-tools` vào `PATH`.
4. Kiểm tra trong PowerShell:
   ```powershell
   echo $env:ANDROID_HOME
   adb version
   ```

---

## 3. Cài đặt MySQL Server

1. Tải **MySQL Community Server (8.0 LTS hoặc 8.4 LTS)** cho Windows từ [dev.mysql.com/downloads/mysql](https://dev.mysql.com/downloads/mysql/).
2. Trong quá trình cài đặt / cấu hình (`MySQL Configurator`):
   - Chọn cổng mặc định `3306`.
   - Đặt mật khẩu cho tài khoản `root` và lưu ở nơi an toàn (hoặc tạo user riêng cho ứng dụng).
   - Bật tùy chọn chạy MySQL dưới dạng **Windows Service** (ví dụ service `MySQL80` hoặc `MySQL84`).
3. Thêm thư mục `bin` của MySQL Server (ví dụ `C:\Program Files\MySQL\MySQL Server 8.4\bin`) vào biến môi trường `PATH` nếu muốn gọi lệnh `mysql` trực tiếp từ terminal.
4. Kiểm tra:
   ```powershell
   mysql --version
   Get-Service *mysql*
   ```
   > **Lưu ý:** Nếu máy đang dùng môi trường cục bộ như XAMPP (MariaDB) thay cho MySQL Server độc lập, đảm bảo tiến trình database đang chạy trên cổng `3306` hoặc cấu hình tương thích với `mysql-connector-j` và Flyway (`flyway-mysql`). Với ứng dụng có người dùng thực tế và triển khai chuẩn, khuyến nghị dùng **MySQL Server 8.x chính thức**.

---

## 4. Cài đặt MySQL Workbench

1. Tải **MySQL Workbench 8.0 CE** cho Windows từ [dev.mysql.com/downloads/workbench](https://dev.mysql.com/downloads/workbench/).
2. Cài đặt theo trình hướng dẫn mặc định.
3. Mở **MySQL Workbench** -> tạo kết nối mới (`+`) tới `127.0.0.1:3306` với tài khoản đã cấu hình -> nhấn **Test Connection** để xác nhận kết nối thành công.

---

## 5. Cài đặt Maven (tùy chọn)

Thư mục `backend/` đã tích hợp sẵn **Maven Wrapper** (`mvnw.cmd` cho Windows và `mvnw` cho Linux/macOS), do đó bạn **không bắt buộc** cài Maven toàn cục để build dự án.

Nếu vẫn muốn dùng lệnh `mvn` toàn cục:
1. Tải **Apache Maven (Binary zip archive)** từ [maven.apache.org/download.cgi](https://maven.apache.org/download.cgi).
2. Giải nén vào thư mục cố định (ví dụ `C:\Tools\apache-maven-3.9.x`).
3. Thêm biến `MAVEN_HOME` và bổ sung `%MAVEN_HOME%\bin` vào `PATH`.
4. Kiểm tra:
   ```powershell
   mvn -v
   ```

---

## 6. Kiểm tra toàn bộ phiên bản và biến môi trường

Mở một cửa sổ PowerShell mới sau khi thiết lập biến môi trường và chạy:

```powershell
java -version
$env:JAVA_HOME
$env:ANDROID_HOME
git --version
```

Kiểm tra Wrapper của hai module trong thư mục gốc `my-wallet`:

```powershell
# Kiểm tra Maven Wrapper (Backend)
cd backend
.\mvnw.cmd -v

# Kiểm tra Gradle Wrapper (Android)
cd ..\android-app
.\gradlew.bat -v
```

---

## 7. Mở và khởi tạo từng module dự án

### 7.1. Chuẩn bị file môi trường gốc
Tại `my-wallet/`:
```powershell
Copy-Item .env.example .env
```
Mở `.env` và điền `DB_PASSWORD`, `JWT_SECRET` cục bộ (tuyệt đối không commit file `.env`).

### 7.2. Khởi tạo Backend (`backend/`)
- Có thể mở trực tiếp thư mục `my-wallet/backend` bằng IntelliJ IDEA / VS Code (Extension Pack for Java) hoặc dùng terminal:
  ```powershell
  cd my-wallet\backend
  .\mvnw.cmd clean test-compile
  ```
- Maven Wrapper sẽ tự tải các dependency Spring Boot 4.1.2, Spring Security, JPA, Flyway, MySQL Connector và JJWT về `%USERPROFILE%\.m2\repository`.

### 7.3. Khởi tạo Android App (`android-app/`)
1. Mở **Android Studio** -> **Open** -> chọn thư mục `my-wallet/android-app` (không chọn thư mục gốc `my-wallet`).
2. Android Studio sẽ tự động tạo/cập nhật file `android-app/local.properties` chứa `sdk.dir=...` và thực hiện **Gradle Sync**.
3. Hoặc kiểm tra build dòng lệnh (đảm bảo `ANDROID_HOME` hoặc `android-app/local.properties` đã trỏ đúng Android SDK):
   ```powershell
   cd my-wallet\android-app
   .\gradlew.bat assembleDebug
   ```

