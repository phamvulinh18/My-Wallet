# BÁO CÁO PHÂN HỆ HỆ THỐNG MY WALLET

Tài liệu tổng hợp kiến trúc và hoạt động thực tế của hệ thống **My Wallet** theo mô hình **Client – Server – Database**, trình bày theo đúng 5 phần:

1. Giới thiệu phân hệ (nhóm chức năng)
2. Chức năng theo phân hệ
3. Mô đun thực hiện
4. Luồng chính xử lý
5. Hoạt động trên Client kết nối đến Server, Database

---

## 1. Giới thiệu phân hệ (Nhóm chức năng)

Hệ thống **My Wallet** được chia thành **6 phân hệ chính** phục vụ quản lý tài chính cá nhân đa thiết bị và giám sát tập trung Client-to-Server:

1. **Phân hệ Xác thực & Khởi tạo hồ sơ (Auth & Onboarding)**: Quản lý đăng ký, đăng nhập, cấp phiên làm việc JWT, thiết lập thông tin cá nhân ban đầu (họ tên, ảnh đại diện, tiền tệ, ngôn ngữ) và phân quyền `USER` / `ADMIN`.
2. **Phân hệ Giao dịch, Chụp hóa đơn & Định vị (Transactions & Receipt)**: Theo dõi thu/chi theo ngày – tuần – tháng, nhập nhanh hàng loạt, chụp hoặc chọn ảnh hóa đơn kèm vị trí bản đồ, tìm kiếm/lọc và xem chi tiết giao dịch.
3. **Phân hệ Ví tiền & Ngân sách (Wallets & Budgets)**: Quản lý nhiều nguồn tiền (`Wallet`, `Bank`, ví điện tử), chuyển tiền qua lại giữa các ví và đặt hạn mức chi tiêu theo danh mục.
4. **Phân hệ Thống kê & Bản đồ chi tiêu (Analytics & Map)**: Tổng hợp cơ cấu chi tiêu theo danh mục bằng biểu đồ, so sánh kỳ trước và trực quan hóa địa điểm chi tiêu trên bản đồ.
5. **Phân hệ Hồ sơ cá nhân & Tương tác (Profile, Notifications & Reviews)**: Cập nhật hồ sơ, tải/đổi ảnh đại diện đồng bộ đa nền tảng, đổi mật khẩu, xem thông báo từ quản trị viên, đồng bộ dữ liệu và đánh giá ứng dụng.
6. **Phân hệ Quản trị & Giám sát Client-to-Server (Admin Portal & Telemetry)**: Giám sát kết nối thiết bị/Web theo thời gian thực, lọc nhật ký hoạt động đa kênh (`Trên App`, `Trên Web`, `Lịch sử truy cập`, `Thao tác dữ liệu`, `Hệ thống`), quản lý toàn bộ người dùng và danh mục hệ thống.

---

## 2. Chức năng theo phân hệ

| STT | Phân hệ | Chức năng chi tiết |
|---|---|---|
| 1 | **Xác thực & Khởi tạo hồ sơ** | - Màn hình chào Splash Video (`SplashVideoActivity`).<br>- Đăng ký tài khoản mới (`POST /api/v1/auth/register`) kèm tự động tạo 2 ví mặc định (`Wallet` tiền mặt, `Bank` ngân hàng).<br>- Đăng nhập bằng `username` hoặc `email` (`POST /api/v1/auth/login`), cấp `accessToken` và `refreshToken`, lưu phiên trong `AuthSessionManager`.<br>- Khởi tạo hồ sơ ban đầu: ảnh đại diện, tên hiển thị, tiền tệ (`VND`, `USD`, ...), ngôn ngữ hiển thị/giọng nói (`PUT /api/v1/users/me/onboarding`). |
| 2 | **Giao dịch, Hóa đơn & Định vị** | - Trang chủ (`HomeActivity`) hiển thị lời chào tự động theo giờ Việt Nam (`Asia/Ho_Chi_Minh`), tổng Thu/Chi, bộ lọc tài khoản (`Tất cả`, `Wallet`, `Bank`), lịch tuần và lịch tháng.<br>- Chụp ảnh hóa đơn / chọn từ thư viện (`CameraActivity`) -> xác nhận & gắn danh mục, ví, vị trí GPS (`PostCaptureActivity`).<br>- Nhập nhiều giao dịch cùng lúc (`BatchInputActivity`).<br>- Tìm kiếm, lọc thời gian, loại thu/chi, ví, danh mục (`TransactionBrowseActivity`) và xem/xóa chi tiết giao dịch kèm ảnh hóa đơn (`TransactionDetailActivity`). |
| 3 | **Ví tiền & Ngân sách** | - Xem tổng số dư toàn bộ ví, tổng thu, tổng chi trên màn hình Ví & Ngân sách (`WalletsActivity`).<br>- Tạo ví tiền mới với loại `CASH`, `BANK`, `EWALLET` (`POST /api/v1/wallets`).<br>- Chuyển tiền giữa 2 ví bằng Bottom Sheet trực quan (`POST /api/v1/wallets/transfer`), tự động cập nhật số dư nguồn/đích và ghi nhận lịch sử giao dịch.<br>- Thiết lập, theo dõi tiến độ và xóa hạn mức ngân sách theo danh mục/tháng (`GET/POST /api/v1/budgets`, `DELETE /api/v1/budgets/{id}`). |
| 4 | **Thống kê & Bản đồ chi tiêu** | - Lọc dữ liệu theo **Tuần / Tháng / Năm** và theo nguồn tiền (`ALL` / `Wallet` / `Bank`) tại `AnalyticsActivity`.<br>- Vẽ biểu đồ tròn `DonutChartView` phân bổ chi tiêu theo danh mục (theo số tiền hoặc phần trăm) và danh sách top giao dịch.<br>- Hiển thị các điểm đã chi tiêu trên `SpendingMapView` và mở bản đồ toàn màn hình tại `FullMapActivity`. |
| 5 | **Hồ sơ, Thông báo & Đánh giá** | - Tải/đổi ảnh đại diện trực tiếp từ Camera hoặc Thư viện (`POST /api/v1/users/me/avatar`), nén gọn sang Data URL (`data:image/jpeg;base64,...`) hiển thị đồng bộ trên Home, Profile, Web Admin và Log.<br>- Sửa tên hiển thị, tiền tệ mặc định; đổi mật khẩu an toàn với BCrypt (`PUT /api/v1/users/me/password`).<br>- Đọc thông báo từ hệ thống (`GET /api/v1/notifications`, `PUT /api/v1/notifications/{id}/read`), đồng bộ dữ liệu thủ công và gửi đánh giá sao/nhận xét (`POST /api/v1/reviews`). |
| 6 | **Quản trị & Giám sát C2S** | - **Chương trình Desktop TCP Server thuần (`TcpServerDesktopFrame` - Java Swing, KHÔNG qua trình duyệt Web)** chạy `ServerSocket` cổng `9090` (`socket() -> bind() -> listen() -> accept() -> read() -> write() -> close()`), **Cổng Client TCP (`TcpClientActivity` - `java.net.Socket`)** và hỗ trợ song song **Web Admin** (`GET /admin`, `index.html`) + **App Admin Android** (`AdminActivity`, chỉ mở với tài khoản `ROLE_ADMIN`).<br>- Sơ đồ luồng `Thiết bị (App · Web) → Máy chủ (Trung tâm) → Lưu trữ (An toàn)` và theo dõi thiết bị đang Online / Chờ phản hồi kèm nút **Ngắt & Khóa phiên** (`POST /api/v1/admin/connections/{connectionId}/kick`).<br>- Luồng nhật ký thời gian thực phân tách 6 tab lọc (`Tất cả`, `Trên App`, `Trên Web`, `Lịch sử truy cập`, `Thao tác dữ liệu`, `Hệ thống`), hiển thị avatar người thực hiện và ngăn chi tiết.<br>- CRUD toàn bộ người dùng (tạo mới, khóa/mở khóa, cấp/hạ quyền `ADMIN`, gửi thông báo riêng, xóa) và CRUD danh mục toàn hệ thống. |

---

## 3. Mô đun thực hiện

### 3.1. Phía Android Client (`android-app/app/src/main/java/com/mywallet/`)

| Nhóm mô đun | Thành phần / File thực hiện | Vai trò |
|---|---|---|
| **Màn hình (UI Activities)** | `SplashVideoActivity`, `AuthActivity`, `MainActivity`, `IntroActivity`, `HomeActivity`, `CameraActivity`, `PostCaptureActivity`, `BatchInputActivity`, `TransactionBrowseActivity`, `TransactionDetailActivity`, `AnalyticsActivity`, `FullMapActivity`, `WalletsActivity`, `ProfileActivity`, `AdminActivity`, `TcpClientActivity` | 16 màn hình giao diện theo ngôn ngữ thiết kế Root Pastel Blue (`#F0F6FD`, `#FFFFFF`, `#3B82F6`), bao gồm màn hình kết nối TCP Socket trực quan. |
| **Mạng & Phiên đăng nhập** | `network/TcpSocketClient.java`, `network/ApiClient.java`, `network/MyWalletApiService.java`, `network/ApiModels.java`, `network/AuthSessionManager.java` | **`TcpSocketClient`** mở `java.net.Socket` trực tiếp tới TCP Server cổng `9090` (`socket() -> connect() -> write() -> read() -> close()`) cho Đăng nhập, Ví, Chuyển tiền, Đồng bộ; kết hợp `Retrofit + OkHttp` dự phòng & tải ảnh/admin. |
| **Kho dữ liệu & SQLite cục bộ** | `repositories/TransactionRepository.java`, `repositories/WalletDatabaseHelper.java`, `repositories/CurrencyRepository.java` | Lưu cache offline trong SQLite (`my_wallet_local.db`: bảng `users_local`, `transactions_local`) và đồng bộ 2 chiều với Backend. |
| **Tiện ích & Custom Views** | `utils/AvatarUtils.java`, `utils/RootDialogHelper.java`, `utils/BottomNavHelper.java`, `utils/LocationHelper.java`, `utils/MoneyAnimator.java`, `utils/AppToast.java`, `views/DonutChartView.java`, `views/SpendingMapView.java` | Xử lý nén/hiển thị avatar đa màn hình, tạo Bottom Sheet chuẩn Root Pastel, điều hướng thanh bottom nav, định vị GPS, hiệu ứng số tiền và biểu đồ. |

### 3.2. Phía Backend Server (`backend/src/main/java/com/mywallet/`)

| Nhóm mô đun | Thành phần / File thực hiện | Vai trò |
|---|---|---|
| **Bảo mật & Theo dõi C2S** | `security/SecurityConfig.java`, `security/JwtAuthFilter.java`, `security/JwtService.java`, `security/ClientConnectionTrackerFilter.java` | Xác thực JWT Stateless, phân quyền `/api/v1/admin/**` (`ROLE_ADMIN`), ghi nhận mọi kết nối Client (`App Mobile`, `Web Quản trị`, `Trình duyệt Web`) vào `ServerMonitorService`. |
| **Xác thực & Người dùng** | `modules/auth/AuthController.java`, `modules/users/UserController.java`, `modules/users/UserEntity.java`, `modules/users/UserRepository.java`, `config/AdminBootstrapRunner.java`, `config/WebMvcConfig.java` | Đăng ký, đăng nhập, cập nhật hồ sơ/avatar (JSON Base64 & Multipart, lưu backup tại `uploads/avatars/`), đổi mật khẩu, tự động khởi tạo tài khoản `admin`. |
| **Nghiệp vụ Tài chính** | `modules/wallets/*`, `modules/transactions/*`, `modules/transactionimages/*`, `modules/categories/*`, `modules/budgets/*`, `modules/currencies/*` | CRUD giao dịch, đồng bộ hàng loạt (`batch-sync`), lưu ảnh hóa đơn, quản lý ví & chuyển tiền giao dịch `@Transactional`, ngân sách và tiền tệ. |
| **Tương tác & Thông báo** | `modules/notifications/*`, `modules/reviews/*` | Nhận thông báo cá nhân/hệ thống, đánh dấu đã đọc, gửi/xem đánh giá ứng dụng. |
| **Quản trị & TCP Server** | `tcp/TcpWalletServer.java`, `tcp/TcpCommandProcessor.java`, `tcp/TcpServerDesktopFrame.java`, `admin/controller/AdminApiController.java`, `admin/controller/AdminPageController.java`, `admin/service/ServerMonitorService.java`, `templates/admin/index.html` | **TCP Socket Server (`ServerSocket` cổng `9090`)** cài đặt tường minh chu trình `socket() -> bind() -> listen() -> accept() -> read() -> write() -> close()`, **cửa sổ Java Swing Desktop GUI (`TcpServerDesktopFrame`)** và bộ giám sát nhật ký Client-to-Server. |
| **Di trú Schema** | `resources/db/migration/V1__init_schema.sql`, `V2__seed_initial_data.sql`, `V3__fix_category_utf8.sql` | Khởi tạo 9 bảng MySQL chuẩn Flyway và dữ liệu danh mục/tiền tệ ban đầu. |

---

## 4. Luồng chính xử lý

### 4.1. Luồng Xác thực, Khởi tạo & Cập nhật Ảnh đại diện
1. Người dùng mở app (`SplashVideoActivity`) -> kiểm tra `AuthSessionManager.isLoggedIn()`.
2. Nếu chưa đăng nhập -> vào `AuthActivity`, nhập thông tin gửi `POST /api/v1/auth/login` (hoặc `/register`).
3. Server kiểm tra mật khẩu bằng `BCrypt`, trả về `accessToken`, `refreshToken` và đối tượng `UserDto` (bao gồm `role`, `avatarUrl`, `onboardingCompleted`).
4. Client lưu phiên vào `AuthSessionManager`, lưu vào bảng `users_local` (SQLite), rồi điều hướng:
   - Nếu chưa hoàn tất onboarding -> `MainActivity` -> gửi `PUT /api/v1/users/me/onboarding`.
   - Nếu đã hoàn tất -> vào thẳng `HomeActivity`.
5. Khi người dùng đổi ảnh tại `ProfileActivity` (Camera/Thư viện): `AvatarUtils.encodeUriToDataUrl()` nén ảnh vuông `256x256` -> gọi `POST /api/v1/users/me/avatar` -> Server lưu vào `NguoiDung.avatar_url`, ghi tệp dự phòng vào `uploads/avatars/`, đồng thời cập nhật `ServerMonitorService` để **Home**, **Profile**, **Web Admin** và **Log** hiển thị đồng bộ tức thì.

### 4.2. Luồng Tạo, Chụp hóa đơn & Đồng bộ Giao dịch 2 chiều (Offline-first + Server Sync)
1. Người dùng thêm giao dịch qua `CameraActivity` -> `PostCaptureActivity` hoặc `BatchInputActivity`.
2. `TransactionRepository.addTransaction()` lưu ngay lập tức vào danh sách bộ nhớ và bảng `transactions_local` (SQLite) với `sync_status = 0` giúp UI phản hồi ngay cả khi mất mạng.
3. Ngay sau đó luồng nền gọi `POST /api/v1/transactions` (hoặc `POST /api/v1/transactions/batch-sync` khi đồng bộ nhiều bản ghi pending theo `client_uuid`):
   - Server kiểm tra/ánh xạ ví (`ViTien`) và danh mục (`DanhMuc`), lưu bản ghi vào `GiaoDich` (và `HinhAnhGiaoDich` nếu có ảnh), tự động cộng/trừ `ViTien.balance` trong transaction DB.
   - Khi thành công, Client đánh dấu `sync_status = 1` (`markSynced`).

### 4.3. Luồng Chuyển tiền giữa các Ví (`Wallet` ↔ `Bank`)
1. Trên `WalletsActivity`, nhấn **Chuyển tiền** mở Bottom Sheet `RootDialogHelper` chọn ví nguồn, ví đích, số tiền và ghi chú.
2. Client gửi `POST /api/v1/wallets/transfer`.
3. Server thực thi trong `@Transactional`: trừ số dư ví nguồn, cộng số dư ví đích trên bảng `ViTien`, tạo bản ghi giao dịch trong `GiaoDich` (loại `TRANSFER`) và trả danh sách số dư ví mới nhất về Client để cập nhật UI & đồng bộ giao dịch.

### 4.4. Luồng Chu trình TCP Socket Có Nối Kết (`Client` ↔ `Server`) & Giám sát Real-time
1. **Phía Server (`TcpWalletServer`)**: Khởi tạo `new ServerSocket()` (`socket()`), gắn cổng (`bind(9090)`), lắng nghe (`listen(50)`) và lặp `accept()` trên `mywallet-tcp-server`; mỗi Client được giao cho một worker thread xử lý đa luồng (`ExecutorService`).
2. **Phía Client (`TcpSocketClient` trên Android)**: Mở `new Socket()` (`socket()`), gọi `connect(host, 9090)`, gửi dòng lệnh JSON (`LOGIN`, `GET_WALLETS`, `TRANSFER`, `GET_TRANSACTIONS`, `SYNC_TRANSACTIONS`, `PING`) qua `OutputStream` (`write()`).
3. **Xử lý & Phản hồi**: Worker thread của Server gọi `in.readLine()` (`read()`), xác thực JWT / truy vấn MySQL qua `TcpCommandProcessor`, ghi kết quả JSON vào `OutputStream` (`write()`), rồi cả hai phía đóng socket (`close()`).
4. **Cập nhật trực tiếp trên Desktop GUI (`TcpServerDesktopFrame`)**: Mỗi giai đoạn (`BIND_LISTEN`, `ACCEPT`, `READ`, `WRITE`, `CLOSE`) phát sự kiện tức thì lên cửa sổ Desktop Java Swing (không qua trình duyệt Web) và ghi log vào `ServerMonitorService`.

---

## 5. Hoạt động trên Client kết nối đến Server, Database

```mermaid
flowchart LR
    subgraph Client ["Tầng Client"]
        APK["Android App APK<br/>(16 Activities + TcpSocketClient)"]
        SQLITE["SQLite cục bộ<br/>(my_wallet_local.db:<br/>users_local, transactions_local)"]
        GUI_ADM["Web Admin / Desktop"]
        APK <--> SQLITE
    end

    subgraph Server ["Tầng Application Server (TCP Socket + REST)"]
        TCP["TcpWalletServer (ServerSocket :9090)<br/>socket → bind → listen → accept → read → write → close"]
        DESK["TcpServerDesktopFrame<br/>(Java Swing Desktop GUI)"]
        HTTP["REST API (:8888) +<br/>ClientConnectionTrackerFilter"]
        MON["ServerMonitorService"]
        TCP --> DESK
        TCP --> MON
        HTTP --> MON
    end

    subgraph DB ["Tầng Database (MySQL / MariaDB)"]
        MYSQL[("9 Bảng Quan hệ<br/>NguoiDung, TienTe, ViTien,<br/>DanhMuc, GiaoDich, HinhAnhGiaoDich,<br/>NganSach, ThongBao, DanhGiaUngDung")]
    end

    APK -- "TCP Socket (Port 9090)<br/>connect() / write() / read() / close()" --> TCP
    APK -- "HTTP/JSON dự phòng & Ảnh" --> HTTP
    GUI_ADM -- "Polling / Desktop UI" --> MON
    TCP -- "TcpCommandProcessor<br/>(Spring Data JPA @Transactional)" --> MYSQL
    HTTP -- "Spring Data JPA" --> MYSQL
```

### 5.1. Cơ chế kết nối Client → Server (TCP Socket thuần + Reverse/LAN)
- **Giao tiếp TCP Socket có nối kết (`Port 9090`)**:
  - **Trên Emulator Android**: `TcpSocketClient` trỏ tới `10.0.2.2:9090`, kết nối trực tiếp vào `ServerSocket` cổng `9090` trên máy tính.
  - **Trên điện thoại thật (Samsung `SM-A225F`)**:
    - Kết nối qua USB Debugging: chạy `adb -s R58R73S0Z3E reverse tcp:9090 tcp:9090` và `adb -s R58R73S0Z3E reverse tcp:8888 tcp:8888` để máy thật gọi `127.0.0.1:9090` đi thẳng vào `TcpWalletServer`.
    - Kết nối qua Wi-Fi/LAN: nhập IP LAN máy chủ (ví dụ `192.168.x.x:9090`) ngay tại màn hình `TcpClientActivity` trên điện thoại.
- **Chương trình Server Desktop trên Laptop (`TcpServerDesktopFrame`)**: Khởi chạy trực tiếp dạng cửa sổ phần mềm Java Swing (có file `start-tcp-server.bat`), hoàn toàn tách biệt với trình duyệt Web, trình chiếu rõ 5 pha TCP + bảng các phiên kết nối từ Samsung và log gói tin real-time.

### 5.2. Lưu trữ dữ liệu tập trung trên Database (MySQL `my_wallet_db`) & Đồng bộ Client
Hệ thống sử dụng **9 bảng quan hệ chuẩn hóa** (`V1__init_schema.sql`, InnoDB, `utf8mb4_unicode_ci`):
- **`NguoiDung`**: Tài khoản, mật khẩu mã hóa BCrypt, `avatar_url (LONGTEXT)`, tiền tệ, ngôn ngữ, `role` (`USER`/`ADMIN`), `status` (`ACTIVE`/`LOCKED`).
- **`TienTe`**: Danh mục tiền tệ (`VND`, `USD`, `EUR`, ...) và tỷ giá quy đổi.
- **`ViTien`**: Các ví gắn với `user_id` và `currency_id` (`Wallet` / `CASH`, `Bank` / `BANK`, `EWALLET`), lưu số dư tức thời `balance`.
- **`DanhMuc`**: Danh mục chi tiêu/thu nhập dùng chung toàn hệ thống (`is_system = 1`) hoặc danh mục riêng của user.
- **`GiaoDich`**: Giao dịch thu/chi/chuyển ví gắn khóa duy nhất `client_uuid` (tránh trùng lặp khi Android đồng bộ lại từ SQLite), kèm tọa độ `latitude`, `longitude`, `location_name`.
- **`HinhAnhGiaoDich`**: Lưu ảnh hóa đơn gắn với `transaction_id` (`ON DELETE CASCADE`).
- **`NganSach`**: Hạn mức chi tiêu theo `user_id` và `category_id` theo chu kỳ tháng/tuần.
- **`ThongBao`**: Thông báo hệ thống hoặc thông báo do Admin gửi riêng tới từng người dùng.
- **`DanhGiaUngDung`**: Số sao đánh giá, nhận xét người dùng và phản hồi từ quản trị viên.

Trên Android, `WalletDatabaseHelper` (`my_wallet_local.db`) duy trì 2 bảng offline (`users_local`, `transactions_local` với cột `sync_status`) để người dùng vẫn xem lại dữ liệu khi ngoại tuyến và tự động đẩy đồng bộ về MySQL thông qua `TransactionRepository.syncWithServerAsync()`.
